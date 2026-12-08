/*
 * Copyright (c) 2023-2026 European Commission
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package eu.europa.ec.eudi.verifier.endpoint.adapter.out.tokenstatuslist

import COSE.Attribute
import COSE.Message
import COSE.MessageTag
import COSE.OneKey
import COSE.Sign1Message
import arrow.core.NonEmptyList
import arrow.core.raise.Raise
import arrow.core.raise.catch
import arrow.core.raise.context.ensure
import arrow.core.raise.context.raise
import arrow.core.raise.result
import arrow.core.toNonEmptyListOrThrow
import com.nimbusds.jose.JWSVerifier
import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.crypto.RSASSAVerifier
import com.nimbusds.jose.util.X509CertChainUtils
import com.nimbusds.jwt.SignedJWT
import com.upokecenter.cbor.CBORObject
import com.upokecenter.cbor.CBORType
import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationIdentifier
import eu.europa.ec.eudi.etsi1196x2.consultation.CertificationChainValidation
import eu.europa.ec.eudi.etsi1196x2.consultation.IsChainTrustedForAttestation
import eu.europa.ec.eudi.sdjwt.SdJwtAndKbJwt
import eu.europa.ec.eudi.sdjwt.SdJwtVcSpec
import eu.europa.ec.eudi.statium.GetStatus
import eu.europa.ec.eudi.statium.GetStatusListToken
import eu.europa.ec.eudi.statium.Status
import eu.europa.ec.eudi.statium.StatusReference
import eu.europa.ec.eudi.statium.VerifyStatusListTokenCwtSignature
import eu.europa.ec.eudi.statium.VerifyStatusListTokenJwtSignature
import eu.europa.ec.eudi.verifier.endpoint.adapter.out.mso.tokenStatusListReference
import eu.europa.ec.eudi.verifier.endpoint.adapter.out.sdjwtvc.statusReference
import eu.europa.ec.eudi.verifier.endpoint.domain.Clock
import eu.europa.ec.eudi.verifier.endpoint.domain.Clock.Companion.asKotlinClock
import eu.europa.ec.eudi.verifier.endpoint.domain.RFC9360
import eu.europa.ec.eudi.verifier.endpoint.domain.TransactionId
import eu.europa.ec.eudi.verifier.endpoint.port.out.persistence.PresentationEvent
import eu.europa.ec.eudi.verifier.endpoint.port.out.persistence.PublishPresentationEvent
import id.walt.mdoc.doc.MDoc
import io.ktor.client.*
import java.security.PublicKey
import java.security.cert.CertificateFactory
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import kotlin.time.Duration.Companion.seconds

sealed interface StatusValidationError {
    /**
     * Indicate the Status of a Document is not Valid. (i.e. most likely has been Revoked, or Suspended, etc...)
     */
    data class StatusNotValid(
        val status: Status,
    ) : StatusValidationError {
        init {
            require(Status.Valid != status)
        }
    }

    /**
     * Indicates the Status List Token could not be checked
     */
    class StatusCheckException(
        message: String,
        cause: Throwable,
    ) : Exception(message, cause),
        StatusValidationError
}

