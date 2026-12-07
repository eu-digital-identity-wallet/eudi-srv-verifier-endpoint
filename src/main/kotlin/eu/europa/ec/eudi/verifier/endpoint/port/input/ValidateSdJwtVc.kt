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
package eu.europa.ec.eudi.verifier.endpoint.port.input

import arrow.core.*
import arrow.core.raise.Raise
import arrow.core.raise.catch
import arrow.core.raise.context.raise
import arrow.core.raise.context.withError
import com.nimbusds.jwt.SignedJWT
import eu.europa.ec.eudi.sdjwt.SdJwtAndKbJwt
import eu.europa.ec.eudi.sdjwt.SdJwtVerificationException
import eu.europa.ec.eudi.verifier.endpoint.adapter.out.sdjwtvc.SdJwtVcValidationError
import eu.europa.ec.eudi.verifier.endpoint.adapter.out.sdjwtvc.SdJwtVcValidationErrorCode
import eu.europa.ec.eudi.verifier.endpoint.adapter.out.sdjwtvc.SdJwtVcValidator
import eu.europa.ec.eudi.verifier.endpoint.adapter.out.sdjwtvc.description
import eu.europa.ec.eudi.verifier.endpoint.domain.Nonce
import eu.europa.ec.eudi.verifier.endpoint.domain.VerifierId
import eu.europa.ec.eudi.verifier.endpoint.port.out.x509.ParsePemEncodedX509Certificates
import kotlinx.serialization.json.*
import java.security.cert.X509Certificate

internal enum class SdJwtVcValidationErrorCodeTO {
    IsUnparsable,
    ContainsInvalidJwt,
    IsMissingHolderPublicKey,
    UnsupportedHolderPublicKey,
    ContainsInvalidKeyBindingJwt,
    ContainsKeyBindingJwt,
    IsMissingKeyBindingJwt,
    ContainsInvalidDisclosures,
    ContainsUnsupportedHashingAlgorithm,
    ContainsNonUniqueDigests,
    ContainsNonUniqueDisclosures,
    ContainsDisclosuresWithNoDigests,
    UnsupportedVerificationMethod,
    UnableToResolveIssuerMetadata,
    IssuerCertificateIsNotTrusted,
    UnableToDetermineVerificationMethod,
    TypeMetadataValidationFailure,
    TypeMetadataResolutionFailure,
    StatusCheckFailed,
    StatusNotValid,
    UnexpectedError,
    InvalidIssuerChain,
    IncorrectlyDisclosedClaim,
}

internal data class SdJwtVcValidationErrorDetailsTO(
    val reason: SdJwtVcValidationErrorCodeTO,
    val description: String,
    val cause: Throwable?,
)

internal fun NonEmptyList<SdJwtVcValidationErrorDetailsTO>.toJson(): JsonArray =
    buildJsonArray {
        forEach { error ->
            addJsonObject {
                put("error", error.reason.name)
                put("description", error.description)
                error.cause?.message?.let { cause -> put("cause", cause) }
            }
        }
    }

/**
 * Validates an SD-JWT Verifiable Credential.
 */
internal class ValidateSdJwtVc(
    private val sdJwtVcValidatorFactory: (NonEmptyList<X509Certificate>?) -> SdJwtVcValidator,
    private val parsePemEncodedX509Certificates: ParsePemEncodedX509Certificates,
    private val verifierId: VerifierId,
) {
    context(_: Raise<NonEmptyList<SdJwtVcValidationErrorDetailsTO>>)
    suspend operator fun invoke(
        unverified: JsonObject,
        nonce: Nonce,
        audience: String? = null,
        issuerChain: String?,
    ): SdJwtAndKbJwt<SignedJWT> = validate(unverified.left(), nonce, audience, issuerChain)

    context(_: Raise<NonEmptyList<SdJwtVcValidationErrorDetailsTO>>)
    suspend operator fun invoke(
        unverified: String,
        nonce: Nonce,
        audience: String? = null,
        issuerChain: String?,
    ): SdJwtAndKbJwt<SignedJWT> = validate(unverified.right(), nonce, audience, issuerChain)

    context(_: Raise<NonEmptyList<SdJwtVcValidationErrorDetailsTO>>)
    private suspend fun validate(
        unverified: Either<JsonObject, String>,
        nonce: Nonce,
        audience: String? = null,
        issuerChain: String?,
    ): SdJwtAndKbJwt<SignedJWT> {
        val sdJwtVcValidator = sdJwtVcValidator(issuerChain)
        val aud = audience ?: verifierId.clientId
        return withError({ errors -> errors.map { it.toSdJwtVcValidationError() } }) {
            unverified.fold(
                ifLeft = { sdJwtVcValidator.validate(it, nonce, aud, null) },
                ifRight = { sdJwtVcValidator.validate(it, nonce, aud, null) },
            )
        }
    }

    context(_: Raise<NonEmptyList<SdJwtVcValidationErrorDetailsTO>>)
    private fun sdJwtVcValidator(issuerChain: String?): SdJwtVcValidator =
        catch(
            block = {
                val chain = issuerChain?.let { parsePemEncodedX509Certificates(it) }
                sdJwtVcValidatorFactory(chain)
            },
            catch = { e -> raise(e.toInvalidIssuersChainSdJwtVcValidationError().nel()) },
        )
}

