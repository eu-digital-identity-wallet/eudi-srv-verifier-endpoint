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
import eu.europa.ec.eudi.etsi1196x2.consultation.IsChainTrustedForAttestation
import eu.europa.ec.eudi.verifier.endpoint.adapter.out.consultation.Ignored
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate

object IsChainTrustedForAttestation {
    private val classifications =
        AttestationClassifications(
            pids =
                AttestationIdentifierPredicate.any(
                    setOf(
                        AttestationIdentifier.SDJwtVc("urn:eudi:pid:1"),
                        AttestationIdentifier.MDoc("urn:eudi:pid:1"),
                    ),
                ),
            eaAs = emptyMap(),
        )
    val Untrusted: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor> =
        IsChainTrustedForAttestation(
            { _, _ ->
                CertificationChainValidation.NotTrusted(IllegalArgumentException("chain is not trusted"))
            },
            classifications,
        )

    val Trusted: IsChainTrustedForAttestation<NonEmptyList<X509Certificate>, TrustAnchor> =
        IsChainTrustedForAttestation(
            IsChainTrustedForContextF.Ignored,
            classifications,
        )
}
