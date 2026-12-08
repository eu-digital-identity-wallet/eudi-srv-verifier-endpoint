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
import eu.europa.ec.eudi.statium.VerifyStatusListTokenCwtSignature
import eu.europa.ec.eudi.statium.VerifyStatusListTokenJwtSignature
import eu.europa.ec.eudi.verifier.endpoint.domain.RFC9360
import java.security.PublicKey
import java.security.cert.CertificateFactory
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey

class StatusListTokenSignatureVerifierFactory(
    private val isChainTrustedForAttestation: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor>,
) {
    fun forSdJwtVc(vct: AttestationIdentifier.SDJwtVc): VerifyStatusListTokenJwtSignature =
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

    fun forMsoMdoc(docType: AttestationIdentifier.MDoc): VerifyStatusListTokenCwtSignature =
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
}

private fun JWSVerifier(key: PublicKey): JWSVerifier =
    when (key) {
        is RSAPublicKey -> RSASSAVerifier(key)
        is ECPublicKey -> ECDSAVerifier(key)
        else -> error("Unsupported key type: ${key.javaClass.simpleName}")
    }
