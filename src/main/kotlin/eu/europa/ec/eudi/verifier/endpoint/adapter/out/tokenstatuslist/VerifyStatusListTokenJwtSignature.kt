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

import arrow.core.NonEmptyList
import arrow.core.raise.result
import arrow.core.toNonEmptyListOrThrow
import com.nimbusds.jose.JWSVerifier
import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.crypto.RSASSAVerifier
import com.nimbusds.jose.util.X509CertChainUtils
import com.nimbusds.jwt.SignedJWT
import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationIdentifier
import eu.europa.ec.eudi.etsi1196x2.consultation.CertificationChainValidation
import eu.europa.ec.eudi.etsi1196x2.consultation.IsChainTrustedForAttestation
import eu.europa.ec.eudi.statium.VerifyStatusListTokenJwtSignature
import java.security.PublicKey
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import kotlin.collections.orEmpty

internal fun VerifyStatusListTokenJwtSignature(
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

private fun JWSVerifier(key: PublicKey): JWSVerifier =
    when (key) {
        is RSAPublicKey -> RSASSAVerifier(key)
        is ECPublicKey -> ECDSAVerifier(key)
        else -> error("Unsupported key type: ${key.javaClass.simpleName}")
    }
