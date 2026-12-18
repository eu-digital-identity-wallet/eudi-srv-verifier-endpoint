# EUDI Verifier Endpoint

**Important!** Before you proceed, please read
the [EUDI Wallet Reference Implementation project description](https://github.com/eu-digital-identity-wallet/.github/blob/main/profile/reference-implementation.md)

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)

## Table of contents

* [Overview](#overview)
* [Disclaimer](#disclaimer)
* [Presentation Flows](#presentation-flows)
* [How to build and run](#how-to-build-and-run)
* [Run all verifier components together](#run-all-verifier-components-together)
* [Endpoints](#endpoints)
* [Configuration](#configuration)
* [How to contribute](#how-to-contribute)
* [License](#license)

 
## Overview

This is a Web application (Backend Restful service) that acts as a Verifier/RP trusted end-point that implements [OpenId4VP (1.0)](https://openid.net/specs/openid-4-verifiable-presentations-1_0-final.html) protocol. 
This backend service is accompanied by a Web UI application implemented [here](https://github.com/eu-digital-identity-wallet/eudi-web-verifier).

See section [Run all verifier components together](#run-all-verifier-components-together) on how to boot both applications together.

> [!IMPORTANT]
> ### This is a development and testing tool
>
> Verifier Endpoint is designed to help Wallet Providers build, test, and validate their Wallet Solutions. It is not intended for production use and has not been hardened or certified for that purpose.
>
> #### Design decisions made for development convenience
>
> The following behaviours are intentional and reflect the tool's testing purpose:
>
> | # | Decision | Why |
> |---|----------|-----|
> | 1 | **No authentication** required on any API | Simplifies integration testing without credential management |
> | 2 | **All Attestation and Status List issuers are trusted by default**, unless a Trust Validator Service has been explicitly configured | Removes the need to set up trust anchors during development |
> | 3 | **Utility Endpoints report verification errors exhaustively** — verification continues past critical failures (e.g., an untrusted Issuer does not halt subsequent checks) | Allows developers to surface as many issues as possible in a single request |
> | 4 | **DCQL queries are not validated** against the selected Wallet Relying Party Registration Certificate | Enables Wallet Providers to verify that their Wallet Solution properly rejects overasking queries |
>
> Please keep in mind that these design decisions would not be appropriate in a production environment.

Application exposes two APIs
* [Verifier API](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/VerifierApi.kt)
* [Wallet API](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/WalletApi.kt)

The Verifier API, supports two operations:
* [Initialize Transaction](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/port/input/InitTransaction.kt), where Verifier initializes an OpenID4VP request
* [Get Wallet response](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/port/input/GetWalletResponse.kt), where Verifier receives a `vp_token`, or an error  

An Open API v3 specification of these operations is available [here](src/main/resources/public/openapi.json).

The Wallet API, provides the following main operations
* [Get Request Object](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/port/input/RetrieveRequestObject.kt) according JWT Secured Authorization Request
* [Direct Post](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/port/input/PostWalletResponse.kt) according to OpenID4VP `direct_post`

Please note that 
* Both APIs need to be exposed over HTTPS.  
* Verifier API needs to be protected to allow only authorized access. 

Both of those concerns have not been tackled by the current version of the application, 
since in its current version is merely a development tool, rather a production application.

## Disclaimer

The released software is a initial development release version: 
-  The initial development release is an early endeavor reflecting the efforts of a short timeboxed period, and by no means can be considered as the final product.  
-  The initial development release may be changed substantially over time, might introduce new features but also may change or remove existing ones, potentially breaking compatibility with your existing code.
-  The initial development release is limited in functional scope.
-  The initial development release may contain errors or design flaws and other problems that could cause system or other failures and data loss.
-  The initial development release has reduced security, privacy, availability, and reliability standards relative to future releases. This could make the software slower, less reliable, or more vulnerable to attacks than mature software.
-  The initial development release is not yet comprehensively documented. 
-  Users of the software must perform sufficient engineering and additional testing in order to properly evaluate their application and determine whether any of the open-sourced components is suitable for use in that application.
-  We strongly recommend to not put this version of the software into production use.
-  Only the latest version of the software will be supported

## How to build and run

To start the service locally you can execute
```bash
./gradlew bootRun --args='--spring.profiles.active=develop'
```

> [!IMPORTANT]
> The `develop` profile contains development-specific configuration and it is excluded from 
> the produced JAR and the container image.
>
> It can be used **only** for local development.

To build a local docker image of the service execute
```bash
./gradlew bootBuildImage
```

## Run all verifier components together

To start both verifier UI and verifier backend services together a docker compose file has been implemented that can be found [here](docker/docker-compose.yaml)
Running the command below will start the following service:
- verifier: The Verifier/RP trusted end-point 
- verifier-ui: The Verifier's UI application
- haproxy: A reverse proxy for SSL termination 
  - To change the ssl certificate update [haproxy.pem](docker/haproxy.pem)  
  - To reconfigure haproxy update file [haproxy.conf](docker/haproxy.conf)  

To start the docker compose environment
```bash
# From project root directory 
cd docker
docker-compose up -d
```

To stop the docker compose environment
```bash
# From project root directory 
cd docker
docker-compose down
```

The 'verifier' service can be configured by setting its configuration properties described [here](#configuration) by setting them as environment 
variables of the service in [docker-compose.yaml](docker/docker-compose.yaml)  

> [!IMPORTANT]  
> Starting with v0.7.0, the Docker image for Verifier Endpoint is published as `ghcr.io/eu-digital-identity-wallet/eudi-srv-verifier-endpoint`.

**Example:**
```yaml
  verifier:
    image: ghcr.io/eu-digital-identity-wallet/eudi-srv-verifier-endpoint:latest
    container_name: verifier-backend
    ports:
      - "8080:8080"
    environment:
      VERIFIER_PUBLICURL: "https://10.240.174.10"
      VERIFIER_DEFAULTHTTPRESPONSEMODE: "DirectPost"
      VERIFIER_ACCESS_CERTIFICATE_KEYSTORE: file:///keystore.jks
```

### Mount external keystore to be used with Authorization Request signing  
To provide an external keystore mount it to the path designated by the value of property `VERIFIER_ACCESS_CERTIFICATE_KEYSTORE`.   

**Example:**
```yaml
  verifier:
    image: ghcr.io/eu-digital-identity-wallet/eudi-srv-verifier-endpoint:latest
    container_name: verifier-backend
    ports:
      - "8080:8080"
    environment:
      VERIFIER_PUBLICURL: "https://10.240.174.10"
      VERIFIER_DEFAULTHTTPRESPONSEMODE: "DirectPost"
      VERIFIER_ACCESS_CERTIFICATE_KEYSTORE: file:///certs/keystore.jks
      VERIFIER_ACCESS_CERTIFICATE_KEYSTORE_TYPE: "jks"
      VERIFIER_ACCESS_CERTIFICATE_KEYSTORE_PASSWORD: <PASSWORD OF KEYSTORE>
      VERIFIER_ACCESS_CERTIFICATE_ALIAS: <ALIAS OF CERTIFICATE>
      VERIFIER_ACCESS_CERTIFICATE_PASSWORD: <PASSWORD OF CERTIFICATE>
    volumes:
      - <PATH OF KEYSTORE IN HOST MACHINE>/keystore.jks:/certs/keystore.jks
      
```

## Presentation Flows

### Same device

```mermaid
sequenceDiagram    
    participant UA as User Agent
    participant W as Wallet
    participant V as Verifier
    participant VE as Verifier Endpoint
    UA->>V: Trigger presentation 
    
    V->>+VE: Initiate transaction
    VE-->>-V: Authorization request as request_url
    
    V->>UA: Render request as deep link
    UA->>W: Trigger wallet and pass request
    
    W->>+VE: Get authorization request via request_uri 
    VE-->>-W: authorization_request
    
    W->>W: Parse authorization request
    
    W->>W: Prepare response     
    
    W->>+VE: Post vp_token response 
    VE->>VE: Validate response and prepare response_code
    VE-->>-W: Return redirect_uri with response_code
    
    W->>UA: Refresh user agent to follow redirect_uri
    UA->>V: Follow redirect_uri passing response_code
    
    V->>+VE: Get wallet response passing response_code 
    VE->>VE: Validate response_code matches wallet response
    VE-->>-V: Return wallet response
    
    V->>UA: Render wallet response 
```

### Cross device

```mermaid
sequenceDiagram    
    participant UA as User Agent
    participant W as Wallet
    participant V as Verifier
    participant VE as Verifier Endpoint
    UA->>V: Trigger presentation 
    
    V->>+VE:  Initiate transaction
    VE-->>-V: Authorization request as request_url
    
    V->>UA: Render request as QR Code

    loop
    V->>+VE: Get wallet response
    VE-->>-V: Return wallet response
    Note over V,VE: Verifier starts polling Verifier Endpoint for Wallet Response
    end

    UA->>W: Scan QR Code, trigger wallet, and pass request
    
    W->>+VE: Get authorization request via request_uri 
    VE-->>-W: authorization_request
    
    W->>W: Parse authorization request
        
    W->>W: Prepare response     
    
    W->>+VE: Post vp_token response 
    VE->>VE: Validate response

    loop
    V->>+VE: Get wallet response
    VE-->>-V: Return wallet response
    end
    
    V->>UA: Render wallet response
```
## Endpoints

**Some Context around the verifier's endpoints:**

A dominant concept around the interactions between a wallet and the verifier is that of a `Transaction`.
A `Transaction` is initiated by a higher order application requesting the presentation of some credential from a wallet holder.   
A `Transaction` comprises several aspects around the interactions between a `wallet` and the `verifier`:

- The `authorization request` sent to the wallet (by value or by reference)
- The response of the wallet to that `authorization request`
- The log of events that occurred throughout the whole process 

`transaction_id` is the identifier assigned to a `Transaction` (result of calling the [initialization endpoint](#initialize-transaction-endpoint)) and it is used in the [VerifierApi](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/VerifierApi.kt) related endpoints.

An `Authorization Request` is an element of a `Transaction` and has to do with the specifics of what is requested from the wallet to present.  
Its identifier is embedded in the request payload sent to the wallet as the `state` claim. This state is then posted back from the wallet to verifier,
along with its response, and this is the way the initial authorization request is associated with the wallet's response.
This identifier is used in the [WalletApi](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/WalletApi.kt) related endpoints.


### Initialize Transaction endpoint

- _Method_: POST
- _URL_: http://localhost:8080/ui/presentations
- _Actor_: [Verifier](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/VerifierApi.kt)

An endpoint to control the content of the authorization request that will be prepared from the verifier backend service. Payload of this request is a json object with the following acceptable attributes:
- `dcql_query`: A json object depicting the query, expressed using DCQL, to be included in the OpenId4VP authorization request.
- `nonce`: Nonce value to be included in the OpenId4VP authorization request.
- `response_mode`: Controls the `response_mode` attribute of the OpenId4VP authorization request. Allowed values are one of `direct_post` or `direct_post.jwt`.  
- `jar_mode`: Controls the way the generated authorization request will be passed. If 'by_value' the request will be passed inline to the wallet upon request, if `by_reference` a `request_uri` url will be returned.
- `request_uri_method`: Optional. When `post`, `request_uri_method` for the Transaction is `post`, when `get` `request_uri_method` for the Transaction is `get`. Applicable only when `jar_mode` is `by_reference`. If omitted, defaults to `VERIFIER_REQUESTJWT_REQUESTURIMETHOD`  
- `wallet_response_redirect_uri_template`: If provided will be used to construct the response to wallet, when it posts its response to the authorization request.   
- `issuer_chain`: If provided, a PEM encoded X509 Certificate chain (including start and end markers) of a Verifiable Credential Issuer trusted during this Transaction.
- `authorization_request_scheme`: If provided, it will be used as the scheme part of the URI contained inside the QR code
- `profile`: Profile that is applicable for this authorization request. Either `openid4vp` or `haip`. When `haip` is used, the requirements of [High Assurance Interoperability Profile](https://openid.net/specs/openid4vc-high-assurance-interoperability-profile-1_0.html#name-openid-for-verifiable-prese) are enforced.  
- `intended_use_id`: If provided, identifies one of the configured Wallet Relying Party Intended Uses to be used with this Transaction. The relevant Wallet Relying Party Registration Certificate will be included in the Authorization Request.
- `registration_certificate`: If provided, a Wallet Relying Party Registration Certificate, serialized using JWS Compact Serialization, to be used with this Transaction.

> [!NOTE]
> `intended_use_id` and `registration_certificate` are mutually exclusive. Use `intended_use_id` to reference a configured Intended Use, or `registration_certificate` to provide your Registration Certificate directly in the Transaction initialization request.

This endpoint can produce either JSON or a QR code depending on the Accept header received. It can either:

- Produce a JSON object with the details of the authorization request.
- Produce a PNG QR code containing the authorization request URI.


**Usage:**

```bash
curl -X POST -H "Content-type: application/json" -d '{  
  "dcql_query": {
    "credentials": [
      {
        "id": "32f54163-7166-48f1-93d8-ff217bdb0653",
        "format": "mso_mdoc",
        "meta": {
          "doctype_value": "eu.europa.ec.eudi.pid.1"
        },
        "claims": [
          {
            "path": ["eu.europa.ec.eudi.pid.1", "family_name"]
          }
        ]
      }
    ],
    "credential_sets": [
      {
        "options": [
          [
            "32f54163-7166-48f1-93d8-ff217bdb0653"
          ]
        ],
        "purpose": "We need to verify your identity"
      }
    ]
  },
  "nonce": "nonce",
  "jar_mode": "by_reference",
  "request_uri_method": "post",
  "issuer_chain": "-----BEGIN CERTIFICATE-----\nMIIDHTCCAqOgAwIBAgIUVqjgtJqf4hUYJkqdYzi+0xwhwFYwCgYIKoZIzj0EAwMw\nXDEeMBwGA1UEAwwVUElEIElzc3VlciBDQSAtIFVUIDAxMS0wKwYDVQQKDCRFVURJ\nIFdhbGxldCBSZWZlcmVuY2UgSW1wbGVtZW50YXRpb24xCzAJBgNVBAYTAlVUMB4X\nDTIzMDkwMTE4MzQxN1oXDTMyMTEyNzE4MzQxNlowXDEeMBwGA1UEAwwVUElEIElz\nc3VlciBDQSAtIFVUIDAxMS0wKwYDVQQKDCRFVURJIFdhbGxldCBSZWZlcmVuY2Ug\nSW1wbGVtZW50YXRpb24xCzAJBgNVBAYTAlVUMHYwEAYHKoZIzj0CAQYFK4EEACID\nYgAEFg5Shfsxp5R/UFIEKS3L27dwnFhnjSgUh2btKOQEnfb3doyeqMAvBtUMlClh\nsF3uefKinCw08NB31rwC+dtj6X/LE3n2C9jROIUN8PrnlLS5Qs4Rs4ZU5OIgztoa\nO8G9o4IBJDCCASAwEgYDVR0TAQH/BAgwBgEB/wIBADAfBgNVHSMEGDAWgBSzbLiR\nFxzXpBpmMYdC4YvAQMyVGzAWBgNVHSUBAf8EDDAKBggrgQICAAABBzBDBgNVHR8E\nPDA6MDigNqA0hjJodHRwczovL3ByZXByb2QucGtpLmV1ZGl3LmRldi9jcmwvcGlk\nX0NBX1VUXzAxLmNybDAdBgNVHQ4EFgQUs2y4kRcc16QaZjGHQuGLwEDMlRswDgYD\nVR0PAQH/BAQDAgEGMF0GA1UdEgRWMFSGUmh0dHBzOi8vZ2l0aHViLmNvbS9ldS1k\naWdpdGFsLWlkZW50aXR5LXdhbGxldC9hcmNoaXRlY3R1cmUtYW5kLXJlZmVyZW5j\nZS1mcmFtZXdvcmswCgYIKoZIzj0EAwMDaAAwZQIwaXUA3j++xl/tdD76tXEWCikf\nM1CaRz4vzBC7NS0wCdItKiz6HZeV8EPtNCnsfKpNAjEAqrdeKDnr5Kwf8BA7tATe\nhxNlOV4Hnc10XO1XULtigCwb49RpkqlS2Hul+DpqObUs\n-----END CERTIFICATE-----",
  "profile": "openid4vp",
  "intended_use_id": "1"
}' 'http://localhost:8080/ui/presentations'
```

**Returns:**
```json
{
  "transaction_id": "STMMbidoCQTtyk9id5IcoL8CqdC8rxgks5FF8cqqUrHvw0IL3AaIHGnwxvrvcEyUJ6uUPNdoBQDa7yCqpjtKaw",
  "client_id": "x509_san_dns:localhost",
  "request_uri": "https://localhost:8080/wallet/request.jwt/5N6E7VZsmwXOGLz1Xlfi96MoyZVC3FZxwdAuJ26DnGcan-vYs-VAKErioQ58BWEsKlVw2_X49jpZHyp0Mk9nKw",
  "request_uri_method": "post"
}
```


To generate a qr code use the following example:

```bash
curl -X POST -H "Content-type: application/json" -H "Accept: image/png" -d '{
  "dcql_query": {
    "credentials": [
      {
        "id": "32f54163-7166-48f1-93d8-ff217bdb0653",
        "format": "mso_mdoc",
        "meta": {
          "doctype_value": "eu.europa.ec.eudi.pid.1"
        },
        "claims": [
          {
            "path": ["eu.europa.ec.eudi.pid.1", "family_name"]
          }
        ]
      }
    ],
    "credential_sets": [
      {
        "options": [
          [
            "32f54163-7166-48f1-93d8-ff217bdb0653"
          ]
        ],
        "purpose": "We need to verify your identity"
      }
    ]
  },
  "nonce": "nonce",
  "jar_mode": "by_reference",
  "request_uri_method": "post",
  "issuer_chain": "-----BEGIN CERTIFICATE-----\nMIIDHTCCAqOgAwIBAgIUVqjgtJqf4hUYJkqdYzi+0xwhwFYwCgYIKoZIzj0EAwMw\nXDEeMBwGA1UEAwwVUElEIElzc3VlciBDQSAtIFVUIDAxMS0wKwYDVQQKDCRFVURJ\nIFdhbGxldCBSZWZlcmVuY2UgSW1wbGVtZW50YXRpb24xCzAJBgNVBAYTAlVUMB4X\nDTIzMDkwMTE4MzQxN1oXDTMyMTEyNzE4MzQxNlowXDEeMBwGA1UEAwwVUElEIElz\nc3VlciBDQSAtIFVUIDAxMS0wKwYDVQQKDCRFVURJIFdhbGxldCBSZWZlcmVuY2Ug\nSW1wbGVtZW50YXRpb24xCzAJBgNVBAYTAlVUMHYwEAYHKoZIzj0CAQYFK4EEACID\nYgAEFg5Shfsxp5R/UFIEKS3L27dwnFhnjSgUh2btKOQEnfb3doyeqMAvBtUMlClh\nsF3uefKinCw08NB31rwC+dtj6X/LE3n2C9jROIUN8PrnlLS5Qs4Rs4ZU5OIgztoa\nO8G9o4IBJDCCASAwEgYDVR0TAQH/BAgwBgEB/wIBADAfBgNVHSMEGDAWgBSzbLiR\nFxzXpBpmMYdC4YvAQMyVGzAWBgNVHSUBAf8EDDAKBggrgQICAAABBzBDBgNVHR8E\nPDA6MDigNqA0hjJodHRwczovL3ByZXByb2QucGtpLmV1ZGl3LmRldi9jcmwvcGlk\nX0NBX1VUXzAxLmNybDAdBgNVHQ4EFgQUs2y4kRcc16QaZjGHQuGLwEDMlRswDgYD\nVR0PAQH/BAQDAgEGMF0GA1UdEgRWMFSGUmh0dHBzOi8vZ2l0aHViLmNvbS9ldS1k\naWdpdGFsLWlkZW50aXR5LXdhbGxldC9hcmNoaXRlY3R1cmUtYW5kLXJlZmVyZW5j\nZS1mcmFtZXdvcmswCgYIKoZIzj0EAwMDaAAwZQIwaXUA3j++xl/tdD76tXEWCikf\nM1CaRz4vzBC7NS0wCdItKiz6HZeV8EPtNCnsfKpNAjEAqrdeKDnr5Kwf8BA7tATe\nhxNlOV4Hnc10XO1XULtigCwb49RpkqlS2Hul+DpqObUs\n-----END CERTIFICATE-----",
  "profile": "openid4vp",
  "registration_certificate": "todoaddvalue?"
}' 'http://localhost:8080/ui/presentations'
```

You can also try it out in [Swagger UI](http://localhost:8080/swagger-ui#/verifier%20api/initializeTransaction).

### Get authorization request

An endpoint to be used by wallet when the OpenId4VP authorization request is passed to wallet by reference as a request_uri.
In essence this is the endpoint that responds to the url included as the `request_uri` attribute of the [Initialize transaction endpoint](#initialize-transaction-endpoint)'s response.

This endpoint also support `request_uri_method` `post`. More details can be found [here](https://openid.net/specs/openid-4-verifiable-presentations-1_0.html#name-request-uri-method-post).

#### request_uri_method: get

- _Method_: GET
- _URL_: http://localhost:8080/wallet/request.jwt/{requestId}
- _Parameters_
  - `requestId`: The identifier of the authorization request
- _Actor_: [Wallet](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/WalletApi.kt)

**Usage:**
```bash
curl https://localhost:8080/wallet/request.jwt/5N6E7VZsmwXOGLz1Xlfi96MoyZVC3FZxwdAuJ26DnGcan-vYs-VAKErioQ58BWEsKlVw2_X49jpZHyp0Mk9nKw
```
**Returns:** The authorization request payload as a signed JWT.

#### request_uri_method: post

- _Method_: POST
- _URL_: http://localhost:8080/wallet/request.jwt/{requestId}
- _Parameters_
    - `requestId`: The identifier of the authorization request
    - `wallet_metadata`: A string containing a JSON object containing metadata parameters of the Wallet
    - `wallet_nonce`: A String value used to mitigate replay attacks of the Authorization Request
- _Actor_: [Wallet](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/WalletApi.kt)

**Usage:**
```bash
curl -X POST https://localhost:8080/wallet/request.jwt/5N6E7VZsmwXOGLz1Xlfi96MoyZVC3FZxwdAuJ26DnGcan-vYs-VAKErioQ58BWEsKlVw2_X49jpZHyp0Mk9nKw \
  -H "Content-Type: application/x-www-form-urlencoded" \ 
  -d "wallet_metadata=...&wallet_nonce=..."
```
**Returns:** The authorization request payload as a signed or, signed and encrypted JWT.

### Send wallet response

- _Method_: POST
- _URL_: http://localhost:8080/wallet/direct_post
- _Actor_: [Wallet](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/WalletApi.kt)

An endpoint available to wallet to post its response. Based on the `response_mode` of the OpenId4VP authorization request this endpoint can 
accept 2 type of payloads:

_**response_mode = direct_post**_

A form post (application/x-www-form-urlencoded encoding) with the following form parameters:
- `state`: The state claim included in the authorization request JWT. Its value matches the authorization request identifier.
- `vp_token`: The requested vp_token.

_**response_mode = direct_post.jwt**_

A form post (application/x-www-form-urlencoded encoding) with the following form parameters:
- `state`: The state claim included in the authorization request JWT. Its value matches the authorization request identifier.
- `response`: A string representing an encrypted JWT (JWE) that contains as claims the form parameters mentioned in the case above    

**Usage:**

```bash
STATE=IsoY9VwZXJ8GS7zg4CEHsCNu-5LpAiPGjbwYssZ2nh3tnkhytNw2mNZLSFsKOwdG2Ww33hX6PUp6P9xImdS-qA
curl -v -X POST 'http://localhost:8080/wallet/direct_post' \
  -H "Content-type: application/x-www-form-urlencoded" \
  -H "Accept: application/json" \
  --data-urlencode "state=$STATE" \
  --data-urlencode 'vp_token={"32f54163-7166-48f1-93d8-ff217bdb0653": [{"id": "123456"}]}'
```

**Returns:**

* Same device case
```HTTP
HTTP/1.1 200 OK
{
  "redirect_uri" : "https://dev.verifier.eudiw.dev/get-wallet-code?response_code=5272d373-ebab-40ec-b44d-0a9909d0da69"
}
```
* Cross device case
```HTTP
HTTP/1.1 200 OK
```

### Get wallet response

- Method: GET
- URL: http://localhost:8080/ui/presentations/{transactionId}?response_code={responseCode}
- Parameters
  - `transactionId`: The initialized transaction's identifier
  - `responseCode`: (OPTIONAL) Response code generated in case of 'same device' case 
- _Actor_: [Verifier](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/VerifierApi.kt)

```bash
curl http://localhost:8080/ui/presentations/5N6E7VZsmwXOGLz1Xlfi96MoyZVC3FZxwdAuJ26DnGcan-vYs-VAKErioQ58BWEsKlVw2_X49jpZHyp0Mk9nKw?response_code=5272d373-ebab-40ec-b44d-0a9909d0da69
```

**Returns:** The wallet submitted response as JSON.

If the response cannot be returned, the endpoint replies with:

- `404 Not Found`, when the `transactionId` is unknown
- `400 Bad Request` with an `error` in the body, when the transaction exists but the response
  is not available:

  | Error | Meaning |
  |---|---|
  | `PresentationNotSubmitted` | The Wallet has not submitted a response yet. Transient: poll again. |
  | `InvalidResponseCode` | The provided `response_code` does not match the one issued for this transaction. Terminal: retrying cannot succeed. |

  Telling these apart matters in the 'same device' case, where the Verifier may follow the
  redirect before the Wallet's submission has been processed.

You can also try it out in [Swagger UI](http://localhost:8080/swagger-ui#/verifier%20api/getWalletResponse).

### Get presentation event log

- Method: GET
- URL: http://localhost:8080/ui/presentations/{transactionId}/events
- Parameters
  - `transactionId`: The initialized transaction's identifier
- _Actor_: [Verifier](src/main/kotlin/eu/europa/ec/eudi/verifier/endpoint/adapter/input/web/VerifierApi.kt)

```bash
curl http://localhost:8080/ui/presentations/5N6E7VZsmwXOGLz1Xlfi96MoyZVC3FZxwdAuJ26DnGcan-vYs-VAKErioQ58BWEsKlVw2_X49jpZHyp0Mk9nKw?response_code=5272d373-ebab-40ec-b44d-0a9909d0da69/events
```

**Returns:** The log of notable events for the specific presentation.

You can also try it out in [Swagger UI](http://localhost:8080/swagger-ui#/verifier%20api/getPresentationEvents).

### Validate an MSO MDoc DeviceResponse

A utility endpoint used to validate an MSO MDoc DeviceResponse. Currently, the following checks are performed:
1. Verifies the provided value is an MSO MDoc DeviceResponse encoded using Base64 URL Safe encoding
2. Contains MSO MDoc Documents that:
   1. Contain non-expired ValidityInfo
   2. Are of the expected docType
   3. Contain IssuerSigned items with valid Digests
   4. Are signed by a trusted Issuer (checked against a configured Trust Validator Service or a provided X.509 Certificate Chain)
   5. In case MSO contains a Status List Token reference, ensure the Document is not revoked (if Status List Token checks are enabled)

> [!IMPORTANT]
>
> This Endpoint is designed for debugging purposes. It reports all verification errors exhaustively — all checks are performed even when critical ones such as signature verification fail — so that you can identify as many issues as possible in a single request.


- Method: POST
- URL: http://localhost:8080/utilities/validations/msoMdoc/deviceResponse
- Content-Type: application/x-www-form-urlencoded
- Parameters:
   - device_response: The MSO MDoc DeviceResponse encoded using Base64 URL Safe encoding  
   - issuer_chain: X509 Certificate Chain used for trust verification, overrides the globally configured trust verification mechanism

**Usage:**
```bash
curl -v -X POST 'http://localhost:8080/utilities/validations/msoMdoc/deviceResponse' \
  -H "Content-type: application/x-www-form-urlencoded" \
  -H "Accept: application/json" \
  --data-urlencode "device_response=o2d2ZXJzaW9uYzEuMGlkb2N1bWVudHOBo2dkb2NUeXBld2V1LmV1cm9wYS5lYy5ldWRpLnBpZC4xbGlzc3VlclNpZ25lZKJqbmFtZVNwYWNlc6F3ZXUuZXVyb3BhLmVjLmV1ZGkucGlkLjGB2BhYT6RmcmFuZG9tUEXjK7Y2ozEyo1cV38gioLxoZGlnZXN0SUQEbGVsZW1lbnRWYWx1ZfVxZWxlbWVudElkZW50aWZpZXJrYWdlX292ZXJfMThqaXNzdWVyQXV0aIRDoQEmoRghWQLmMIIC4jCCAmmgAwIBAgIUaJK7OBpIQJ15sETltVo4Oe7zkbwwCgYIKoZIzj0EAwIwXDEeMBwGA1UEAwwVUElEIElzc3VlciBDQSAtIFVUIDAxMS0wKwYDVQQKDCRFVURJIFdhbGxldCBSZWZlcmVuY2UgSW1wbGVtZW50YXRpb24xCzAJBgNVBAYTAlVUMB4XDTI0MTAxMDA5NTM1MVoXDTI2MDEwMzA5NTM1MFowUzEVMBMGA1UEAwwMUElEIERTIC0gMDA2MS0wKwYDVQQKDCRFVURJIFdhbGxldCBSZWZlcmVuY2UgSW1wbGVtZW50YXRpb24xCzAJBgNVBAYTAlVUMFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEXboaixZVp_52Qq0v4OdYHIJ_QQ0u7Re4rh7OXtk9shmgaCvTJkOEGgawEPFuoH1bDfyP4EPkSiXOrtpwAMdiRKOCARAwggEMMB8GA1UdIwQYMBaAFLNsuJEXHNekGmYxh0Lhi8BAzJUbMBYGA1UdJQEB_wQMMAoGCCuBAgIAAAECMEMGA1UdHwQ8MDowOKA2oDSGMmh0dHBzOi8vcHJlcHJvZC5wa2kuZXVkaXcuZGV2L2NybC9waWRfQ0FfVVRfMDEuY3JsMB0GA1UdDgQWBBRvpijzc7AgPsNYos4qpt66AbAGDDAOBgNVHQ8BAf8EBAMCB4AwXQYDVR0SBFYwVIZSaHR0cHM6Ly9naXRodWIuY29tL2V1LWRpZ2l0YWwtaWRlbnRpdHktd2FsbGV0L2FyY2hpdGVjdHVyZS1hbmQtcmVmZXJlbmNlLWZyYW1ld29yazAKBggqhkjOPQQDAgNnADBkAjBBkXCtr6HX8v9hdPqCZwL-75uurOWXUElNUW6GgXNfKBAFN24QQRzEde-Lt0TNZxYCMHkgTqhnfn4pXCRiMdv8qsA2ehnlcDkkQQlHkNEr5FSw5HJD2oIKUvk9dOqRvA9qRFkDktgYWQONpmd2ZXJzaW9uYzEuMG9kaWdlc3RBbGdvcml0aG1nU0hBLTI1Nmx2YWx1ZURpZ2VzdHOhd2V1LmV1cm9wYS5lYy5ldWRpLnBpZC4xsABYIISopvEiMTD6UAMrJ5lonKwDaAfeocslSwz9C77lqo9jAVgg04n_N2pZZRmZu7WSyf3jpwTHaanL-gAlUEQEtkm20fMCWCACqny1LcoRuLIcQeRnFYVmg5BxE7NLJW6Wv7s-laujcQNYIJ6gZtEkkqRyF3xgytoHsWQw1lkRmmAlKFl2GQCXtO8kBFggIN5ygByNwfvO5BGkp8V5WQmWhotd1Cc_7km7-YBmWZsFWCDtsQtSKoaIwyFpuoMsF2bq5alkZ6A8nsuQ6cjp9DK_aQZYICNQ7MIlnzAwHN_ZNSan7m3Dw1isOGseX4-s9rhhsZ_ZB1ggPVpASuGsxDCE67L1wySHy5mkxwC4lR8c-OWJL6xSkEoIWCCX15QP5WFu8Nkd1lz_Kmz5Xl63hGDJnRkQHBm1yX_hfQlYILzK5B4_YscodvPMYHFPq98Wi1T86WnDVJxJ9GZnSGo_ClggVEWmvhfDG1RmciC29spLFhZ1ro3JB0Vs7gfuza22lEILWCAMkABC69jIzOCGMPAXT4oGsktVEQR11O-jkJmsWecguQxYIHu_cEW0m1jXanDGclvBD6Qs8ItwEfG3Yhmr-5tJnAJdDVggEs4oE3XYwkytwPrn25cK6cGHS3TSjXXMdH2bPjl4-skOWCBgI846KOSp9lZQufDjCWLaJ98r0W9HotJ1P8EnVQ23IA9YIDd2IfF_LuqJrYmqGnwi1E_Bcaxek2lt6TfXd6ZsicQtbWRldmljZUtleUluZm-haWRldmljZUtleaQBAiABIVggaXqhrYpkfmtXeeqvRy2Dz3IAnyAJlyR-T9_sltd1HoUiWCBktRkYNObdYEQb8o8lH9lRriMpkIjtDADQxSkistiAWGdkb2NUeXBld2V1LmV1cm9wYS5lYy5ldWRpLnBpZC4xbHZhbGlkaXR5SW5mb6Nmc2lnbmVkwHgeMjAyNC0xMC0xMVQwNzoyOToxMi43NTMwODkyMTRaaXZhbGlkRnJvbcB4HjIwMjQtMTAtMTFUMDc6Mjk6MTIuNzUzMDg5MjE0Wmp2YWxpZFVudGlswHgeMjAyNC0xMS0xMFQwNzoyOToxMi43NTMwODkyMTRaWEDwrKDUD7KRPFuZaXsbyU_EV60P36qjUQyoHnoeaUBo99oNZ8jIwOsAoFQ_S-JSmddlsbdrLAjLRUjBQkFkpfKebGRldmljZVNpZ25lZKJqbmFtZVNwYWNlc9gYQaBqZGV2aWNlQXV0aKFvZGV2aWNlU2lnbmF0dXJlhEOhASag9lhAIqtDVriPApFjL3jWiWwK0rejVK95wJ5UyqUjiY03YmQehGQ9kk1AEzED0I7JlxlIWtrdK6R4DpwJJw82NJ14bWZzdGF0dXMA"
```

**Returns:**

If validation succeeds, a simplified view of the successfully validated MSO MDoc Documents is returned.
```json
[
    {
        "docType": "eu.europa.ec.eudi.pid.1",
        "attributes": {
            "eu.europa.ec.eudi.pid.1": {
                "age_over_18": true
            }
        }
    }
]
```

If validation fails a detailed error response is returned, informing the user of any violations.
```json
{
    "type": "InvalidDocuments",
    "invalidDocuments": [
        {
            "index": 0,
            "documentType": "eu.europa.ec.eudi.pid.1",
            "errors": [
                "InvalidIssuerSignedItems"
            ]
        }
    ]
}
```

You can also try it out in [Swagger UI](http://localhost:8080/swagger-ui#/utility%20api/validateMsoMdocDeviceResponse).

### Validate an SD-JWT VC

A utility endpoint used to validate an SD-JWT VC. Currently, the following checks are performed:
1. Is an SD-JWT VC serialized using compact serialization
2. Is signed by a trusted Issuer (checked against a configured Trust Validator Service or a provided X.509 Certificate Chain)
3. It is active and not expired
4. In case it contains a Status List Token reference, ensure it is not revoked (if Status List Token checks are enabled)
5. Contains a valid Key-Binding JWT (with the provided Audience, and Nonce)

> [!IMPORTANT]
>
> This Endpoint is designed for debugging purposes. It reports all verification errors exhaustively — all checks are performed even when critical ones such as signature verification fail — so that you can identify as many issues as possible in a single request.

- Method: POST
- URL: http://localhost:8080/utilities/validations/sdJwtVc
- Content-Type: application/x-www-form-urlencoded
- Parameters:
   - sd_jwt_vc: The serialized SD-JWT VC
   - nonce: The Nonce expected in the Key-Binding JWT
   - audience: The Audience expected in the Key-Binding JWT
   - issuer_chain: X509 Certificate Chain used for trust verification, overrides the globally configured trust verification mechanism


**Usage:**
```bash
curl -v -X POST 'http://localhost:8080/utilities/validations/sdJwtVc' \
  -H "Content-type: application/x-www-form-urlencoded" \
  -H "Accept: application/json" \
  --data-urlencode "sd_jwt_vc=eyJ4NXQjUzI1NiI6IjZxdWNSb0JncDRGVktYLUtjSGpLNGNaSDh2M0hfbnFzV0xqRDJXZ0Jxd1kiLCJ4NWMiOlsiTUlJRGVUQ0NBeCtnQXdJQkFnSVVYT0laRDhNNzBZcXNWQWxoeHdkQ0xUQWZmV293Q2dZSUtvWkl6ajBFQXdJd1Z6RVpNQmNHQTFVRUF3d1FVRWxFSUVsemMzVmxjaUJEUVNBd01qRXRNQ3NHQTFVRUNnd2tSVlZFU1NCWFlXeHNaWFFnVW1WbVpYSmxibU5sSUVsdGNHeGxiV1Z1ZEdGMGFXOXVNUXN3Q1FZRFZRUUdFd0pGVlRBZUZ3MHlOakE1TWpreE1EVXlNRFJhRncweU56RXlNak14TURVeU1ETmFNSGd4SURBZUJnTlZCQU1NRjB0dmRHeHBiaUJKYzNOMVpYSWdSRk1nUkVWV0lEQXpNUmd3RmdZRFZRUmhEQTlNUlVsRlZTMHhNak0wTlRZM09Ea3hMVEFyQmdOVkJBb01KRVZWUkVrZ1YyRnNiR1YwSUZKbFptVnlaVzVqWlNCSmJYQnNaVzFsYm5SaGRHbHZiakVMTUFrR0ExVUVCaE1DUlZVd1dUQVRCZ2NxaGtqT1BRSUJCZ2dxaGtqT1BRTUJCd05DQUFRR0xnelp0b0pneS8rbXFNbG1MelpDdmY3UHc5ZmNCZjRKV2tVdDVKeGNNRXlwZ2w3ZUVleXlsak9IZmFrS1h4eTFKM0dzQTBtU2JORGNTNnN0clRsZ280SUJwakNDQWFJd0RBWURWUjBUQVFIL0JBSXdBREFmQmdOVkhTTUVHREFXZ0JSQ1VGQytFTGdROEoxRVhJMi9xeEFJN2lmY1NUQlpCZ2dyQmdFRkJRY0JBUVJOTUVzd1NRWUlLd1lCQlFVSE1BS0dQV2gwZEhCek9pOHZjSEpsY0hKdlpDNXdhMmt1WlhWa2FYY3VaR1YyTDJGcFlTOVFTVVJKYzNOMVpYSkRRVEF5TFVWVkxtTmhZMlZ5ZEM1d1pXMHdNQVlEVlIwUkJDa3dKNFlsYUhSMGNITTZMeTlrWlhZdWFYTnpkV1Z5TFdKaFkydGxibVF1WlhWa2FYY3VaR1YyTHpBdUJnTlZIU0FFSnpBbE1DTUdBeW9EQkRBY01Cb0dDQ3NHQVFVRkJ3SUJGZzVsZUdGdGNHeGxMbkJ2YkdsamVUQWJCZ05WSFNVRUZEQVNCZ2NvZ1l4ZEJRRUNCZ2NvZ2JVMEJBRUNNRU1HQTFVZEh3UThNRG93T0tBMm9EU0dNbWgwZEhCek9pOHZjSEpsY0hKdlpDNXdhMmt1WlhWa2FYY3VaR1YyTDJOeWJDOXdhV1JmUTBGZlJWVmZNREl1WTNKc01CMEdBMVVkRGdRV0JCUXU0VVZDTWRnbDlTODhLUXJtWE1nUDlKVnRMREFPQmdOVkhROEJBZjhFQkFNQ0I0QXdJd1lJS3dZQkJRVUhBUU1FRnpBVk1CTUdCZ1FBamtZQkJqQUpCZ2NFQUl2c1RnRUJNQW9HQ0NxR1NNNDlCQU1DQTBnQU1FVUNJR0ZGUmc5bTRWek5EMVBEbHNRY0FwTlNCTmhtSkdWK2E1bW94NDNwbkJBMEFpRUFwRC9MY2tWUXgzcUp6VnhvWi85cHVxL3ZiTlcvdi9nbTMwZ0hteE1YdmVJPSJdLCJraWQiOiJsb3RlLnBpZC1wcm92aWRlci5xY3R5cGUiLCJ4NXUiOiJodHRwczovL2Rldi5pc3N1ZXItYmFja2VuZC5ldWRpdy5kZXYvc2lnbmluZy1jZXJ0aWZpY2F0ZXMvc2Qtand0LXZjL3VybiUzQWV1ZGklM0FwaWQlM0ExIiwidHlwIjoiZGMrc2Qtand0IiwiYWxnIjoiRVMyNTYifQ.eyJfc2QiOlsiQ1diRG5PQzdYUDF5cGZnZzBTUS0yb09NMjg0S3YwSlQtaWM0N0oyMUtTOCIsIlpIaHdyUGNNOF9xTDRKekJkYUJQRDBmaDgtb2J4SGRoWGpFYVRXZ2xDdmciLCJ1d3FUd0Y1TXZ6cGl6NVVxT3hOOGZrVXFnNkFBQjBldkNmMVRtOW5TQ3hnIiwiU2lMYVdHbFJwTUNhbzlvT09xZVpaX05saUVHUHgzOVJfS3RGWWpyeGJESSIsIlRyNkFEcUlxMnYxRzZmbGRyc3J2aTZzbWptZFZIYlBqSDZTOXhsZGdJZ1EiLCIzdHNESjRmZy1kLVRKMWYtWno1X0JsTk1BTk9kY2lLbW9Uc1kxbE9waktJIiwiUGZabGRJZzZxbU41T0p6TjRjZnE5dVVkdFVKOWg5YjZ5NGE4a3FsWlpsbyIsImtnX3NHdWlhVUNKUEN4M3RCdVdCSHA0cUFXbTBGb3dEellZN1hRR0tPbUEiLCJWNEhZVjRsYmNBWmlTcnpKdXE1ZER2V05iQnpza0dzUWJvZWh3RW9XeTZRIiwiZFZUOF9ucmo4ZGtxV3hsRWNzUTc2TmxoN3VKT0ZndjNoaHFrZXYzTkV0byIsIm9PTGJMSlVtWElYWDVnbm00ekZsQVJiVEFsV0xSbUdxTWRrazJPNXotQlkiLCJyX3dXdmdsVjYyNkJVdVhhdUwtZWtXSW0zTjJMOGRVYWdxNTNTeVIxZjBJIiwiRVpNbHdoS1g2N0xzZTNhSGRYTl9qUzV6LVkxZFZPS3ZaMl8tZTBBUjFwMCIsInY2QUwyUG03VXVJUnFWUjIxMXlwYnZOb2hYYWpvREFpR3lHcVJlVjVKWkkiLCJMVHVGaEsyZHFlQ09FUjlpWUU0RDZxUndQUFVjMjBpU3g2OE00U1g3MWE4IiwiQ1hqb1drSWRQM2duZ09PVGk3cXJweDBNUDM5X0NSaXp0NU4zZ1hVYnFzZyJdLCJ2Y3QiOiJ1cm46ZXVkaTpwaWQ6MSIsIl9zZF9hbGciOiJzaGEtMjU2IiwiaXNzIjoiaHR0cHM6Ly9kZXYuaXNzdWVyLWJhY2tlbmQuZXVkaXcuZGV2IiwiY25mIjp7Imp3ayI6eyJrdHkiOiJFQyIsImNydiI6IlAtMjU2Iiwia2lkIjoiZjdkN2U5ZGItY2VjNC00MmVmLWE0ZDUtZmRjY2MxNDhhZGVjIiwieCI6IlU2NmlBa3hLMXNlT2FnZ3daSUxRa1NZUDJaUnhMMkVMa2lfX0RpRE1NamMiLCJ5IjoiQ1Q2NFNkTUFUZmtXempiWlNZME5jZ1JHVWlNQjFGc1R3TDZadUlGVzJBVSJ9fSwiZXhwIjoxNzk5NDA0NDg2LCJpYXQiOjE3OTY3MjYwODYsInN0YXR1cyI6eyJzdGF0dXNfbGlzdCI6eyJpZHgiOjg4OTIsInVyaSI6Imh0dHBzOi8vZGV2LnJldm9jYXRpb24uZXVkaXcuZGV2L3Rva2VuX3N0YXR1c19saXN0L0ZDL3VybjpldWRpOnBpZDoxLzQ0N2ExMGE4LTNhODgtNDJiZC1iZmJlLTFhNDRhZGExOTk1NiJ9fX0.j3RYXDA7rlRHHXBS-kVtlsK3FAR13O3D3GFpu_oOtR7C52ya37hD7uReNVHm3Kp4zf1epXVJoHXtNV-_CgUQTg~WyJxbWhFUTJyM1MxSWtrS1NlMTdkNERnIiwiZmFtaWx5X25hbWUiLCJOZWFsIl0~WyJUcFdxM1BBX2RhZ0h5dTNWZkk5cERBIiwiZ2l2ZW5fbmFtZSIsIlR5bGVyIl0~WyI5VExmSy1selJUQWRnckx1YjBGaUp3IiwiYmlydGhkYXRlIiwiMTk1NS0wNC0xMiJd~WyI1Wkpreld4LXBFZVhfNUZfb0hpcDJ3IiwiY291bnRyeSIsIkFUIl0~WyI3MzFvWTVkRU5oc09VVEVnb1FzbWx3IiwibG9jYWxpdHkiLCIxMDEgVHJhdW5lciJd~WyI5cWNCRjRHbTB0SmhoVmtfdmEyekZnIiwicGxhY2Vfb2ZfYmlydGgiLHsiX3NkIjpbIld2VVZwcTlwWjJpc0xpUnlSRXZGeWY2N2lfell3eW5pOTNQWldfa3NPY0EiLCJWRXE1Z2JFc2J6aURmMFVHaG1CaFE0c1Q1N1dzQm1NV3NHYUVkZmdtT0FvIl19XQ~WyJ1QnRQb192b1J0dGdBOWNUbFRJeHR3IiwiQVQiXQ~WyJ2MWoybk5XaTQ1Y0E4YTEtZXlwcmx3IiwibmF0aW9uYWxpdGllcyIsW3siLi4uIjoiOVN6UU90R3o2dWFvVnFDd1BhTVNuU2c4Y0ZvTGozNmE1WnhJYmlvUzRLZyJ9XV0~WyJuRU9xLVZ3dGI4UTNxMGE5cTliam93Iiwic3RyZWV0X2FkZHJlc3MiLCJUcmF1bmVyIl0~WyJDcnN0TU9HaWVRUFVDZmhrWW5lNjBnIiwibG9jYWxpdHkiLCJHZW1laW5kZSBCaWJlcmJhY2giXQ~WyJtY3NCT1Vha1g1b3BsaHd3aEdPMVBBIiwicmVnaW9uIiwiTG93ZXIgQXVzdHJpYSJd~WyJLWFhXeDdiZmxiM05PbnU2UmVXbUZnIiwicG9zdGFsX2NvZGUiLCIzMzMxIl0~WyJ0dWRwTW9TWl9GdEJ4N04ybTB0VXhRIiwiY291bnRyeSIsIkFUIl0~WyJOVkpTVTdqNlJJdmRSd0VzeUVDNGZRIiwiYWRkcmVzcyIseyJfc2QiOlsiWENoVHBqZnJJNlZ1VnhpcWpuRWZjX2tjclhNbFpmclhFSmNCeXo0Nk1MQSIsIklGc1pZZmIzY2ppdS1PN05sSE1uTUxkTk1aTl9RVzJsSXF0RFlnMkxIOWsiLCJjMVRDXzlocFhGbThVQ2t3ZlFYNXA3UUhBVkNHanJHMkN2Z1hqejIyNXprIiwiMURuU3lRRFNUTXhSVkdxeWd0dDN2YXBCT2hVVnI4VXlFWExfQk1wSk5ocyIsInhBellwcEs3SnJRTk93WDdoRGc0UTl3ZVduai1Vc1RYSVBRcHNaNEhQQWMiXX1d~WyJjSUNwTTI4RTgtMWpPOWNYTXpzZm9BIiwicGVyc29uYWxfYWRtaW5pc3RyYXRpdmVfbnVtYmVyIiwiQVQtMDAwMDAwMDEiXQ~WyJ5bDg2aktobHhHZ1dMSWFjQUF5a1Z3IiwicGljdHVyZSIsImRhdGE6aW1hZ2UvanBlZztiYXNlNjQsLzlqLzRRQ01SWGhwWmdBQVNVa3FBQWdBQUFBRkFCb0JCUUFCQUFBQVRBQUFBQnNCQlFBQkFBQUFWQUFBQUNnQkF3QUJBQUFBQWdBQUFCTUNBd0FCQUFBQUFRQUFBR21IQkFBQkFBQUFYQUFBQUFBQUFBQUFBR0FBQUFBQkFBQUFZQUFBQUFFQUFBQURBQUNRQndBRUFBQUFBQUlEQUFHUkJ3QUVBQUFBQVFJREFBR2dBd0FCQUFBQUFRQUFBQUFBLytFQlBXaDBkSEE2THk5dWN5NWhaRzlpWlM1amIyMHZlR0Z3THpFdU1DOEFQRDk0Y0dGamEyVjBJR0psWjJsdVBTTHZ1NzhpSUdsa1BTSWlJRDgrQ2dvOGNtUm1PbEpFUmlCNGJXeHVjenB5WkdZOUltaDBkSEE2THk5M2QzY3Vkek11YjNKbkx6RTVPVGt2TURJdk1qSXRjbVJtTFhONWJuUmhlQzF1Y3lNaUlENEtQSEprWmpwRVpYTmpjbWx3ZEdsdmJpQjRiV3h1Y3pwQmMzQnZjMlZKYldGbmFXNW5QU0pvZEhSd2N6b3ZMM0J5YjJSMVkzUnpMbUZ6Y0c5elpTNWpiMjB2YVcxaFoybHVaeThpUGdvOFFYTndiM05sU1cxaFoybHVaenBKYldGblpWRjFZV3hwZEhrK056VThMMEZ6Y0c5elpVbHRZV2RwYm1jNlNXMWhaMlZSZFdGc2FYUjVQand2Y21SbU9rUmxjMk55YVhCMGFXOXVQZ29OQ2p3dmNtUm1PbEpFUmo0S1BEOTRjR0ZqYTJWMElHVnVaRDBuY2ljL1B2L2JBRU1BQ0FZR0J3WUZDQWNIQndrSkNBb01GQTBNQ3dzTUdSSVREeFFkR2g4ZUhSb2NIQ0FrTGljZ0lpd2pIQndvTnlrc01ERTBORFFmSnprOU9ESThMak0wTXYvYkFFTUJDUWtKREFzTUdBME5HREloSENFeU1qSXlNakl5TWpJeU1qSXlNakl5TWpJeU1qSXlNakl5TWpJeU1qSXlNakl5TWpJeU1qSXlNakl5TWpJeU1qSXlNdi9BQUJFSUFuSUNjZ01CSWdBQ0VRRURFUUgveEFBZkFBQUJCUUVCQVFFQkFRQUFBQUFBQUFBQUFRSURCQVVHQndnSkNndi94QUMxRUFBQ0FRTURBZ1FEQlFVRUJBQUFBWDBCQWdNQUJCRUZFaUV4UVFZVFVXRUhJbkVVTW9HUm9RZ2pRckhCRlZMUjhDUXpZbktDQ1FvV0Z4Z1pHaVVtSnlncEtqUTFOamM0T1RwRFJFVkdSMGhKU2xOVVZWWlhXRmxhWTJSbFptZG9hV3B6ZEhWMmQzaDVlb09FaFlhSGlJbUtrcE9VbFphWG1KbWFvcU9rcGFhbnFLbXFzck8wdGJhM3VMbTZ3c1BFeGNiSHlNbkswdFBVMWRiWDJObmE0ZUxqNU9YbTUranA2dkh5OC9UMTl2ZjQrZnIveEFBZkFRQURBUUVCQVFFQkFRRUJBQUFBQUFBQUFRSURCQVVHQndnSkNndi94QUMxRVFBQ0FRSUVCQU1FQndVRUJBQUJBbmNBQVFJREVRUUZJVEVHRWtGUkIyRnhFeUl5Z1FnVVFwR2hzY0VKSXpOUzhCVmljdEVLRmlRMDRTWHhGeGdaR2lZbktDa3FOVFkzT0RrNlEwUkZSa2RJU1VwVFZGVldWMWhaV21Oa1pXWm5hR2xxYzNSMWRuZDRlWHFDZzRTRmhvZUlpWXFTazVTVmxwZVltWnFpbzZTbHBxZW9xYXF5czdTMXRyZTR1YnJDdzhURnhzZkl5Y3JTMDlUVjF0ZlkyZHJpNCtUbDV1Zm82ZXJ5OC9UMTl2ZjQrZnIvMmdBTUF3RUFBaEVERVFBL0FQZjZLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0t3L0VQakRRdkMwQWwxalVJcmJJeXFFNWR2b3ZVMEFibE1sbWpnakx5eUxHZzZzeHdCWHo3NGovYUx1R1o0ZkRlbVJvdlFUM1lMRWoxQ2dqSDQ1cnlqWC9IWGlYeFBLWDFUVnJpVmUwU0hZZy80Q3VCUUI5VmF6OFZQQnVoQmhjNjFETElPa2R1REtUK0tqSDYxNTlySDdSK214aDEwZlJybWR1aXZjdXNZK3VCazE4NTBVQWV0WC93QzBINHR1VlpiV0d4dFFlNnhsaVB6TmN2cUh4VThhYWlwV1hYcnVORDFXRjlnUDVkcTQyaWdEV2w4UzYzUG56ZFd2SHovZW1KcWpMZlhVMmZNdUpILzNtelZlaWdDV080bWgvd0JWSTZmN3B4VnlQWDlXaElNV3BYU1kvdXlrVm5VVUFkTllmRUh4YnByNXR0ZnYxSDkwekVyK1ZkUnAzeDM4YVdUQVN6MjEybnBORnorWU5lWTBVQWU5YVQrMGpNcEs2dm9TdXY4QWZ0WmNIL3ZsdjhhNzdSL2pmNEsxYllyM3MxakszOEYxRVJ6OVZ5UDFyNUhvb0ErOHJEVnRQMVNFVFdGNUJkUitzTWdiK1ZYYStEOU0xclU5R25XZlRiNjR0WkFjZ3hPUlhxSGgzOW9MeEpwMnlMVjRMYlVvRnh1ZmI1Y3BIKzhQbC84QUhhQVBxQ2l1SDhJL0ZYd3g0dEt3MjkyTGE5SS80OXJnaFdKLzJUMGF1NEhJb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaW1zUXFsbUlBSFVtZ0IxWXZpSHhSbzNoYXhOM3JGL0hiUjQ0VS9NNy83cWprMTVwOFF2amxhYUU4bW1lSEZpdmI0Y1BjTWN4Ui9USDNqWHp4cmV2Nm40aTFDUysxUzhrdVozT1NXUEE5Z09nRkFIcWZqSDQrNnJxaGt0ZkQwUjArMlBIbms1bFlmK3kvaFhrRjNlWE4vY3ZjM2M4azg3bkxTU01XWS9pYWdvb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdCUVNEa1YzL0FJUitMM2lid3JzaCswbStzbDQrejNMRnNEMEI2aXZQNktBUHNid1g4VlBEdmpOVmdnbk5ycUdQbXRKK0dQOEF1bm8zNGMxM05mQXR2UE5iVEpOQkk4VXFIS3Vod1FmclhzZmdYNDhhanBYbFdIaVZUZldZK1VYSS93QmNnOS83MzgvZWdENlhvcW5wbXBXZXI2ZkRmV0Z6SGNXMHFoa2tRNUJGWEtBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb3JKOFErSXRPOE1hUFBxZXFUQ0tDSVp4L0U1N0tvN2swQVdOVjFheDBUVHBiL0FGRzVTM3RZaGxwSE9COUI2bjJyNW0rSS93QVpyL3hPODJtNks4bG5wQitVc3BLeVRqL2E5QWZUODY1NzRnL0VqVS9IVjhmTXpiNmRHMlliVld5Qjd0Nm11SW9BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQTZ2d1Q0OTFqd1JxYTNOak16MnJIOTlhT3g4dVFmVHNmZXZxandQOEFFRFIvSFduR2V3azh1Nmo0bnRaRDg4WjlmY2U0cjRzclQwTFh0UzhONnBGcU9sM0xRWE1aNEk2RWVoSGNVQWZkbEZlZi9EajRuV0hqbXlFVWdXMjFhTlI1dHZ1NGYxWmZiMjdWNkJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSbWpOQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZWcjI5dDlPc3A3eTdsV0szZ1F5U08zUlZBeVRRQlYxN1hkUDhBRGVrVGFucWR3c052RU9wUExIc29IY24wcjVCOGZlTzcvd0FjYTdKZFR1eVdVYll0YmJQeXhyNis1UFVtdEg0bi9FYTU4YzZ3RmlCaDB1MkpXM2kzY3Q2dTN1YTRDZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUxlbWFsZDZScU1GL1lUdkJkUU52amtRNElQK0h0WDF0OE0vaU5hZU9kSjJTdWtXclc0QW5nemdzUDc2anVEWHg5V25vR3UzL2h2V0lOVTAyWXgzRUxaSG93N2crMUFIM1pSWEsrQS9HdG40MzhPeGFoQmlPNVVCYm1ET2ZMZnYrSHBYVlVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlh6ajhjZmlRMS9jeStGZEp1UjlraGJGNDhaLzFqZy9jejZBOWZjVjZYOFhQSEtlRHZDN1JRUC9BTVRPK1ZvN2NEK0VmeE1mcG12a1YyWjNaMkpMTWNrbnVhQUcwVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBZGQ4UGZHOTU0SDhSdzNrY2pOWlNFSmRRZG5UL0VkUjlLK3h0TzFHMTFiVG9MK3htV2EyblVQRzZuSUlyNExyM0g0QitPbHNyK1h3eHFFcDhpNUllMFpqd3NuZGZ4R1B5b0EranFLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLZ3U3dUd4czU3dTVjUndRSTBrakhvRkF5VFU5ZU9mSC94YU5NOE14K0g3ZVRGenFCRFM0UEt4S2MvcVFCK2RBSGgveEQ4WHplTlBGbHhxVHNSYnIrNnQ0ODVDSVA2bmsxeWRGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVZMYlhNdG5jeDNFRHNrMFRCMGRUZ2dpb3FLQVBzLzRiZU1vL0dmaEMydm1kZnRrUUVWMG83U0RxY2UvWDhhN0N2azM0SitMeDRiOFpSMk54SVZzdFNZUU56d3JuaFQrZUIrTmZXVkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSaWpGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBeVdSSVkya2RncUtNbGowQXI0bzhlZUo1ZkYzaSsvMVIzSmhhUXJBdjkyTUhDL3BpdnBqNHkrSXg0ZitIOTJzYmxibSsvMGFMYWVlZnZIOHY1MThoVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFQamthS1JaRVlxNmtGU09vSTcxOW5mRGJ4VC93bG5ncXkxQjJVM0tqeXA5djk5UnovQUVyNHVyMjc5blR4SDltMXpVTkFtYjVMdUlUUTU3T25VZmlHL1NnRDZSb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0thN3JHak94d3FqSlBvS0FQbVg5b2JYbnZmRjlyb3lOKzRzTGNNUm4vbG81eWYvQUIwSlhqbGIvalhWZjdjOGFhdnFQT0pybHR1ZjdvK1Vmb0JXQlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVnRlRXRabDhQK0s5TzFTTDcwRXlrak9NcWVDUHlKckZvb0ErKzdlZExtMmluajVTVkE2L1FqSXFTdU0rRk9zblhQaHRvOXk3YnBZNGpBK1RrNVJpb3orQUZkblFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVnpYeEIxVnRGOEI2eGZvY09sdVZVNTZGaUZINm11bHJ6SDQ5M3B0ZmhmY3dnNCsxWE1VUDF3Mi8vd0Jrb0ErVDJZdVNXT1NUa21rb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBUHBEOW5IVTJtMEhWdE1Za3JienJLbWV3WVkvbXByMit2bVQ5blcrTVBqRy9zOXgyM0ZybmIySlU1L3FhK202QUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUN2RGYya3JwbDBQUmJQOEFoZTVhVS84QUFWeC83Tlh1VmZQdjdTc3dFdmg2RU1DZHM3a2VuM0JuL1BwUUI0RlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFkNzhITHhyUDRvYVF5bi9BRmpORWZvd3hYMkZYeFg4TlpURjhTZkQzKzFmUkwrYkFWOXFVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZmTnY3U0xrK0pOSFhzTFYvL0FFSVY5SlY4NS90S1FNdXNhRFBqNVhnbFRQdUdYL0dnRHd5aWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQTMvQkxtUHg1NGZrWHF1bzI1LzhpTFgzQlh4SjhQNGhOOFEvRHFIcC9hTUJQMEVncjdib0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLOEQvYVZqemIrSDVQN3JUTCtlMy9DdmZLOGQvYUxzUFA4QUJOaGVxT2JlK1VIL0FIV1ZoL1BGQUh6RlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFkajhMSWZPK0plaERHZHQwamZrYzE5blY4bi9BZlR4ZS9FaUdaaDh0ckE4bi9Bc1lGZldGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJYQi9HV3grMy9DeldFQzVlSVJ5cjdZa1hQNlpydktvYTFwNmFyb2w5WVNESzNFRHhIMnlNWm9BK0Q2S3RhaGFQWWFqZFdjcWxYZ2xhSmdlb0lPS3EwQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBSHUvN04ybjd0UTF2VVQvQkhIRXYxSkpQOUsraUs4cytBV2tMcC93QU9VdlNtSk5RdUpKU1QxMnFkZy84QVFUK2RlcDBBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFIeDk4Wk5IL3NmNG1ha3FyaUs2MjNNZjBZYy8rUEJxNEd2b3o5b3J3NmJqVGRPOFFScjg5c1RiekVEcXBPVi9JN3Z6cjV6b0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLa3Q0bXVMaU9GUHZTTUZIMUp4VWRlZ2ZCdnc0ZkVQeEN0QTY1dDdJRzZseU9DRklBSDVrVUFmVkhoZlMxMFh3dHBlbXF1UHM5c2lNUDhBYXg4MzY1clhvb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FNYnhUb2tYaVB3enFHa3pLQ0xpRmtVbnMyUGxQNTE4UDNOdkxhWE10dk9oU2FKeWpvZXFzRGdqODYrK2ErWGZqMTRQR2plSjAxeTNVQzExTWt2aitHWHFmejYvblFCNUZSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJYMDUrejU0YmJUZkM5MXJVMGUyWFVIQ3hram55MXpqSHNTVCtWZlBuaFh3L1A0bzhUV0dqMitRMXpLcXV3R2RpWitadndHVFgyN3A5aEJwbW53V1ZzbXlDQ01Sb3ZvQU1VQVdhS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQXJrL2lMNFZYeGY0THZkT1ZBMTBGODIyYnVKRjVBQjkrbjQxMWxGQUh3TmRXODFuY3kyMDhiUnpSTVVkR0dDcEhVRVZEWHQzeDk4Q213MUtQeFJZUkQ3TmRIWmRxcThKSjJiOFIvS3ZFYUFDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vcnFmQUhoRzQ4WitLYmZUWXZsaEg3eTRsSTRSQi9VOUtBUFl2MmZ2QnoydGxQNG92SVNyemd4V3BZZndkR1lmamtWN3BWYXdzb05OMCszc3JXTVJ3UVJySEdnN0tCZ1Zab0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BejlhMGV6MS9TTG5UTCtQekxhNFRhNC9xUGV2akR4bDRVdlBCM2lLNDBxN1ZpcU1UREtSeEtuWmhYMi9YRGZFL3dKRDQzOE5TeFJxcTZsYmd5V3NoL3ZmM1Q3SHBRQjhjMFZZdkxTZXh1NWJXNmlhS2VKaXJvd3dRUlZlZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQ1dDQ1M1bmpnaFJubGtZSWlLTWxpVGdBVjlkZkNud0JGNEo4TzdwbHpxbDZGZTVZL3c4Y0lQWVpOY0Q4RGZodXlORjR0MWFMMU5qRXc1OVBNUDlLOStvQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnRHlMNHZmQ3FQeE5iTnJlanhpUFZvbFBtUnIwdUYvK0tGZk1EeHRFN1J1cFZsSkRBOVFmU3Z2eXZFZmk1OElYMWlTZnhENGVoQnZTTjF4YXJ4NTMrMHYrMTdkNkFQbTZpcEpZcElKR2lsUmtrVWtNckRCQnFPZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLOVorRUh3dFBpdTVHdGFzanBwRUQ0Uk9odUc5TS8zUlZiNFlmQ2UrOFhYVU9wYWpHMXZvaXR1THR3WjhkbEhwNy96cjZvczdTQ3dzNGJTMmpXT0NGUWlJbzRBRkFFa01VY0VLUlJJcVJvb1ZFVVlDZ2RBQlQ2S0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpb0wyOXR0T3RKTHU4blNDM2pHNTVIYkFVVjgvZVB2ajA5eDUybmVFOThVUnlyWDdEYXplNkRxUHFjR2dEMzMrMUxIKzBocDMydUg3YnNNbmtieHYyK3VLdDE4STJtdWFsWmF5bXJRM2t3dmxmZjV4YzdpZmMxOVcvRFA0bDJYamZURWduZFlkWmlYRTBKNDM0L2lYMStsQUhvTkZGRkFIa254VStFVUhpZUo5WTBWVmcxaEI4OFl3RXVCajlHOTYrWkw2eHVkT3ZKYlM4aGVHNGliYThiakJVMTk3Vnhuam40YmFMNDR0V04xRUlkUVZTSXJ5TmNPUFFOL2VIdFFCOFowVjB2aTd3THJuZ3UrTUdxMnJMRXhJaXVVNWpsK2gvb2VhNXFnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLdWFkcGw3cTk3SFo2ZmF5M056SWNMSEV1NG1nQ21LOWorRnZ3Y244UVBIckhpQ09TRFRGTzZPREcxcC84QUJmNTEyL3c0K0NWcG9mbGFwNGpqanV0Ukh6SmJIRFJ4SDM3TWYwcjJSUUFNRHBRQkhiMjhOcGJ4d1c4YVJ4UnFGUkVHQW9IUUNwYUtLQUNxZXBhcllhUkFzMm9YY1Z0RzdoRmFWZ29MSG9LcWVJdkVXbmVGOUduMVRVNXhGQkVPQi9FNTdLbzdrMThqK1A4QXg3cUhqcldqYzNETkhaeFpXMnQ4OElQWDZtZ0Q3TlIxZEE2RU1wR1FSM3AxZkgzZ2Y0cjY5NE5raWc4NXJ6VEZQeldzckhDci9zSCtHdnBqd2I0KzBQeHRaQ1hUTG5Gd296TGF5Y1NSL2gzSHVLQU9wb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLd3ZGUGl2VFBDR2pTYWxxY29WQnhIR0Q4MHJmM1JUUEYvaTdUZkJ1aVNhbHFNb0hCRVVJUHpTdDZBZjE3VjhnZUxQRitxK01kWGZVTlRuWnVUNVVJUHlSTDZLUDhBT2FBTmp4NThUZFo4YjNyckxJYmJUVk9JclNOanR4NnNmNGpYRDBVVUFGWHRLMVc4MFhVb05Rc0oyaHVZWERvNm51S28wVUFmWGZ3MStLVmg0MnRCYVhCUzIxaU5jeVFrOFNmN1MvNFY2Slh3UGEzZHhZM1VkemF6U1F6eHR1U1NOaXJLZlVFVjlIZkRENDAyK3JSdzZONG1uV0hVT0VpdW00V2IwREhzMzE2MEFlMVVVaWtFWkJCSHRTMEFVdFQwcXgxaXllejFHMWl1YmQrcVNMa1Y0SjQ1K0FNMXY1dW9lRlpqTEZ5eHNaZnZqL2NZZGZvYStpS0tBUGdlNnRMaXh1SHQ3cUY0WmtKVmtkY0VHb0srM1BFdmdidzc0c2haZFcwMkNXVWppNFZkc3EvUnh6K0hTdkMvRi93QTFiVHk5ejRjay90QzNIUGtPUXNvK25ZL3pvQThYb3EzZjZkZTZaT2JlL3M1N1dZZFVtaktIOGpWU2dBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb3A2UnZLNnBHcFoyT0FxakpKb0FaU2dFbkE1TmVpZUUvZzM0cThTdWtzMW0rbTJaNU0xMHV3a2V5bjVqOWNZcjNmd244SGZDM2hoRWxrczAxSzlYbno3cFE0QjlWVThEK2RBSGgzZ2I0TmE3NHNNZDNkNTA3VEdHUk5JdVhjZjdLLzFOZlIvaFB3TG9YZzJ6RU9sV2dFaEh6M0VuelNQOVQvaFhTQUJRQUJnQ2xvQUtLS0tBQ3NieEw0bjB2d3BwTW1vNnJjQ0tKZUZYK0tSdlJSM05ZbmozNGphVDRHMDFubmtXZlVYSDdpelE1Wmo2dC9kSHVmd3I1UjhVK0xkVzhYNnMyb2FyY3ZJM0lqano4a1MraWpvS0FOVHg5OFFOUzhjNnUwOXdmS3NvMkl0N1pUa0l2WW4xTmNkUlJRQVZlMG5Wci9SZFFqdnRPdVpMZTVpT1ZkRC9BSnpWR2lnRDZsK0dIeGl0L0ZDSnBldU5GYmFzUGxXUUhhbHg5UFJ2YXZXcStBa2RvM1YwWXF5bklJT0NEWDBYOElQaTRkUjh2dzk0aXVzM1FHTFc2bGIvQUZuK3l4OWZRbWdEM0tpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLcDZwcU50cEdtWEdvWGtnanQ3ZEM3c2ZRVmNyNW4rT0h4R1hXcndlRzlLbkpzYlo4M01pSGlaeDBIdUIvT2dEaHZpRjQzdS9HL2lTVytrSlN6VDkzYlFaeUVRZC9xZVRYSTBVVUFGRkZGQUJSUlJRQVVvSkJCQndhU2lnRDFyd0I4YmRUOE4rWHArdEsyb2FhQnRWOTJKWWg3SCtJZTNIMXI2UTBIeEZwZmliVFk3L0FFcTdqdUlYSDhKK1pmWWpzYStGYTJQRHZpaldQQzJvTGU2UmZTMjBtZm1Dbkt1UFJsUEIvR2dEN25vcnlMd2I4ZDlEMW9SV211YmRNdkNBUE5ZL3VXUCs5L0QrTmVzUVR3M1VLVFc4eVRST01ySkd3WldIc1Ixb0Fsb29vb0F6dFUwUFM5YnQydDlTc1lMcU5oZ2lWQWYxcnl6eEwrejNvZW9reTZKZXlhWkwxOHRrODJNL3FDUDFyMlNpZ0Q1TzFmNEVlTXRNM3ZiUlcyb1JxTWcyMHVHSStqWXJoTlI4UDZ2cEQ3TlEwNjZ0bS82YVJrRDgrbGZkbFEzRnBiWGtmbDNOdkZQSC9kbFFNUHlOQUh3TlJYMnJmZkRid2JxQkp1UER0aGxzNU1VWGw1Lzc1eFhOM3Z3RjhEM1JKaHRicTBKLzU0M0xISC9mV2FBUGs2aXZwYWY5bS93OHpmNlByR3B4ajBmeTIvOEFaUlZPVDltMnd4KzcxNjRIKzlFcG9BK2RhSytoNC8yYkxVSDk1cjh4SCt6Q0JWcUw5bS9SUVI1MnQzNUhjS3FEK2xBSHpkUlgxUGFmczkrRGJjanpwTlJ1ZmFTY0QvMEVDdWtzZmhMNEYwL0hrK0hyZHlPOHp2TC9BT2hFaWdENDh0ckc2dlpCSGEyOHM3azRDeG9XSi9LdXowYjRQK05kYUFhUFNqYlJrOFNYVGlNZmwxL1N2cld3MFRTdExHTlAwMnp0Qi8wd2dWUDVDcjlBSGdPZ2ZzMzdKRmw4UWF5cnIzZ3MwUFAvQUFOdi9pYTlhMER3SjRiOE14Z2FacGNDU0RuelhYYzVQcmsxMGxGQUJSUlJRQVVVVnhIaTM0cWVHUENDdkhjM2kzVjZvUDhBb2xzd2R3ZXdiSEMvalFCMmM4OFZ2QzgwMGl4eG9NczduQUFyeEx4LzhlWUxDU1hUUEM2SmNUcmxYdlhPVVUvN0kvaSt0ZVcrT2ZpcHIzalNWb0hsYTAwemRsYlNGc0EvN3gvaS9HdUQ2MEFXci9VYnpWYnlTN3ZybVM0dUpXM1BKSWNrbXF0RkZBQlJSUlFBVVVVVUFGUGprZUtSWkkyS3VweUdIVUdtVVVBZlZ2d2IrSWg4VzZLZE4xRjEvdGF5R0NjOHp4OW14NmpvZm9EM3IxS3ZoTFF0YnZmRDJzVytxYWZLWXJtQmd5a2QvWStvUHBYMmI0UDhWMlBqSHcvQnFsaXdHOFlsaUo1amZ1cG9BNkNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpcU9yYXBhYUpwVnpxVjlLc1Z0Ym9YZG1QK2ZwUUJ3dnhmOEFIeStEL0RqV3RwSmpWYjVDc08wNE1TOUMvd0RoWHlVV0xNV1k1SjZrMXZlTlBGRjE0dzhVWGVyM0xIYkkyMkdQdEhHUHVnZnorcE5jL1FBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCWFgrRVBpUjRpOEdTNDA2Njh5MUxibnRaL21SdjZqOEs1Q2lnRDZvOExmSGp3M3JTeHc2b3NtbFhiY0h6RHZpSjltSFA1aXZVTFM4dHIyQlo3V2VPYUp4bFhSc2dpdmdldGpSUEZPdStISnZOMGpWTG0wUGRVZjVUOVZQQi9FVUFmYzlGZk9maHY5b3ErdDFTSHhEcDYzU2pBTTl2aEgrcEhUOHNWNmRvM3hqOEZheWcvNG04ZG5LVGd4M1lNV1ArQkhqOWFBTytvcUMxdTdhOWhFMXJjUlR4TjBlSnd5bjhSVTlBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVTFtQ0tXWWdBREpKN1VBT29ybHRaK0l2aEhRc2krMTZ5V1FkWTRwUE1jZjhCWEpyemZYLzJpOU5oUjQ5QzAyVzVrd2RzdHg4cVovd0IzclFCN2d6QlJsamdlcHJpZkUveFc4SytGakpGYzMzMm02VFArajIySFlIMFBZVjh6K0kvaWQ0czhUN283M1ZwbzdZbmlDM3hFdjQ3Y0Uvam11UUpMSEpQTkFIcVhqVDQ0YS80a1ZyWFRsL3NxeHowaWNtUng2TTNISHNCWGwwa2pTdVhkaXpIcVdPU2FiUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCWG92d2c4Y040UjhWeHczVXBHbVh4RU00SjRSaWZsZjhBQTlmWW12T3FNMEFmZmlPc2lLNk1HVmhrRWRDS2ZYai9BTUN2SFQ2OW9jbWhYODI2K3NBREVXUEx3OXZxVlBINGl2WUtBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BSytlZjJnZkd3bm1nOEtXVWgyeE1KcnRnZUNjWVZmMUpQNFY3TjQwOFN3ZUV2Q3Q5ckVwVXZER2ZKUmo5K1E4S3Y1a1Y4VTZoZjNHcDZoUGUzVWhrbm5jdTdudVRRQldvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0MvcCt0YWxwTTRuMDYrbnRaQi9GRTVCcnRiSDQzZU9MTGFHMUdPNUEvNTd4QnMxNTNSUUI3ZlkvdElhdkh0KzNhRmFUZ0hreFROSC9NTlhTMnY3U09nT3Y4QXBlaWFsRTNwRVk1QitwV3ZtdWlnRDZtaS9hSDhHeTQzVzJyUm4vYmdqL285WFl2anQ0SWx4dXVycUwvZmgvd05mSmxGQUgxdkw4Y3ZBMFF5dC9QSi91UW4rdFVwZjJndkJrZWRzZXB5ZjdrQ2YxZXZsV2lnRDZjbS9hUDhMS0Q1T2xheEkzKzFIR28vOUROYzlxSDdTa3paWFR2RHFLUDc4OXpuOUF2OWE4RW9vQTlTMUg0OStNNzEvd0RSM3RMTk1ZQ3hSWlA1a211TTFyeHI0ajhRRWpVOVh1WjBQOEJmQy9rS3dLS0FGT1NjazVwS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0EyUERIaUc3OEwrSUxUVnJJbnpZSEJLNTRkZTZuMk5mYkdqYXRhNjVvOXBxZGsrKzN1WXhJaDc0UFkrOWZCOWU5L3MrK05IRnhMNFV2SnNvNGFXekRIb1J5eWo4TW44RFFCOUNVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZjNzQyOFN3K0UvQ2w3cTBwRytOZHNLbitPUTlCUUI0QjhldkYvOEFiSGlrYUhieWJyWFRlSEk2TktSay9sbkg0R3ZJYW11N3FhOXU1cnE0Y3ZOTTVrZGozWW5KTlEwQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlVzTnZMY1NyRkRHMGtqSEFWUmttZ0NLaXU4MEw0UWVNZGVDdkhwaHRZV1Arc3VpVUdQWDFOZDVwdjdOdDB6aHRTOFFSUnJqbFlJTngvTWtZL0tnRHdlcitpNnJjYUpyTnBxZHF4V2EybFdSU0RqcDIvSHBYMGxaZnM3K0ZJRkJ1YjNVN2wrK1pFVmZ5Qy8xclpnK0NIZ1dFZ3Rwa2t2OEExMG5iK21LQU92OEFEbXVXL2lUdy9aYXRhc0RIY1JoaVBSdTQvQTVyV3JOMFhRdE44TzZlTERTclZiYTFERmhHcEpBSitwUHBXbFFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVY4MGZ0QmVMQnFXdld2aDYya3pCWUF2UGc4TkszWS83b0gvanhyNkYxN1ZvdEMwQy93QlZueDVkcEE4eEJQM3RveUIrSjRyNGYxYlVwdFkxYTcxRzRPWmJtVnBHUDFvQXBVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVWcitIL0FBenEzaWpVVnNkSnRIbm1QVWdmS285U2UxQUdSWFQrRi9oLzRrOFhUQWFWcDBqUWZ4WEVtRWpVZlU5Zm9NbXZkL0JYd0cwalIwZ3ZOZmtPb1h3dzVoSEVLSDB4MWIrWHRYcmx2Yncyc0t3d1JKRkVvd3FJTUFENlVBZUwrR1AyZWRNc3lrL2lHOGE5a0dDWUlTVmorbWVwcjFqUi9EbWphQkQ1V2s2WmEyYTR3VERFRkorcDZtdFdpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWtQQXpRQjR2KzBMNG0reGVITGJRSVpRSkw1eEpNQTNQbHFjajhDd0g1VjgwMTJYeFI4UlA0aytJR3FYSVltQ0dZMjhJenhzVDVjajY0eitOY2JRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlRsVXN3VlFTVHdBSzk3K0ZQd1lXV09QWGZGRU9WYkRXMWlSMUg5NS82Q2dEa3ZoejhIOVM4V3lRYWpxY2Nsbm94TzdlM0R6ajBRSHNmWDhxK205RDhQYVQ0YnNCWmFSWXcya1BjUnJnc2ZWajFKOXpXakhHa01heHhvRlJSaFZVWUFGUG9BS0tLQ2NkYUFDaXVFOFlmRmp3MTRSV1NHVzVGNWZyL3dBdXR1d0pCOUdQOE5lSytJL2o5NG0xWldoMHlHRFNvVC9GR1RKSi93QjlIajhoUUI5TjNtcFdXblIrWmZYbHZiSUJrdE5LcUQ4eWE0elZQako0RzB0aWo2eUxpVCs3YlJQSitvR1AxcjVMdjlZMUhWSjNudnIyNHVKSCs4MGtoT2FvMEFmVFdvZnRHZUc0T0xIVGRSdVc5V1ZVWC8wTFA2VmtQKzBwR1A4QVYrSG5QKzlPQi9Tdm55aWdEM3dmdEtTNXczaHRBdjhBMThuL0FPSnExRiswbmJFL3ZmRDhvSGZaTURYenpSUUI5UjJQN1EzaEc0VmZ0VUdvMmpkOThJWUQvdmttdXQwajRvZUROYktyYWE5Yks1NDJYR1lUbjArY0N2aStsQklPUlFCOTlRenhYRVlraGxTUkQwWkdCQi9FVkpYdzNvM2kzWDlBbTgzVE5WdVlHNHlBK1ZPUFVIaXZWdkR2N1JlcFcvbHdlSU5NZ3VreUFaN2RqRzRIcVY1Qi9ERkFIMGRSWE8rR3ZISGgvd0FXUTc5SzFDT1J3TXRFM3l1djFGZEZRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJYTytPdGNYdzU0TTFQVWkySGpoSWp4MUxuZ1YwVmVIL3RHNisxdG8rbDZIRTNOMjdUeWdIK0ZjQmZ6SlA1VUFmT1R1MGpGbUpMRTVKUGVtMFVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSWHRmd1grRjQxaVZQRW1zeGY2REUvd0RvMExEL0FGekQrSS83T2VQZm1nRGMrRHZ3bGpoaWc4UytJclhkT3dEMmxyS3ZDZzlIWWV2b0RYdTRBQXdLS1dnQW9vcnluNG1mR0cwOEpCdE0wZ1IzbXFzcDNOdUJTRDYrcDY4VUFkbDRzOGNhRjRNc1duMVc4UlpTcE1Wc3B6SklmUUtPM3VlSytiZkhIeGoxN3hWSTF0Wnl5YWJwdVRpS0Y4TzQvd0JwaHorSFN1RzFqV2RRMTdVcHRRMUs1ZWU1bVlzek1mMEE3Q3MrZ0JTU1NTVGtta29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0NhMnVyaXluV2UxbmtobVE1V1NOaXJENkVWN1I0RStQZDVwNnhXSGloWHU3Y0VLTHhSbVJSNnQvZS9uWGlORkFIM2hwT3M2ZHJ0Z2w5cGw1RGRXejlKSW15UG9mUSt4cS9YeFA0TzhkNno0SjFIN1RwczI2SnVKYmFRNVNRZjBQdlgxVjRGK0lPaytPdE04KzBQazNrWS9mV3J0bGtQdDZqM29BNjZpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBcjVDK05HdW5XL2lSZWhXSmhzbFcyajlPT1QrcE5mV1dxWGk2ZHBONWV2OTIzZ2VZL1JWSi9wWHdycVYzSmY2bGMzY3JGbm1sWnl4NzVOQUZXaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb3FXR0dTNG1TR0ZDOHNqQlZWZXBKN1VBZGg4TlBBMC9qZnhQRmJGR0dud2Z2THVVY0FLRDkwSDFQVDg2K3diR3l0OU9zb2JPMWlXSzNoUUpHaTlBQlhNL0Rqd2NuZ3J3bkJwN0JUZVNmdkxwMTV5NTdmUWRLNitnQW9vcnl2NHY4QXhOWHdqWWYyVHB6QnRYdW96OHdQRUNIamNmZjBvQXlQaTc4WFA3R0UzaC93L2NMOXZPVXVibE1IeWZWVi93QnJ0N2ZXdm0rV1dTZVZwWlhaNUhPV1pqa2swa2tqelNOSkl4WjJPV1luSkpwbEFCUlJSUUFVVVVVQUZGRkZBQlJXbnB2aC9WOVlsRWVuYWJkWExIcDVjUkkvUHBYVzJId1g4ZDMvQUQvWS93Qm5YKzlQTWkvcGtuOUtBUFA2SzlXai9aOThhdjhBZWJURS93QjY0YitpbW9wdmdGNDRpKzdEWXkvN2x6L2lCUUI1ZFJYWTZ4OEx2R1dob1pMelJKakVCa3ZBeXlqL0FNZEpya3BvWmJlUXh6UlBHNDZxNmtIOGpRQkhSUlJRQVVVVVVBRmFPaTYzcVBoL1VvdFEwdTZlMnVZamtPaDYreEhRajJOWjFGQUgyTDhPUGlOWStPOUt5U2tPcVFxUHRGdG4vd0FlWDFYK1ZkMVh3bm9HdTMzaHZXYmZWTk9sTWR4QTJSam93N2creEhGZll2Z2J4bFkrTi9EMGVwV2Z5U0ErWFBBVGt4dmpwOVBTZ0RwNktLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0E0UDR5YW9kTCtGK3JzamJaSjFTQmYrQk9BMy9qdWErUEsra3YyajlUTVhoelM5TlZzR2U1TXJEMUNxZjZrVjgyMEFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJYc253QzhIcHErdlQ2L2R4YjdiVHlGaHowTXA1L1FZUDQxNUJid1BjM0VjRVF6Skk0UlI2a25BcjdVOEErR1kvQ1hnMncwcFFQTlJTOHpEK0tSdVNmNmZoUUIwMUZGRkFITitPUEZkdjROOExYV3JUbFdrUUJJSXlmdnlIZ0QrcDlnYStOZGIxbTk4UWF4YzZwcUV6VFhNNzdtWTl2UUQwQXJ2UGpONDUvNFN2eE8xamF1VHAybk8wY2ZQRWo5Qy8rSHRYbVZBQlJSUlFBVVVVVUFGRkZGQUJYci93RDB2Uk5aOFFhaGE2cHA4RjFOSGIrZEQ1dklVQmdEeDBQM2hYa0ZlaGZCWFZCcG54UTAwTWNSM1N5VzdmaXBJL1VDZ0Q2MnQ3VzJ0SXhIYlc4VUtEb3NhQlIrUXFlaWlnQW9vb29BSzVueFI0QjhPK0xiUm90UzA5RExnN0o0dmtrUSt1UjEvSElycHFLQVBrRDRqL0RDLzhBQWwySm8yZTYwcVU0anVkdktuKzYzb2Y1MTUvWDNscW1tMnVzYVpjYWZleExMYlRvVWRHNkVWOFcrTS9EVTNoTHhYZjZQTWR3aGZNYi93QjlDTXFmeUlvQTUraWlpZ0Fvb29vQUs3UDRjZU9ycndSNGpTNVVsckNZaExxSHN5K285Q0s0eWlnRDc1dGJxQzl0SWJxMmxXV0NaQkpHNm5JWlNNZ2o4S21yd3Y0QmVPdnRWbWZDZDY1TTBBYVMwWW43eWRTbjRjbjZWN3BRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBSHpKKzBWZW1ieGxZMm03SzI5cm5IdXh6WGpkZDc4Wkw4Nmg4VDlXYmRsWW1FSUhwc0czK1lyZ3FBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdEMFg0SytIazEvNGkyclRJV3Q3Qkd1cEI2a1lDai92cGdmd3I2NnJ4bjlualF4WitGYnpWM2p4SmVUYkZZLzNWOVBiSi9TdlpxQUN1SytLZmkzL0FJUkR3VmRYVU1nVzl1QVlMYjFESCtMOE90ZHJYeTcrMEQ0aUdwK000dEloZmREcDBJRGdmODlXeVQvNDdzb0E4akp5Y2s4MGxGRkFCUlJSUUFVVVVVQUZGRkZBQldsNGZ2MjB2eEZwMStqN0d0N21PVGNPMkdGWnRGQUgyZmYvQUJQOEhhWkNqM1d2V2hka0Q3SVg4eGhuMlhPRFhKWFA3UTNoT0xQMmUzdnAvd0R0bnQvblh5N1JRQjlSYWY4QXRDZUY3dTVTSzZ0cnV6VmpneU9Od1gzT0s5UzAvVWJUVmJDRytzYmlPZTJtWGRISkcyUXdyNExyNkQvWncxZWVTUFZ0SWVWbWdpQ3p4b2VRdVRnNG9BOThvb29vQUsrZWYyajlLamp2TkkxWlVDdktyUU9SL0Zqa1Y5RFY0aCswaktvOE82TkZzVXVidG1EZHdBaEdQeHorbEFIemZSUlJRQVVVVVVBRkZGRkFHcjRhMXU0OE9lSXJIVjdWc1NXc29mSHF2UmgrSUpINDE5dWFScVVPc2FSYWFqYnRtRzRpRWluNjE4SFY5T2ZzOStJeHFIaFc3MGFWeVp0UGxESVArbWI5UDFWdnpvQTlqb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLUnZ1bjZVQWZFSGplNCsxK1BQRUV3T1ZiVWJncjlQTWJINlZnVmExTzROMXFsM2NIckxPNy9teE5WYUFDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWl0RFFyTCswZGYwK3l4bjdSY3h4WTlkekFVQWZabmdQUnY3QjhENlJwNSsvSGJLWk9NWllqSi9VMTBkSXFoUUFCZ0RvS1dnQ0M5dVVzN0tlNmtJQ1F4dEl4UFlBWnI0WjE3VXBOWTErLzFHVnk3M0U3eVpQb1R4K2xmVzN4YzFWdEkrR2VyekljU1Nvc0tmOENZQS9wbXZqZWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlyTmxZM1dwWGNkcFpXMHR4Y1NIYWtVU2xtWSt3RkFGYXZwZjluM3d2ZGFib2QzcmQwbXdYK0ZoVWprb0QxL09zejRkL0FnUXRGcW5peEFYVWhrc001SC9BeUQrbGU3eFJ4d3hKRkVpcEdnMnFxakFVZGdCMkZBRWxGRkZBQlh6cCswZnFxU2FycE9sS2N0REcwemowSjRINlY5QjMxN2I2ZFpUWGwzS3NWdkNwZDNZOEtCWHhUNDQ4UlA0cjhZYWpxN0ZqSE5LUkNEMmpYaGYwQW9BNTZpaWlnQW9vb29BS0tLS0FDdlN2Z2RySjByNGoyMERTYllyNk5yZGdlaFBWZjFINjE1clYvUmI2VFROYnNyNkk0a2dtVngrZEFIM2hSVU5wY0pkMmNGekg5eVdOWFg2RVpxYWdBb29vb0FLS0tLQUNpaWlnQXBIKzRmcFMwaEdSUUI4Q3pLVm1rVmhnaGlEVWRhL2lxek9uK0xkWXMyWEJodlpreDlISXJJb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLN1A0VVdvdS9pYm9hbi9sbmNMTC8zenovU3VNcjBUNElSbVQ0cDZhQi9Da3Jma3BvQSt1NktLS0FQSHYyaTc0d2VCckcwVS9OY1h5ay83cW8vOVNLK1lhK2lQMmxaTWFib0VYOTZhVnZ5VmY4QUd2bmVnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBTjN3cjRVMVB4aHE2YWRwa1c1enk3dDkyTmZVMTlZK0IvaDNvL2dpd1NPMWpXZStJL2UzanI4N252ais2UGFzdjROZUU0dkRmZ2UzdUhpVVgyb2Z2NVh4ODIwL2RYUHBnWitwTmVpMEFGRkZGQUJUSkpVaWphU1JnaUtNc3hPQUJXVjRoOFQ2UjRXMDVyN1Y3MkszaUFKVldQek9mUlY2bXZtWDRpZkdEVlBGL20yRmkwbGxwRGNHSld3MHcvd0JzanQ3VUFiWHhpK0t3MTkyOFA2Skovd0FTMk52OUluQi8xN0RzUDlrZnIrRmVNVVVVQUZGRkZBQlJSUlFBVVVVVUFGS0dJSUk0SXBLS0FQdHY0ZjNuMi80ZStIN2pPV05oQ3JIMVpVQ245UWE2U3VIK0Q4bm0vQ3JRbS82Wk92NU93L3BYY1VBRkZGRkFCUlJSUUFVVVVVQUZGRkZBSHlYOGM5Rk9rL0VhNW5VZnVyNUJPdkhmSHpmclhtbGZUbjdRbmh0dFE4S1crdHdSZ3lhZElCS1FPZkxZNC84QVFpSytZNkFDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDdlVQZ0V5TDhUb1EzVnJXVUw5Y2Y0WnJ5K3ZRL2dsTUlmaW5waEorOHNpZm1wRkFIMTVSUlJRQjRGKzBzcE1YaDFzL0tHbkIvRUovaFh6N1gwWiswbkVUb3Voelk0VzRrWFAxWC93Q3RYem5RQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZXdE9oRnhxZHBDd3lza3lJZnhZQ3F0WGRKZnk5WnNYL3UzRVovOGVGQUgzVlp4aUd4dDRsR0ZTTlZBOU1BQ3JGUlc3YnJhSnY3eUEvcFV0QUJYSC9FVHgxYmVCUERyWHpvczEzS2RsdEFXeHZiMVBzQnorbGRoWHl6KzBCcTBsNTQrV3cza3cyVnVvVmM4Qm1HNC8wb0E0RHhMNHAxWHhacTBtbzZyY0dXUmo4cURoVUhvQjZWaTBVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUI5Z2ZCVlN2d2wwUU4xeE1md016NHJ2NjRyNFN4R0g0VzZDcEJHWUMzNXNUL0FGcnRhQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0NscTJtd2F4cEYzcHR5TXdYVVRSUDdBakdhK0ovRmZoMjc4SytKTHZTTHhjUEMzeWtkR1U5Q0srNWE4cytNWHczL3dDRXYweGRVMDZQL2liMmFFQlZIK3ZUcnRQdU8zMU5BSHluUlQzUm8zWkhCVmxKQkI2ZzB5Z0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDdXIrR3Q0TEg0amFES3h3clhzYUUrZ1pnUDYxeWxXTEs2ZXh2N2U3aSsvQklzaS9VSE5BSDN2UlVOdE9semJSVHhuS1NvSFUreEdhbW9BOHAvYUNzZnRYdzRTWURKdGIyT1RQb0NyTC83TUsrVnErMlBpRm8vOXUrQXRZc05tNW5nTHFCL2VRaGgvS3ZpaGxLa2c5UjFGQUNVVVVVQUZGRkZBQlJSUlFBVVVVVUFGU3dTZVZQSEovY1lOK1JxS2lnRDd5MGlaYm5SN0tkRzNKSkFqQWp2bFJWMnZPZkJQeEM4TFJlQzlKanZmRU9uUVhNZHVxU1J5M0NxeWtjY2dtdC8vaFkvZ3Y4QTZHalN2L0FwUDhhQU9ucjVBK05IL0pVOVcvNEIvd0NnaXZwai9oWS9ndjhBNkdqU3YvQXBQOGErWGZpeHFObHF2eEYxSzgwKzZpdWJhVGJ0bGlZTXB3b0hCRkFIRTBVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlRrUXU2cU9ySEZOcmQ4RzZRZGQ4WWFYcG9SbUUxd29ZRCs2T1QrZ29BK3lQQ0ZuOWc4R2FKYUVZTU5oQWgrb1FaL1d0cW1vb1JBcWpDcU1BZWdwMUFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFlVWZFejRPMi9pMTVOVDBZdzJtckVFdUcrVkovcmpvZmV2bXZYZkR1cmVHNzVyUFY3R1cxbUI0M2podmNIb1I5Sys2Nnh2RUhoZlIvRk5nMW5xOW1seEhnN1dQREo3cTNVVUFmRE5GZTBlTWZnQnFlbStiZGVIWmpmMnc1OGg4ZWFCNkRIRGZsWGoxM1ozRmpjdmIzVU1rTXlIREpJdUNLQUlLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdEN0wrRk9zZjIxOE45SW5aZzBrVUl0MytxZkwvQUVydEsrZS8yYy9FWkZ6cVhoeVZ1R1Q3VkRrOUNDRllmK1BBL2hYMEpRQTJSQklqSXd5ckRCcjRsOGQ2SEo0ZThiNnJwc25SSjJkRGpHVmI1bC9RMTl1Vjg5ZnRGK0dtVzcwL3hKQ255dW4yYWZIcUNTcFA1NC9DZ0R3V2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0s5cStIUHdPT3Y2ZEZxL2lLYWEydFpmbWh0b3NCM1gxWW5vSzlldHZoSDRHdFlCRXVnUXVNWUxQSTdFL2ptZ0Q0M29yNnQxLzREZUV0VmhjNmVrK21YR1BsYUY5eVo5MWJQNkVWODQrTFBDV3BlRGRiazB6VWtHNGN4eUw5MlJlekNnREFvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUN2WWYyZTlCYSs4WTNXck1ENU9ud1lCeDFkemdmb0dyeDZ2cm40TGVHditFZThBd1NTcHR1ZFFiN1RKbnFBUUFvL0xuOGFBUFJxS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBREZZWGlQd2hvWGl1MEVHc2FmRGNZKzVJVnc2ZlJoeUszYUtBUG5ueE4renJjb1htOE9haWtxZFZ0cm83VytnYnArZUs4aTF6d2Y0aDhOdVYxZlNibTFIOTlseWgrakRJUDUxOXgxQmMydHZlUXREY3dSelJNTU1raWhnZndOQUh3UFJYMXQ0ZytCL2cvWFpYbWpnbjA2WnVTMW80QUo5MVlFZmxpdk5kZC9aMDFpMVY1ZEcxU0M5VWNpT1pQS2JIMXlRZjBvQThUb3JvZGI4RWVJL0R6c05UMG00aFJmOEFscHR5aCtocm55Q0RnOWFBRW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBT2w4QmE4M2hyeHZwZXA3bVdPT1lMTGc5VWI1U1AxcjdYaWtXV0pKRU9WWUJnZlVHdmdTdnJYNExlTDI4VGVDa3Q3bHcxOXB6Q0NUbmxrL2diOHVQK0EwQWVrMWplS3RCZzhUZUdyN1NMZ0RiY3hGVlkvd0FMZnd0K0J4V3pSUUI4RVgxbGNhYmZ6MlYxR1k3aUNReHlJZXpBNE5WNjk1K1AvZ1ZZSFR4WFlSWVIyRWQ0cWpnTWVqL2owL0t2QnFBQ2lpaWdBb29vb0FLS0tLQUN1djhBaGhvVVhpTDRoNlZZWEVlKzJNaGttWDFWRkxmekFya0s3LzRMNmlOTytLV2xGaUFrL21RSFArMGh4K3VLQVByNUZXTkZSUUFxakFBN0NuVVVVQUZlUy90QTZQRmVlQUJxWGxneldOd2pCL1JXTzBqOHlQeXIxbXZNUGoxcWNkbDhOTGkwWmxEMzA4VVNxZXBDc0hPUCsrUlFCOG9VVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZLQVdJQUdTZTFBSFhmRFR3cy9penh2WVdKVE5yRy9uWEp4d0kxNVA1a0FmalgyYkhHc1VTeG9vVkVBVlFPZ0Fyeno0UGVCMThKZUU0cmk2aUExTytVU3pramxGUFJQdzcrOWVqVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQURXVU1wQkFJUFVHdWIxUDRmK0V0WUxOZWVIOVBaMjVNaVFLam4vQUlFdURYVFVVQWVTYXArejc0VXUxWTJNdDVZdWVSdGZlby9CdjhhNGpWdjJjdFloUXZwZXFXMXlCMGpsQlJqL0FFcjZTb29BK045UStFWGpuVGlmTTBDNGxVZERBeVM1L0JTVFhOM2ZoN1dyRm1GM285L0FWT0Q1dHM2L3pGZmRsTWFOSEdHVlNQY1VBZkFoQlVrRUVFZGpTWnI3cHZQRE9oNmdXTjNwVnBNVzZsb2hrMXpWL3dEQi93QUVhZzdPZEZqZ2R1cGdZcCtuU2dENDhvcjZmdlAyZC9DazdGcmE5MUszSjdiMFlmOEFvUDhBV3NtZjltdXdZbjdQNGt1SS93RHJwYWgvNU1LQVBuYWl2ZEp2MmE3OVA5VDRrdDVQOTYxSy93RHN4ck9uL1p5OFRyL3FOVTB1VDAzTTY1LzhkTkFIamxGZW1UZkFmeHhGMHRyU1Qvcm5jWi9tS292OEdQSGFFNDBZdC91eXIvVTBBY0RSWGN0OEh2SGkvd0RNdnpINlN4Ly9BQlZWSmZoZjQzaFloL0RkOWtmM1ZERDh3YUFPUm9ycHo4Ty9HQ2pKOFBYNC93QzJkUXQ0RThWSjk3UWI0ZjhBYk9nRG5hSzNUNE04U3FjSFJMMEgvcmthVWVDZkV4NmFIZmY5K2pRQmcwVjBROEIrS2owMEcrLzc5R25qNGZlTFQwOFAzMy9mdWdEbXFLNmxQaHQ0emtQeWVITDgvd0RiT3RKUGczNDhmcm9NaS83MHFmNDBBY0pSWG9zZndQOEFIVW5YVFkwLzNwbHExSDhBL0c3OVliRlA5NjQvK3RRQjVoUlhzY0g3T1hpZGdEUHFlbHgrdTFuYi93QmxGYU1QN05WKzJQTzhTVzZldXkxTFkvOEFIaFFCNFhSWDBUQit6VllyL3dBZkhpU2VUL2N0QW4vc3hyWHMvd0JuYndwQ1FibTkxTzRJN2VZcUEvOEFqdjhBV2dENWdydGZoZDR3L3dDRU44WXdYY3JrV00rSWJvRG41Q2Z2WTlSMXI2SXRQZ3Q0R3RHQk9sR2ZIL1BhUW4rV0szN1h3TDRXc3NmWjlCc0V4NlFqK3RBSFFLNGRReWtGVHlDTzlPcHFxRVVLb0FVREFBcDFBRlRVOU90ZFgwMjQwKzlpV1cydUVLU0llNC94cjQ2K0l2Z2k1OEQrSnBMSnd6V2MzN3kxbVBSMDlQcUR3ZjhBNjlmYUZjejQ0OEcySGpidy9KcDE0QXNvK2FDY0RKamYxRkFIeE5SV3Q0ajhPNmg0WDFxNDB2VW9pazBURVo3T096RDJOWk5BQlJSUlFBVVVVVUFGUzI4OGxyY3hYRUxGSlluRG93N0VISXFLaWdENm8rSDN4bjBYWHJDQzAxdTdTdzFWUnNZemNSeTQvaURkQitPSzlRanU3ZVpOMFU4VHFlNnVDSytCNnRKcVY4aTdVdmJoVkhaWldIOWFBUHRiWHZHZmg3dzFhdFBxbXFXOFFBNFJXM3Vmb3E1TmZLbnhJOGUzSGp2WC90V0hpc1lNcmJRc2Z1cjNKOXpnVngwczBzN2JwWlhrYjFkaVQrdFIwQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJYc2Z3UitISDl2YWgvd0FKRHF0dm5UYlY4UUs0NG1rR0QwN2dmenJsdmhyOE83enh6clNoZzBPbHdIZGNUNDZqKzZ2cVRYMXpwbW0ydWthYmIyRmxFSTdlQkFpS1BTZ0M1UlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQWNkNC8rSDJtZU90SWFHZEZpdjR4bTN1Z1BtUStoOVZQcFh5WDRsOEw2cDRUMWVUVGRWdG1pbFhsR0krV1JmVlQzRmZjdFlQaXZ3aHBQakhTallhcEFHQXlZNVFQbmpQcURRQjhQWW94WGUrUGZoWnJYZ3E1ZVVvYnpUQ1Q1ZDNFaEFBOUdIOEpyZ3FBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWluS3JPd1ZWTE1lZ0F5VFFBMnU3K0hmdzAxTHgxZkI5cjIrbHhzQk5kRWNmN3ErcHJxL2gxOEQ3M1dYaTFUeElHdExBZk1sc1IrOG0rdjkwZnJYMGRwMm5XZWsyVWRuWTI4ZHZieGpDUnhyZ0NnQ0RROUMwN3c1cFVPbTZYYkpiMjBRd0ZVY2s5eVQzSjlhMHFLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQUNpaWlnQW9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBSXJpM2h1b0hndUlrbGhrRzE0M1VNckQwSVBXdkcvSFh3RjA3VTkxNzRaSzJOMFNTMXN6SHluK245MC9wWHRORkFIdzE0ZzhKNjU0WHVqYjZ2cHM5c2M0RWpJZGpmN3JkRCtGWXRmZkY1WjIxL2F2YlhjRWM4RGpEUnlLR1ZoN2cxNWI0bCtBbmhyVjkwdWx5U2FWY0grNE44Zi9BSHp4L09nRDVab3IxUFdmZ0o0eDA1bmF6UzExR0ZlVk1FdTF5UDhBZGJIUDRtdUQxSHd4cm1reStYZjZUZHdOL3R4SEg1OUtBTWlpbFpTallaU0Q2RVlwS0FDaWlpZ0FvcVNPR1NWc1Jvem4wVVpyZjBud0g0cDF3cC9aK2lYY2l1Y0IyVFl2NXRnVUFjNVJYc3VoZnM3K0lidVFOckY5YVdFUGRZeVpaUHk0SDYxNno0WStEM2hQdzJ5VGZZL3QxMHZQbTNXR3dmVUwwRkFIem40VCtHWGlieGRJaldkaEpCYUhyZFhDbEk4ZW9KKzkrRmZRL2duNFArSHZDU1JYTThLNmpxZzVOeE9NcWgvMkY2RDY5YTlFUkZqVUtpaFZIUUFZQXAxQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkFvb0ZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVVVVVVBRkZGRkFCUlJSUUFVVVVVQUZGRkZBQlJSUlFBVVVVVUFGRkZGQUJSUlJRQVZITERGTWhXV05IWDBaUVJVbEllaG9BNFB4M29HamYyY1p2N0lzUE4ybjUvc3laL1BGZlArdldOcEdwOHUxZ1gvQUhZd0sra2ZIZjhBeUNEOURYenI0aCs2ZnhvQTRtMmpRM3JBb3BHZW1LOUU4TzZkWXpUUmlXeXQzeXd6dWlVLzByejIxLzQvMit0ZW1lR1A5ZEYvdkNnRDM3UXREMGkyMDJOb05Mc1ltUFVwYm9wL1FWdlJnS2lnQUFBZEJWRFNmK1FYRldnbjNSOUtBRm9vb29BS0tLS0FDaWlpZ0Fvb29vQUtLS0tBQ2lpaWdBb29vb0FLS0tLQVAvL1oiXQ~WyJjUTdHZEw0MjdKUlFKZHZTMjVMeFBnIiwiYmlydGhfZmFtaWx5X25hbWUiLCJOZWFsIl0~WyJhMDlzQ1lQVmswUUhyYzNjajFtaHV3IiwiYmlydGhfZ2l2ZW5fbmFtZSIsIlR5bGVyIl0~WyJxdFBlUkNDSEFVY1d4Um0yVGFTZkFRIiwic2V4IiwxXQ~WyJ5UGh1NUM3dWYxb19HWm42OC1jUFdnIiwiZW1haWwiLCJ0eWxlci5uZWFsQGV4YW1wbGUuY29tIl0~WyJLQmRqUlY5U21HSG54d2M2NF9XNWNBIiwiaXNzdWluZ19hdXRob3JpdHkiLCJHUiBBZG1pbmlzdHJhdGl2ZSBhdXRob3JpdHkiXQ~WyJ4S183N1NLeGR0S3h0elNQQmFaTDR3IiwiaXNzdWluZ19jb3VudHJ5IiwiR1IiXQ~WyI3SjBIeFF4OHp4VTFnMjk4RFBob1R3IiwiZG9jdW1lbnRfbnVtYmVyIiwiZWU1ZWNmOTktNzg5Yi00MDkzLTg0NjctNjZkMjc3MjIzNzkyIl0~WyJDa0FNTzd3S1ZKUzJGY3dTMFVIbEx3IiwiaXNzdWluZ19qdXJpc2RpY3Rpb24iLCJHUi1JIl0~eyJraWQiOiJmN2Q3ZTlkYi1jZWM0LTQyZWYtYTRkNS1mZGNjYzE0OGFkZWMiLCJ0eXAiOiJrYitqd3QiLCJhbGciOiJFUzI1NiJ9.eyJzZF9oYXNoIjoicW05T1FXcnZNQXkxNGU1d1gyekF5ZExPSzYzRXh5ZWw0X19kLUdIYWlzUSIsImF1ZCI6Ing1MDlfaGFzaDo2XzJsX0R5VmRKRFQxYTRPR3F4U3NnVHNTX1VrVy1oWk9aVDVBRGQ1OEo0IiwidHJhbnNhY3Rpb25fZGF0YV9oYXNoZXMiOlsiTVZsM3BOVGZlblQ2X1NVZnJucENlSXNvMWlkcmk4alpkT1VPU01iNmExZyJdLCJ0cmFuc2FjdGlvbl9kYXRhX2hhc2hlc19hbGciOiJzaGEtMjU2Iiwibm9uY2UiOiJIZVp0NFhESlBqWndpN3JhVFV4V1VoaDNOcXBrVC1fd2FVWUxvUXZMRjY0IiwiaWF0IjoxNzk3NTg2NTQ3fQ.pDrTBJNQEVBd066eBpxkJfiZ1uz-9yVYI9JAd59tWo_QSM7MkfUOLcsqKnf7qLRd31yI0h2AYg9pDLVZahhgGw&nonce=HeZt4XDJPjZwi7raTUxWUhh3NqpkT-_waUYLoQvLF64&audience=x509_hash%3A6_2l_DyVdJDT1a4OGqxSsgTsS_UkW-hZOZT5ADd58J4"
```

If validation succeeds, the processed payload of the SD-JWT VC is returned.
```json
{
  "vct": "urn:eudi:pid:1",
  "iss": "https://dev.issuer-backend.eudiw.dev",
  "cnf": {
    "jwk": {
      "kty": "EC",
      "crv": "P-256",
      "kid": "f7d7e9db-cec4-42ef-a4d5-fdccc148adec",
      "x": "U66iAkxK1seOaggwZILQkSYP2ZRxL2ELki__DiDMMjc",
      "y": "CT64SdMATfkWzjbZSY0NcgRGUiMB1FsTwL6ZuIFW2AU"
    }
  },
  "exp": 1799404486,
  "iat": 1796726086,
  "status": {
    "status_list": {
      "idx": 8892,
      "uri": "https://dev.revocation.eudiw.dev/token_status_list/FC/urn:eudi:pid:1/447a10a8-3a88-42bd-bfbe-1a44ada19956"
    }
  },
  "family_name": "Neal",
  "given_name": "Tyler",
  "birthdate": "1955-04-12",
  "place_of_birth": {
    "country": "AT",
    "locality": "101 Trauner"
  },
  "nationalities": [
    "AT"
  ],
  "address": {
    "street_address": "Trauner",
    "locality": "Gemeinde Biberbach",
    "region": "Lower Austria",
    "postal_code": "3331",
    "country": "AT"
  },
  "personal_administrative_number": "AT-00000001",
  "picture": "data:image/jpeg;base64,/9j/4QCMRXhpZgAASUkqAAgAAAAFABoBBQABAAAATAAAABsBBQABAAAAVAAAACgBAwABAAAAAgAAABMCAwABAAAAAQAAAGmHBAABAAAAXAAAAAAAAAAAAGAAAAABAAAAYAAAAAEAAAADAACQBwAEAAAAAAIDAAGRBwAEAAAAAQIDAAGgAwABAAAAAQAAAAAA/+EBPWh0dHA6Ly9ucy5hZG9iZS5jb20veGFwLzEuMC8APD94cGFja2V0IGJlZ2luPSLvu78iIGlkPSIiID8+Cgo8cmRmOlJERiB4bWxuczpyZGY9Imh0dHA6Ly93d3cudzMub3JnLzE5OTkvMDIvMjItcmRmLXN5bnRheC1ucyMiID4KPHJkZjpEZXNjcmlwdGlvbiB4bWxuczpBc3Bvc2VJbWFnaW5nPSJodHRwczovL3Byb2R1Y3RzLmFzcG9zZS5jb20vaW1hZ2luZy8iPgo8QXNwb3NlSW1hZ2luZzpJbWFnZVF1YWxpdHk+NzU8L0FzcG9zZUltYWdpbmc6SW1hZ2VRdWFsaXR5PjwvcmRmOkRlc2NyaXB0aW9uPgoNCjwvcmRmOlJERj4KPD94cGFja2V0IGVuZD0ncic/Pv/bAEMACAYGBwYFCAcHBwkJCAoMFA0MCwsMGRITDxQdGh8eHRocHCAkLicgIiwjHBwoNyksMDE0NDQfJzk9ODI8LjM0Mv/bAEMBCQkJDAsMGA0NGDIhHCEyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMv/AABEIAnICcgMBIgACEQEDEQH/xAAfAAABBQEBAQEBAQAAAAAAAAAAAQIDBAUGBwgJCgv/xAC1EAACAQMDAgQDBQUEBAAAAX0BAgMABBEFEiExQQYTUWEHInEUMoGRoQgjQrHBFVLR8CQzYnKCCQoWFxgZGiUmJygpKjQ1Njc4OTpDREVGR0hJSlNUVVZXWFlaY2RlZmdoaWpzdHV2d3h5eoOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4eLj5OXm5+jp6vHy8/T19vf4+fr/xAAfAQADAQEBAQEBAQEBAAAAAAAAAQIDBAUGBwgJCgv/xAC1EQACAQIEBAMEBwUEBAABAncAAQIDEQQFITEGEkFRB2FxEyIygQgUQpGhscEJIzNS8BVictEKFiQ04SXxFxgZGiYnKCkqNTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqCg4SFhoeIiYqSk5SVlpeYmZqio6Slpqeoqaqys7S1tre4ubrCw8TFxsfIycrS09TV1tfY2dri4+Tl5ufo6ery8/T19vf4+fr/2gAMAwEAAhEDEQA/APf6KKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKw/EPjDQvC0Al1jUIrbIyqE5dvovU0AblMlmjgjLyyLGg6sxwBXz74j/aLuGZ4fDemRovQT3YLEj1CgjH45ryjX/HXiXxPKX1TVriVe0SHYg/4CuBQB9Vaz8VPBuhBhc61DLIOkduDKT+KjH6159rH7R+mxh10fRrmduivcusY+uBk1850UAetX/wC0H4tuVZbWGxtQe6xliPzNcvqHxU8aaipWXXruND1WF9gP5dq42igDWl8S63PnzdWvHz/emJqjLfXU2fMuJH/3mzVeigCWO4mh/wBVI6f7pxVyPX9WhIMWpXSY/uykVnUUAdNYfEHxbpr5ttfv1H90zEr+VdRp3x38aWTASz212npNFz+YNeY0UAe9aT+0jMpK6voSuv8AftZcH/vlv8a77R/jf4K1bYr3s1jK38F1ERz9VyP1r5HooA+8rDVtP1SETWF5BdR+sMgb+VXa+D9M1rU9GnWfTb64tZAcgxORXqHh39oLxJp2yLV4LbUoFxufb5cpH+8Pl/8AHaAPqCiuH8I/FXwx4tKw292La9I/49rghWJ/2T0au4HIoAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiimsQqlmIAHUmgB1YviHxRo3haxN3rF/HbR44U/M7/7qjk15p8QvjlaaE8mmeHFivb4cPcMcxR/TH3jXzxrev6n4i1CS+1S8kuZ3OSWPA9gOgFAHqfjH4+6rqhktfD0R0+2PHnk5lYf+y/hXkF3eXN/cvc3c8k87nLSSMWY/iagooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigBQSDkV3/AIR+L3ibwrsh+0m+sl4+z3LFsD0B6ivP6KAPsbwX8VPDvjNVggnNrqGPmtJ+GP8Auno34c13NfAtvPNbTJNBI8UqHKuhwQfrXsfgX48ajpXlWHiVTfWY+UXI/wBcg9/738/egD6XoqnpmpWer6fDfWFzHcW0qhkkQ5BFXKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAoorJ8Q+ItO8MaPPqeqTCKCIZx/E57Ko7k0AWNV1ax0TTpb/AFG5S3tYhlpHOB9B6n2r5m+I/wAZr/xO82m6K8lnpB+UspKyTj/a9AfT86574g/EjU/HV8fMzb6dG2YbVWyB7t6muIoAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooA6vwT491jwRqa3NjMz2rH99aOx8uQfTsfevqjwP8AEDR/HWnGewk8u6j4ntZD88Z9fce4r4srT0LXtS8N6pFqOl3LQXMZ4I6EehHcUAfdlFef/Dj4nWHjmyEUgW21aNR5tvu4f1Zfb27V6BQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRmjNABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFVr29t9Osp7y7lWK3gQySO3RVAyTQBV17XdP8ADekTanqdwsNvEOpPLHsoHcn0r5B8feO7/wAca7JdTuyWUbYtbbPyxr6+5PUmtH4n/Ea58c6wFiBh0u2JW3i3ct6u3ua4CgAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKALemald6RqMF/YTvBdQNvjkQ4IP+HtX1t8M/iNaeOdJ2SukWrW4AngzgsP76juDXx9WnoGu3/hvWINU02Yx3ELZHow7g+1AH3ZRXK+A/Gtn438OxahBiO5UBbmDOfLfv+HpXVUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABXzj8cfiQ1/cy+FdJuR9khbF48Z/1jg/cz6A9fcV6X8XPHKeDvC7RQP/AMTO+Vo7cD+EfxMfpmvkV2Z3Z2JLMcknuaAG0UUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAdd8PfG954H8Rw3kcjNZSEJdQdnT/EdR9K+xtO1G11bToL+xmWa2nUPG6nIIr4Lr3H4B+Olsr+XwxqEp8i5Ie0ZjwsndfxGPyoA+jqKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKgu7uGxs57u5cRwQI0kjHoFAyTU9eOfH/xaNM8Mx+H7eTFzqBDS4PKxKc/qQB+dAHh/xD8XzeNPFlxqTsRbr+6t485CIP6nk1ydFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAVLbXMtncx3EDsk0TB0dTggioqKAPs/4beMo/GfhC2vmdftkQEV0o7SDqce/X8a7Cvk34J+Lx4b8ZR2NxIVstSYQNzwrnhT+eB+NfWVABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRijFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAyWRIY2kdgqKMlj0Ar4o8eeJ5fF3i+/1R3JhaQrAv92MHC/pivpj4y+Ix4f+H92sblbm+/0aLaeefvH8v518hUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAPjkaKRZEYq6kFSOoI719nfDbxT/wlngqy1B2U3Kjyp9v99Rz/AEr4ur279nTxH9m1zUNAmb5LuITQ57OnUfiG/SgD6RooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKa7rGjOxwqjJPoKAPmX9obXnvfF9royN+4sLcMRn/lo5yf/AB0JXjlb/jXVf7c8aavqPOJrltuf7o+UfoBWBQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAVteEtZl8P+K9O1SL70EykjOMqeCPyJrFooA++7edLm2inj5SVA6/QjIqSuM+FOsnXPhto9y7bpY4jA+Tk5Rioz+AFdnQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAVzXxB1VtF8B6xfocOluVU56FiFH6mulrzH493ptfhfcwg4+1XMUP1w2//wBkoA+T2YuSWOSTkmkoooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKAPpD9nHU2m0HVtMYkrbzrKmewYY/mpr2+vmT9nW+MPjG/s9x23Frnb2JU5/qa+m6ACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACvDf2krpl0PRbP8Ahe5aU/8AAVx/7NXuVfPv7SswEvh6EMCds7ken3Bn/PpQB4FRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAd78HLxrP4oaQyn/AFjNEfowxX2FXxX8NZTF8SfD3+1fRL+bAV9qUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFfNv7SLk+JNHXsLV//AEIV9JV85/tKQMusaDPj5XglTPuGX/GgDwyiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooA3/BLmPx54fkXquo25/8iLX3BXxJ8P4hN8Q/DqHp/aMBP0Egr7boAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAK8D/aVjzb+H5P7rTL+e3/CvfK8d/aLsPP8ABNheqObe+UH/AHWVh/PFAHzFRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAdj8LIfO+JehDGdt0jfkc19nV8n/AfTxe/EiGZh8trA8n/AsYFfWFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABXB/GWx+3/CzWEC5eIRyr7YkXP6ZrvKoa1p6arol9YSDK3EDxH2yMZoA+D6KtahaPYajdWcqlXglaJgeoIOKq0AFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFAHu/7N2n7tQ1vUT/BHHEv1JJP9K+iK8s+AWkLp/wAOUvSmJNQuJJST12qdg/8AQT+dep0AFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFAHx98ZNH/sf4makqriK623Mf0Yc/+PBq4Gvoz9orw6bjTdO8QRr89sTbzEDqpOV/I7vzr5zoAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKkt4muLiOFPvSMFH1JxUdegfBvw4fEPxCtA65t7IG6lyOCFIAH5kUAfVHhfS10XwtpemquPs9siMP8Aax8365rXoooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKAMbxTokXiPwzqGkzKCLiFkUns2PlP518P3NvLaXMtvOhSaJyjoeqsDgj86++a+Xfj14PGjeJ01y3UC11Mkvj+GXqfz6/nQB5FRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABX05+z54bbTfC91rU0e2XUHCxkjny1zjHsST+VfPnhXw/P4o8TWGj2+Q1zKquwGdiZ+ZvwGTX27p9hBpmnwWVsmyCCMRovoAMUAWaKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigArk/iL4VXxf4LvdOVA10F822buJF5AB9+n411lFAHwNdW81ncy208bRzRMUdGGCpHUEVDXt3x98Cmw1KPxRYRD7NdHZdqq8JJ2b8R/KvEaACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAoorqfAHhG48Z+KbfTYvlhH7y4lI4RB/U9KAPYv2fvBz2tlP4ovISrzgxWpYfwdGYfjkV7pVawsoNN0+3srWMRwQRrHGg7KBgVZoAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAz9a0ez1/SLnTL+PzLa4Ta4/qPevjDxl4UvPB3iK40q7ViqMTDKRxKnZhX2/XDfE/wJD438NSxRqq6lbgyWsh/vf3T7HpQB8c0VYvLSexu5bW6iaKeJirowwQRVegAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigCWCCS5njghRnlkYIiKMliTgAV9dfCnwBF4J8O7plzql6Fe5Y/w8cIPYZNcD8DfhuyNF4t1aL1NjEw59PMP9K9+oAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigDyL4vfCqPxNbNrejxiPVolPmRr0uF/+KFfMDxtE7RupVlJDA9QfSvvyvEfi58IX1iSfxD4ehBvSN1xarx53+0v+17d6APm6ipJYpIJGilRkkUkMrDBBqOgAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAK9Z+EHwtPiu5GtasjppED4ROhuG9M/3RVb4YfCe+8XXUOpajG1voituLtwZ8dlHp7/zr6os7SCws4bS2jWOCFQiIo4AFAEkMUcEKRRIqRooVEUYCgdABT6KKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACioL29ttOtJLu8nSC3jG55HbAUV8/ePvj09x52neE98URyrX7Daze6DqPqcGgD33+1LH+0hp32uH7bsMnkbxv2+uKt18I2mualZaymrQ3kwvlff5xc7ifc19W/DP4l2XjfTEgndYdZiXE0J434/iX1+lAHoNFFFAHknxU+EUHieJ9Y0VVg1hB88YwEuBj9G96+ZL6xudOvJbS8heG4iba8bjBU197Vxnjn4baL44tWN1EIdQVSIryNcOPQN/eHtQB8Z0V0vi7wLrngu+MGq2rLExIiuU5jl+h/oea5qgAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKuadpl7q97HZ6fay3NzIcLHEu4mgCmK9j+Fvwcn8QPHrHiCOSDTFO6ODG1p/8ABf512/w4+CVpoflap4jjjutRHzJbHDRxH37Mf0r2RQAMDpQBHb28NpbxwW8aRxRqFREGAoHQCpaKKACqeparYaRAs2oXcVtG7hFaVgoLHoKqeIvEWneF9Gn1TU5xFBEOB/E57Ko7k18j+P8Ax7qHjrWjc3DNHZxZW2t88IPX6mgD7NR1dA6EMpGQR3p1fH3gf4r694Nkig85rzTFPzWsrHCr/sH+Gvpjwb4+0PxtZCXTLnFwozLaycSR/h3HuKAOpooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooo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1u48OeIrHV7VsSWsofHqvRh+IJH419uaRqUOsaRaajbtmG4iEin618HV9Ofs9+IxqHhW70aVyZtPlDIP+mb9P1VvzoA9jooooAKKKKACiiigAooooAKKKRvun6UAfEHje4+1+PPEEwOVbUbgr9PMbH6VgVa1O4N1ql3cHrLO7/mxNVaACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiitDQrL+0df0+yxn7RcxxY9dzAUAfZngPRv7B8D6Rp5+/HbKZOMZYjJ/U10dIqhQABgDoKWgCC9uUs7Ke6kICQxtIxPYAZr4Z17UpNY1+/1GVy73E7yZPoTx+lfW3xc1VtI+GerzIcSSosKf8CYA/pmvjegAooooAKKKKACiiigAooooAKKKKACiirNlY3WpXcdpZW0txcSHakUSlmY+wFAFavpf9n3wvdabod3rd0mwX+FhUjkoD1/Osz4d/AgQtFqnixAXUhksM5H/AyD+le7xRxwxJFEipGg2qqjAUdgB2FAElFFFABXzp+0fqqSarpOlKctDG0zj0J4H6V9B317b6dZTXl3KsVvCpd3Y8KBXxT448RP4r8Yajq7FjHNKRCD2jXhf0AoA56iiigAooooAKKKKACvSvgdrJ0r4j20DSbYr6NrdgehPVf1H615rV/Rb6TTNbsr6I4kgmVx+dAH3hRUNpcJd2cFzH9yWNXX6EZqagAooooAKKKKACiiigApH+4fpS0hGRQB8CzKVmkVhghiDUda/iqzOn+LdYs2XBhvZkx9HIrIoAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAK7P4UWou/iboan/lncLL/3zz/SuMr0T4IRmT4p6aB/CkrfkpoA+u6KKKAPHv2i74weBrG0U/NcXyk/7qo/9SK+Ya+iP2lZMaboEX96aVvyVf8AGvnegAooooAKKKKACiiigAooooAKKKKAN3wr4U1Pxhq6adpkW5zy7t92NfU19Y+B/h3o/giwSO1jWe+I/e3jr87nvj+6Pasv4NeE4vDfge3uHiUX2ofv5Xx820/dXPpgZ+pNei0AFFFFABTJJUijaSRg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prq/h18D73WXi1TxIGtLAfMlsR+8m+v90frX0dp2nWek2UdnY28dvbxjCRxrgCgCDQ9C07w5pUOm6XbJb20QwFUck9yT3J9a0qKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKAIri3huoHguIklhkG143UMrD0IPWvG/HXwF07U9174ZK2N0SS1szHyn+n90/pXtNFAHw14g8J654Xujb6vps9sc4EjIdjf7rdD+FYtffF5Z21/avbXcEc8DjDRyKGVh7g15b4l+AnhrV90ulySaVcH+4N8f/AHzx/OgD5Zor1PWfgJ4x05nazS11GFeVMEu1yP8AdbHP4muD1Hwxrmky+Xf6TdwN/txHH59KAMiilZSjYZSD6EYpKACiiigAoqSOGSVsRozn0UZrf0nwH4p1wp/Z+iXciucB2TYv5tgUAc5RXsuhfs7+IbuQNrF9aWEPdYyZZPy4H616z4Y+D3hPw2yTfY/t10vPm3WGwfUL0FAHzn4T+GXibxdIjWdhJBaHrdXClI8eoJ+9+FfQ/gn4P+HvCSRXM8K6jqg5NxOMqh/2F6D69a9ERFjUKihVHQAYAp1ABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFAooFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAUUUUAFFFFABRRRQAVHLDFMhWWNHX0ZQRUlIehoA4Px3oGjf2cZv7IsPN2n5/syZ/PFfP+vWNpGp8u1gX/AHYwK+kfHf8AyCD9DXzr4h+6fxoA4m2jQ3rAopGemK9E8O6dYzTRiWyt3ywzuiU/0rz21/4/2+temeGP9dF/vCgD37QtD0i202NoNLsYmPUpbop/QVvRgKigAAAdBVDSf+QXFWgn3R9KAFooooAKKKKACiiigAooooAKKKKACiiigAooooAKKKKAP//Z",
  "birth_family_name": "Neal",
  "birth_given_name": "Tyler",
  "sex": 1,
  "email": "tyler.neal@example.com",
  "issuing_authority": "GR Administrative authority",
  "issuing_country": "GR",
  "document_number": "ee5ecf99-789b-4093-8467-66d277223792",
  "issuing_jurisdiction": "GR-I"
}
```

If validation fails a detailed error response is returned, informing the user of any violations.
```json
[
  {
    "error": "ContainsInvalidKeyBindingJwt",
    "description": "keybinding jwt is not valid, 'iat' is not withing the acceptable time window"
  }
]
```

## Configuration

The Verifier Endpoint application can be configured using the following *environment* variables:

Variable: `SPRING_PROFILES_ACTIVE`  
Description: Comma separated list of Spring Profiles to activate  
Available profiles:
* `self-signed`: Configures a Ktor HttpClient that trusts self-signed certificates and performs no hostname verification

Variable: `SPRING_WEBFLUX_BASEPATH`  
Description: Context path for the Verifier Endpoint application.  
Default value: `/`

Variable: `SERVER_PORT`  
Description: Port for the HTTP listener of the Verifier Endpoint application  
Default value: `8080`

Variable: `VERIFIER_ORIGINALCLIENTID`  
Description: Client Id of the Verifier Endpoint application **without** the Client Id prefix   
Default value: `Verifier`

Variable: `VERIFIER_CLIENTIDPREFIX`  
Description: Client Id Prefix used by the Verifier Endpoint application  
Possible values: `pre-registered`, `x509_san_dns`, `x509_hash`  
Default value: `pre-registered`

Variable: `VERIFIER_ACCESS_CERTIFICATE_SIGNING_ALGORITHM`  
Description: Algorithm used to sign Authorization Request   
Possible values: Any `Algorithm Name` of an IANA registered asymmetric signature algorithm (i.e. Usage is `alg`):
https://www.iana.org/assignments/jose/jose.xhtml#web-signature-encryption-algorithms   
Note: The configured signing algorithm must be compatible with the configured signing key  

Variable: `VERIFIER_ACCESS_CERTIFICATE_KEYSTORE`  
Description: URL of the Keystore from which to load the Access Certificate to use for JAR signing  
Examples: `classpath:keystore.jks`, `file:///keystore.jks`

Variable: `VERIFIER_ACCESS_CERTIFICATE_KEYSTORE_TYPE`  
Description: Type of the Keystore from which to load the Access Certificate to use for JAR signing  
Examples: `jks`, `pkcs12`

Variable: `VERIFIER_ACCESS_CERTIFICATE_KEYSTORE_PASSWORD`  
Description: Password of the Keystore from which to load the Access Certificate to use for JAR signing  

Variable: `VERIFIER_ACCESS_CERTIFICATE_ALIAS`  
Description: Alias of the Access Certificate to use for JAR signing, in the configured Keystore  

> [!CAUTION]  
> **The Access Certificate must be associated with a Certificate chain. The Access Certificate cannot be self-signed.**

Variable: `VERIFIER_ACCESS_CERTIFICATE_PASSWORD`  
Description: Password of the Access Certificate to use for JAR signing, in the configured Keystore  

Variable: `VERIFIER_PUBLICURL`  
Description: Public URL of the Verifier Endpoint application  
Default value: `http://localhost:${SERVER_PORT}`

Variable: `VERIFIER_REQUESTJWT_EMBED`  
Description: How Authorization Requests will be provided    
Possible values: `ByValue`, `ByReference`  
Default value: `ByReference`

Variable: `VERIFIER_REQUESTJWT_REQUESTURIMETHOD`  
Description: Default `request_uri_method` to use for a Presentation when one is not provided during its initialization. Applicable when `VERIFIER_REQUESTJWT_EMBED` is `ByReference`          
Possible values: `Get`, `Post`  
Default value: `Get`  

Variable: `VERIFIER_DEFAULTHTTPRESPONSEMODE`  
Description: How Authorization Responses are expected for HTTP Presentation   
Possible values: `DirectPost`, `DirectPostJwt`  
Default value: `DirectPostJwt`

Variable: `VERIFIER_MAXAGE`  
Description: TTL of an Authorization Request  
Notes: Provide a value using Java Duration syntax  
Example: `PT6400M`  
Default value: `PT6400M`

Variable: `VERIFIER_PRESENTATIONS_CLEANUP_MAXAGE`  
Description: Age of Authorization Requests. Authorization Requests older than this, are deleted.     
Notes: Provide a value using Java Duration syntax  
Example: `P10D`  
Default value: `P10D`

Variable: `VERIFIER_AUTHORIZATIONREQUESTURI`  
Description: The Authorization Request Uri to be used when generating an Authorization Request.      
Example: `haip-vp://`  
Default value: `haip-vp://`

Variable: `VERIFIER_ALLOWEDREDIRECTURISCHEMES`  
Description: Comma-separated list of schemes allowed to be used in the `wallet_response_redirect_uri_template`. 
When Verifier Endpoint is used by a native mobile application, `wallet_response_redirect_uri_template` might contain a URI with a custom scheme (i.e., a deep-link). 
In such cases the custom scheme must be added to `VERIFIER_ALLOWEDREDIRECTURISCHEMES`.  
Default value: `https`

Variable: `VERIFIER_CLIENTMETADATA_RESPONSEENCRYPTION_ALGORITHM`  
Description: Algorithm that verifier is advertising and supports for authorization response encryption    
Possible values: `ECDH-ES`, `ECDH-ES+A128KW`, `ECDH-ES+A192KW`, `ECDH-ES+A256KW`  
Default value: `ECDH-ES`

Variable: `VERIFIER_CLIENTMETADATA_RESPONSEENCRYPTION_METHODS`  
Description: Comma-separated list of methods that verifier is advertising and supports for authorization response encryption   
Possible values: `A128CBC-HS256`, `A192CBC-HS384`, `A256CBC-HS512`, `A128GCM`, `A192GCM`, `A256GCM`, `XC20P`  
Default value: `A128GCM,A256GCM`  

Variable: `VERIFIER_CLIENTMETADATA_VPFORMATS_SDJWTVC_ENABLED`  
Description: Enables support for SD-JWT VC   
Default value: `true`  

Variable: `VERIFIER_CLIENTMETADATA_VPFORMATS_SDJWTVC_SDJWTALGORITHMS`  
Description: Comma separated list of signature algorithms the Issuer Signed JWT of an SD-JWT VC can be signed with     
Possible values: Any `Algorithm Name` of an IANA registered asymmetric signature algorithm (i.e. Usage is `alg`):
https://www.iana.org/assignments/jose/jose.xhtml#web-signature-encryption-algorithms
Default value: `ES256`

Variable: `VERIFIER_CLIENTMETADATA_VPFORMATS_SDJWTVC_KBJWTALGORITHMS`  
Description: Comma separated list of signature algorithms the Key Binding JWT of an SD-JWT VC can be signed with     
Possible values: Any `Algorithm Name` of an IANA registered asymmetric signature algorithm (i.e. Usage is `alg`):
https://www.iana.org/assignments/jose/jose.xhtml#web-signature-encryption-algorithms
Default value: `ES256`

Variable: `VERIFIER_CLIENTMETADATA_VPFORMATS_MSOMDOC_ENABLED`  
Description: Enable support for MSO MDoc.   
The supported algorithms are for Issuer data, and MDoc authentication are:
* -7 (ES256)
* -35 (ES384)
* -36 (ES512)

Default value: `true`  

Variable: `VERIFIER_VALIDATION_STATUSCHECK_ENABLED`  
Description: Enables status check validation for attestations shared.  
Default value: `true`  

Variable: `VERIFIER_TRANSACTIONDATA_HASHALGORITHM`  
Description: Hash algorithm to communicate in the `transaction_data_hashes_alg` claim of transaction data  
Default value: `sha-256`  
Supported values: `sha-256`, `sha-384`, `sha-512`, `sha3-224`, `sha3-256`, `sha3-384`, `sha3-512`  

### Configuring trust

Verifier Endpoint verifies whether the Issuer of a Verifiable Credential is trusted or not using an external service. 
Currently, only [eudi-srv-trust-validator](https://github.com/eu-digital-identity-wallet/eudi-srv-trust-validator) is supported.

> [!CAUTION]
> 
> By default, Verifier Endpoint considers all Verifiable Credential Issuers trusted.  
> To enable Issuer Verifiable Credential Issuers verification, configure the following environment variables.

Variable: `VERIFIER_TRUSTVALIDATOR_SERVICEURL`  
Description: The URL of the `/trust` endpoint of the service to use for trust verification.          
Default value: none

### Attestation Classifications

> [!IMPORTANT]
>
> Verifier Endpoint requires each Verifiable Credential be classified as:
> * PID
> * QEAA
> * PubEAA
> * EAA
> 
> Use the following configuration properties to configuration the classifications.
> 
> This information is used when checking whether the issuer of the Verifiable Credential is trusted or not.

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS`  
Description: JSON object that contains the identifiers (either vcts, or docTypes) per attestation class  
Notes:
* Each class (`pid`, `qeaa`, `pubeaa`) contains `vcts` and/or `docTypes`  
* Each `eaa` class, corresponds to a specific `useCase` and contains `vcts` and/or `docTypes`  
* Please ensure double quotes `"` are properly escaped in the environment variable value.  
* More information about the JSON structure can be found in [AttestationClassifications](src/main/resources/public/openapi.json).  

Example: `{"pid":{"vcts":["urn:eudi:pid:1"],"docTypes":["eu.europa.ec.eudi.pid.1"]},"qeaa":{"vcts":[],"docTypes":[]},"pubeaa":{"vcts":[],"docTypes":[]},"eaa":[{"useCase":"mDL","vcts":[],"docTypes":["org.iso.18013.5.1.mDL"]},{"useCase":"learningCredential","vcts":["urn:eu.europa.ec.eudi:learning:credential:1"],"docTypes":[]}]}`  

Alternatively, you can use the following environment variables for more fine-grained control:

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_PID_VCTS`  
Description: Comma separated list of SD-JWT VC VCTs that corresponds to PIDs.  
Default value: none

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_PID_DOCTYPES`  
Description: Comma separated list of MSO MDoc docTypes that corresponds to PIDs.  
Default value: none

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_QEAA_VCTS`  
Description: Comma separated list of SD-JWT VC VCTs that corresponds to QEAAs.  
Default value: none

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_QEAA_DOCTYPES`  
Description: Comma separated list of MSO MDoc docTypes that corresponds to QEAAs.  
Default value: none

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_PUBEAA_VCTS`  
Description: Comma separated list of SD-JWT VC VCTs that corresponds to PubEAAs.  
Default value: none

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_PUBEAA_DOCTYPES`  
Description: Comma separated list of MSO MDoc docTypes that corresponds to PubEAAs.  
Default value: none

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_EAA_XXX_USECASE`  
Description: EAA use-case.  
Examples: `mDL`, `learningCredential`, etc...

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_EAA_XXX_VCTS`  
Description: Comma separated list of SD-JWT VC VCTs that corresponds to EAAs.  
Default value: none

Variable: `VERIFIER_ATTESTATIONCLASSIFICATIONS_EAA_XXX_DOCTYPES`  
Description: Comma separated list of MSO MDoc docTypes that corresponds to EAAs.  
Default value: none

> [!CAUTION]
> 
> The environment variable `VERIFIER_ATTESTATIONCLASSIFICATIONS` takes precedence over the fine-grained counterparts. 

### Proxy configuration  

Variable: `VERIFIER_HTTP_PROXY_URL`  
Description: Optional HTTP proxy server to use  
Example: `http://exmaple.com`

Variable: `VERIFIER_HTTP_PROXY_USERNAME`  
Description: Username to authenticate against the proxy  
Example: `username`

Variable: `VERIFIER_HTTP_PROXY_PASSWORD`  
Description: Password to authenticate against the proxy  
Example: `passwd`

### SD-JWT-VC Validation configuration

#### SD-JWT-VC Type Metadata policy

Variable: `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_POLICY`  
Description: Choose SD-JWT VC Type Metadata policy. Information about the available policies can be found [here](https://github.com/eu-digital-identity-wallet/eudi-lib-jvm-sdjwt-kt?tab=readme-ov-file#type-metadata-resolution)  
Accepted values: `not_used`,`optional`,`always_required`,`required_for`  
Default value: `not_used`  

Variable: `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_POLICY_REQUIREDFOR`  
Description: Comma separated list of VCTs for which Type Metadata are required for. Required when `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_POLICY` is set to `required_for`  
Example: `urn:eudi:pid:1`  

#### SD-JWT-VC Key Binding JWT configuration  

Variable: `VERIFIER_VALIDATION_SDJWTVC_KBJWT_CLOCK_SKEW`  
Description: Clock skew duration to be used when validating claim `iat` in Key Binding JWT of an SD-JWT VC, using duration notation    
Default value: `PT5S`  

#### SD-JWT-VC Type Metadata resolution

Required when `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_POLICY` is not set to `not_used`  

Variable: `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_VCTS_XX_VCT` (e.g. `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_VCTS_0_VCT`)   
Description: VCT for which Type Metadata resolution is enabled  
Example: `urn:eudi:pid:1`  

Variable: `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_VCTS_XX_URL` (e.g. `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_VCTS_0_URL`)  
Description: Url from which Type Metadata can be fetched from for `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_VCTS_XX_VCT`  
Example: `http://localhost:8080/type-metadata/urn:eudi:pid:1`  

Variable: `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_CACHE_TTL`  
Description: Cache TTL for resolved Type Metadata  
Notes: Provide a value using Java Duration syntax
Default value: `PT1H`  

Variable: `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_CACHE_MAXENTRIES`  
Description: Cache maximum entries for resolved Type Metadata  
Default value: `10`  

Variable: `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_INTEGRITY_ENABLED`  
Description: Enables sub-resource integrity validation for SD-JWT VC Type Metadata and JSON schemas  
Default value: `false`

Variable: `VERIFIER_VALIDATION_SDJWTVC_TYPEMETADATA_RESOLUTION_INTEGRITY_ALLOWEDALGORITHMS`    
Description: Comma-separated list of allowed sub-resource integrity hash algorithms  
Allowed values: `sha256`, `sha384`, `sha512`  
Default value: `sha256,sha384,sha512`  

### Wallet Relying Party Intended Uses and Registration Certificates (WRPRC) Configuration

Variable: `VERIFIER_INTENDEDUSES_XX_ID` (e.g. `VERIFIER_INTENDEDUSES_0_ID`)    
Description: Identifier of a configured Wallet Relying Party intended use.  

Variable: `VERIFIER_INTENDEDUSES_XX_DESCRIPTION` (e.g. `VERIFIER_INTENDEDUSES_0_DESCRIPTION`)    
Description: Human-readable description of the configured Wallet Relying Party intended use.   

Variable: `VERIFIER_INTENDEDUSES_XX_REGISTRATIONCERTIFICATE` (e.g. `VERIFIER_INTENDEDUSES_0_REGISTRATIONCERTIFICATE`)   
Description: Wallet Relying Party Registration Certificate of the configured Wallet Relying Party intended use, serialized using JWS Compact Serialization.     

## How to contribute

We welcome contributions to this project. To ensure that the process is smooth for everyone
involved, follow the guidelines found in [CONTRIBUTING.md](CONTRIBUTING.md).

## License

### License details

Copyright (c) 2023-2026 European Commission

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
