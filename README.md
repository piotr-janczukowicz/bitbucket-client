# bitbucket-client

Java 21 transport for the Bitbucket REST APIs: an authenticated, retrying, rate-limit aware HTTP client for Bitbucket
Cloud and Bitbucket Data Center, with Bitbucket's error mapping and pagination built in.

[![Maven Central](https://img.shields.io/maven-central/v/io.github.piotr-janczukowicz/bitbucket-client)](https://central.sonatype.com/artifact/io.github.piotr-janczukowicz/bitbucket-client)
![Java 21](https://img.shields.io/badge/Java-21-orange.svg)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Build](https://github.com/piotr-janczukowicz/bitbucket-client/actions/workflows/main.yml/badge.svg)](https://github.com/piotr-janczukowicz/bitbucket-client/actions/workflows/main.yml)
[![Codacy Coverage](https://app.codacy.com/project/badge/Coverage/47c3d04641f44b1e950a821bcc4e93d1)](https://app.codacy.com/gh/piotr-janczukowicz/bitbucket-client/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_coverage)
[![Codacy Badge](https://app.codacy.com/project/badge/Grade/47c3d04641f44b1e950a821bcc4e93d1)](https://app.codacy.com/gh/piotr-janczukowicz/bitbucket-client/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade)

## Why this library

- **Authentication.** Cloud API tokens, access tokens, OAuth 2.0 tokens that the caller renews, and Data Center HTTP
  access tokens and passwords.
- **Retries and rate limits.** Every `429` is waited out from `Retry-After`, or from a doubling wait when it has none,
  and Cloud's quota is available from the client. A failure to connect is retried; a `POST` is not repeated after the
  request may have reached Bitbucket.
- **Errors.** A failed response becomes a typed exception (`BitbucketNotFoundException`,
  `BitbucketRateLimitException`, `BitbucketValidationException`, ...) that carries Bitbucket's message and validation
  errors.
- **Pagination.** Cloud's `next` links and Data Center's `start` offsets are followed lazily as a `BitbucketPage`, with a
  page limit and a guard against a link that leaves the API.
- **Two flavors.** The flavor comes from the host. Data Center's XSRF headers are added for you, and the web site
  `bitbucket.org` is refused as an API root.
- **JSON.** A codec for each flavor's JSON (unknown properties ignored, immutable collections).

## Install

**Requirements:** Java 21. The library is a Java module, `io.github.piotr_janczukowicz.bitbucketclient`, and also works
on the class path.

```xml
<dependency>
    <groupId>io.github.piotr-janczukowicz</groupId>
    <artifactId>bitbucket-client</artifactId>
    <version>LATEST_VERSION</version>
</dependency>
```

Replace `LATEST_VERSION` with the newest entry on the
[releases page](https://github.com/piotr-janczukowicz/bitbucket-client/releases).

## Quick start

```java
try (BitbucketClient client = BitbucketClients.create(
        BitbucketAuthenticationProviders.apiToken(email, token), "my-app/1.0")) {
    BitbucketCaller caller = BitbucketCaller.of(client);
}
```

`BitbucketCaller` sends a call and decodes the answer: `fetch` returns the decoded body, `find` returns an empty
`Optional` on a 404, and `list` returns a `BitbucketPage` for the `BitbucketListSpec` of the endpoint. A library that
models Bitbucket's operations builds its calls and hands them to the caller.

## Authentication

```java
// Cloud: an API token with the email of the Atlassian account, sent as Authorization: Basic
BitbucketAuthenticationProviders.apiToken(email, token);

// Cloud: a workspace, project or repository access token; Data Center: an HTTP access token. Sent as Authorization: Bearer
BitbucketAuthenticationProviders.accessToken(token);

// Cloud: an OAuth 2.0 access token that you renew; canRenew says whether tokens now returns a new one
BitbucketAuthenticationProviders.oauth(tokens::current, refused -> tokens.refresh());

// Data Center: a username and password, sent as Authorization: Basic
BitbucketAuthenticationProviders.basic(user, password);
```

A token is never put in the query string and never shows in `toString`. App passwords are not supported: Atlassian
removed them.

## Configuration

`BitbucketClients.create(authentication, userAgent, configuration)` takes a `BitbucketClientConfiguration`. It holds the
`ServiceClientSettings` that every service client shares (the base URI, headers, transport, retries and pagination
limits), which `settings(...)` changes, and the settings of the service: the rate-limit listener and the flavor.
Without a configuration the client talks to Bitbucket Cloud at `https://api.bitbucket.org/2.0/`.

```java
BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
        .settings(s -> s.baseUri(URI.create("https://bitbucket.example.com")))
        .build();
```

The base URI of a Data Center instance is its root; the client appends `/rest/`.

## User guide

The [user guide](docs/guide/README.md) has a chapter for each topic below.

| Topic | In short |
|---|---|
| [Configuration](docs/guide/configuration.md) | Every option, the two flavors and their API roots |
| [Authentication in depth](docs/guide/authentication.md) | The credential factories and which flavor takes which, renewing OAuth tokens, security notes |
| [Rate limiting](docs/guide/rate-limiting.md) | Every `429` is waited out; Cloud's quota headers; a wait over `maxRateLimitWait` throws `BitbucketRateLimitException` |
| [Exception handling](docs/guide/exception-handling.md) | HTTP errors are unchecked `BitbucketApiException` subclasses; what the client handles and what you should |

## Disclaimer

**bitbucket-client is tested with unit tests against recorded and mocked responses that follow the API descriptions Atlassian publishes. Verify the behavior of any operation you depend on before using it in production. This library is new and not yet proven in production.**

It is not affiliated with, endorsed by or sponsored by Atlassian; Bitbucket is a trademark of its owner.

## License

[MIT](LICENSE)