private fun Throwable.toInvalidIssuersChainSdJwtVcValidationError(): SdJwtVcValidationErrorDetailsTO =
    SdJwtVcValidationErrorDetailsTO(
        reason = SdJwtVcValidationErrorCodeTO.InvalidIssuerChain,
        description = "unable to parse Trusted Issuers certificates",
        cause = this,
    )

private fun SdJwtVcValidationError.toSdJwtVcValidationError(): SdJwtVcValidationErrorDetailsTO =
    SdJwtVcValidationErrorDetailsTO(
        reason = reason.toSdJwtVcValidationErrorCodeTO(),
        description =
            when (cause) {
                is SdJwtVerificationException -> cause.description
                else -> "an unexpected error occurred${cause.message?.let { ": $it" } ?: ""}"
            },
        cause = cause.cause,
    )

private fun SdJwtVcValidationErrorCode.toSdJwtVcValidationErrorCodeTO(): SdJwtVcValidationErrorCodeTO =
    when (this) {
        SdJwtVcValidationErrorCode.IsUnparsable -> SdJwtVcValidationErrorCodeTO.IsUnparsable
        SdJwtVcValidationErrorCode.ContainsInvalidJwt -> SdJwtVcValidationErrorCodeTO.ContainsInvalidJwt
        SdJwtVcValidationErrorCode.IsMissingHolderPublicKey -> SdJwtVcValidationErrorCodeTO.IsMissingHolderPublicKey
        SdJwtVcValidationErrorCode.UnsupportedHolderPublicKey -> SdJwtVcValidationErrorCodeTO.UnsupportedHolderPublicKey
        SdJwtVcValidationErrorCode.ContainsInvalidKeyBindingJwt -> SdJwtVcValidationErrorCodeTO.ContainsInvalidKeyBindingJwt
        SdJwtVcValidationErrorCode.ContainsKeyBindingJwt -> SdJwtVcValidationErrorCodeTO.ContainsKeyBindingJwt
        SdJwtVcValidationErrorCode.IsMissingKeyBindingJwt -> SdJwtVcValidationErrorCodeTO.IsMissingKeyBindingJwt
        SdJwtVcValidationErrorCode.ContainsInvalidDisclosures -> SdJwtVcValidationErrorCodeTO.ContainsInvalidDisclosures
        SdJwtVcValidationErrorCode.ContainsUnsupportedHashingAlgorithm -> SdJwtVcValidationErrorCodeTO.ContainsUnsupportedHashingAlgorithm
        SdJwtVcValidationErrorCode.ContainsNonUniqueDigests -> SdJwtVcValidationErrorCodeTO.ContainsNonUniqueDigests
        SdJwtVcValidationErrorCode.ContainsNonUniqueDisclosures -> SdJwtVcValidationErrorCodeTO.ContainsNonUniqueDisclosures
        SdJwtVcValidationErrorCode.ContainsDisclosuresWithNoDigests -> SdJwtVcValidationErrorCodeTO.ContainsDisclosuresWithNoDigests
        SdJwtVcValidationErrorCode.UnsupportedVerificationMethod -> SdJwtVcValidationErrorCodeTO.UnsupportedVerificationMethod
        SdJwtVcValidationErrorCode.UnableToResolveIssuerMetadata -> SdJwtVcValidationErrorCodeTO.UnableToResolveIssuerMetadata
        SdJwtVcValidationErrorCode.IssuerCertificateIsNotTrusted -> SdJwtVcValidationErrorCodeTO.IssuerCertificateIsNotTrusted
        SdJwtVcValidationErrorCode.UnableToDetermineVerificationMethod -> SdJwtVcValidationErrorCodeTO.UnableToDetermineVerificationMethod
        SdJwtVcValidationErrorCode.TypeMetadataValidationFailure -> SdJwtVcValidationErrorCodeTO.TypeMetadataValidationFailure
        SdJwtVcValidationErrorCode.TypeMetadataResolutionFailure -> SdJwtVcValidationErrorCodeTO.TypeMetadataResolutionFailure
        SdJwtVcValidationErrorCode.StatusCheckFailed -> SdJwtVcValidationErrorCodeTO.StatusCheckFailed
        SdJwtVcValidationErrorCode.StatusNotValid -> SdJwtVcValidationErrorCodeTO.StatusNotValid
        SdJwtVcValidationErrorCode.UnexpectedError -> SdJwtVcValidationErrorCodeTO.UnexpectedError
        SdJwtVcValidationErrorCode.IncorrectlyDisclosedClaim -> SdJwtVcValidationErrorCodeTO.IncorrectlyDisclosedClaim
    }
