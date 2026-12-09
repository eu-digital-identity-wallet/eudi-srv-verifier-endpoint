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
                        verifyStatusListTokenSignature =
                            VerifyStatusListTokenJwtSignature(
                                credentialIdentifier,
                                isChainTrustedForAttestation,
                            ),
                        allowedClockSkew = 15.seconds,
                    )
                }

                StatusListTokenFormat.CWT -> {
                    check(credentialIdentifier is AttestationIdentifier.MDoc)

                    GetStatusListToken.usingCwt(
                        clock = clock.asKotlinClock(),
                        httpClient = httpClient,
                        verifyStatusListTokenSignature =
                            VerifyStatusListTokenCwtSignature(
                                credentialIdentifier,
                                isChainTrustedForAttestation,
                            ),
                        allowedClockSkew = 15.seconds,
                    )
                }
            }
        return GetStatus(getStatusListToken)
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