class StatusListTokenValidator(
    private val httpClient: HttpClient,
    private val clock: Clock,
    private val publishPresentationEvent: PublishPresentationEvent,
) {
    context(_: Raise<StatusValidationError>)
    suspend fun validate(
        sdJwtVc: SdJwtAndKbJwt<SignedJWT>,
        transactionId: TransactionId?,
        isChainTrustedForAttestation: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor>,
    ): Status.Valid {
        val vct =
            checkNotNull(
                sdJwtVc.sdJwt.jwt.jwtClaimsSet
                    .getStringClaim(SdJwtVcSpec.VCT),
            )

        return sdJwtVc
            .statusReference()
            ?.validate(transactionId, isChainTrustedForAttestation, StatusListTokenFormat.JWT, AttestationIdentifier.SDJwtVc(vct))
            ?: Status.Valid
    }

    context(_: Raise<StatusValidationError>)
    suspend fun validate(
        mdoc: MDoc,
        transactionId: TransactionId?,
        isChainTrustedForAttestation: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor>,
    ): Status.Valid =
        mdoc.issuerSigned.issuerAuth
            ?.tokenStatusListReference()
            ?.validate(
                transactionId,
                isChainTrustedForAttestation,
                StatusListTokenFormat.CWT,
                AttestationIdentifier.MDoc(mdoc.docType.value),
            )
            ?: Status.Valid

    context(_: Raise<StatusValidationError>)
    private suspend fun StatusReference.validate(
        transactionId: TransactionId?,
        isChainTrustedForAttestation: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor>,
        format: StatusListTokenFormat,
        credentialIdentifier: AttestationIdentifier,
    ): Status.Valid {
        val currentStatus =
            catch({
                with(getStatus(format, credentialIdentifier, isChainTrustedForAttestation)) { currentStatus().getOrThrow() }
            }) { error ->
                transactionId?.let { logStatusCheckFailed(it, this@validate, error) }
                raise(
                    StatusValidationError.StatusCheckException(
                        "Attestation status check failed, ${error.message}",
                        error,
                    ),
                )
            }

        ensure(currentStatus == Status.Valid) { StatusValidationError.StatusNotValid(currentStatus) }
        transactionId?.let { logStatusCheckSuccess(it, this@validate) }
        return Status.Valid
    }

    private fun getStatus(
        format: StatusListTokenFormat,
        credentialIdentifier: AttestationIdentifier,
        isChainTrustedForAttestation: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor>,
    ): GetStatus {
        val getStatusListToken =
            when (format) {
                StatusListTokenFormat.JWT -> {
                    check(credentialIdentifier is AttestationIdentifier.SDJwtVc)
                    GetStatusListToken.usingJwt(
                        clock = clock.asKotlinClock(),
                        httpClient = httpClient,
                        verifyStatusListTokenSignature = forSdJwtVc(credentialIdentifier, isChainTrustedForAttestation),
                        allowedClockSkew = 15.seconds,
                    )
                }

                StatusListTokenFormat.CWT -> {
                    check(credentialIdentifier is AttestationIdentifier.MDoc)

                    GetStatusListToken.usingCwt(
                        clock = clock.asKotlinClock(),
                        httpClient = httpClient,
                        verifyStatusListTokenSignature = forMsoMdoc(credentialIdentifier, isChainTrustedForAttestation),
                        allowedClockSkew = 15.seconds,
                    )
                }
            }
        return GetStatus(getStatusListToken)
    }

    private fun forSdJwtVc(
        vct: AttestationIdentifier.SDJwtVc,
        isChainTrustedForAttestation: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor>,
    ): VerifyStatusListTokenJwtSignature =
        VerifyStatusListTokenJwtSignature { token, _ ->
            result {
                val signedJwt = SignedJWT.parse(token)
                val x5c = X509CertChainUtils.parse(signedJwt.header.x509CertChain.orEmpty())
                require(x5c.isNotEmpty()) { "Status List Token is missing x5c header parameter" }

                require(signedJwt.verify(JWSVerifier(x5c.first().publicKey))) {
                    "Status List Token signature does not match the leaf certificate in x5c"
                }

                when (val trust = isChainTrustedForAttestation.revocation(x5c.toNonEmptyListOrThrow(), vct)) {
                    is CertificationChainValidation.Trusted -> { }

                    is CertificationChainValidation.NotTrusted -> {
                        error("Status List Token issuer is not trusted for $vct: ${trust.cause.message}")
                    }

                    null -> {
                        error("No Status Verification Context found for $vct")
                    }
                }
            }
        }

    private fun forMsoMdoc(
        docType: AttestationIdentifier.MDoc,
        isChainTrustedForAttestation: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor>,
    ): VerifyStatusListTokenCwtSignature =
        VerifyStatusListTokenCwtSignature { token, _ ->
            result {
                val sign1 = Message.DecodeFromBytes(token, MessageTag.Sign1) as Sign1Message
                requireNotNull(sign1.GetContent()) { "Status List Token has no payload" }

                val x5chain =
                    sign1.findAttribute(CBORObject.FromObject(RFC9360.X5CHAIN_LABEL), Attribute.PROTECTED)
                        ?: error("Status List Token is missing x5chain header parameter")

                val certificateFactory by lazy { CertificateFactory.getInstance("X.509") }

                val chain =
                    when (x5chain.type) {
                        CBORType.ByteString -> {
                            listOf(x5chain.GetByteString())
                        }

                        CBORType.Array -> {
                            x5chain.values.map {
                                check(it.type == CBORType.ByteString) {
                                    "x5chain can only contain byte strings"
                                }
                                it.GetByteString()
                            }
                        }

                        else -> {
                            error("Status List Token chain is not a byte string or an array of byte strings")
                        }
                    }.map { encodedCertificate ->
                        encodedCertificate.inputStream().use {
                            certificateFactory.generateCertificate(it) as X509Certificate
                        }
                    }
                require(chain.isNotEmpty()) { "Status List Token x5chain is empty" }

                require(sign1.validate(OneKey(chain.first().publicKey, null))) {
                    "Status List Token signature does not match the leaf certificate in x5chain"
                }

                when (val trust = isChainTrustedForAttestation.revocation(chain.toNonEmptyListOrThrow(), docType)) {
                    is CertificationChainValidation.Trusted -> { }

                    is CertificationChainValidation.NotTrusted -> {
                        error("Status List Token issuer is not trusted for ${docType.docType}: ${trust.cause.message}")
                    }

                    null -> {
                        error("No Status Verification Context found for ${docType.docType}")
                    }
                }
            }
        }

    private fun JWSVerifier(key: PublicKey): JWSVerifier =
        when (key) {
            is RSAPublicKey -> RSASSAVerifier(key)
            is ECPublicKey -> ECDSAVerifier(key)
            else -> error("Unsupported key type: ${key.javaClass.simpleName}")
        }

    private suspend fun logStatusCheckSuccess(
        transactionId: TransactionId,
        statusReference: StatusReference,
    ) {
        val event = PresentationEvent.AttestationStatusCheckSuccessful(transactionId, clock.now(), statusReference)
        publishPresentationEvent(event)
    }

    private suspend fun logStatusCheckFailed(
        transactionId: TransactionId,
        statusReference: StatusReference,
        error: Throwable,
    ) {
        val event =
            PresentationEvent.AttestationStatusCheckFailed(transactionId, clock.now(), statusReference, error.message)
        publishPresentationEvent(event)
    }
}

private enum class StatusListTokenFormat {
    JWT,
    CWT,
}
