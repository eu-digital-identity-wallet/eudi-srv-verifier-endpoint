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
import eu.europa.ec.eudi.etsi1196x2.consultation.*
import eu.europa.ec.eudi.verifier.endpoint.adapter.input.web.TestUtils
import kotlinx.coroutines.test.runTest
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock

class VerifyStatusListTokenSignatureTest {
    @Test
    fun `CWT status list token reaches trust validation after COSE signature verification`() =
        runTest {
            val result =
                VerifyStatusListTokenCwtSignature(
                    AttestationIdentifier.MDoc("urn:eudi:pid:1"),
                    untrustedChainValidator(),
                ).invoke(
                    Base64.decode(TestUtils.loadResource("10-statusList.cwt").trim()),
                    Clock.System.now(),
                )

            val exception = assertFails { result.getOrThrow() }
            val message = assertNotNull(exception.message)

            assertTrue { message.contains("Status List Token issuer is not trusted") }
        }

    @Test
    fun `JWT status list token reaches trust validation after x5c and JWS signature verification`() =
        runTest {
            val result =
                VerifyStatusListTokenJwtSignature(
                    AttestationIdentifier.SDJwtVc("urn:eudi:pid:1"),
                    untrustedChainValidator(),
                ).invoke(
                    TestUtils.loadResource("08-statusList.jwt"),
                    Clock.System.now(),
                )

            val exception = assertFails { result.getOrThrow() }
            val message = assertNotNull(exception.message)

            assertTrue { message.contains("Status List Token issuer is not trusted") }
        }

    private fun untrustedChainValidator(): IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor> =
        IsChainTrustedForAttestation(
            { _, _ ->
                CertificationChainValidation.NotTrusted(IllegalArgumentException("chain is not trusted"))
            },
            AttestationClassifications(
                pids =
                    AttestationIdentifierPredicate.any(
                        setOf(
                            AttestationIdentifier.SDJwtVc("urn:eudi:pid:1"),
                            AttestationIdentifier.MDoc("urn:eudi:pid:1"),
                        ),
                    ),
                eaAs = emptyMap(),
            ),
        )
}
