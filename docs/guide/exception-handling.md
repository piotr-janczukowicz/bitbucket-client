# Exception handling

Previous: [Rate limiting in depth](rate-limiting.md) · [Guide index](README.md)

## What reaches your code

| Exception | When | Type |
|---|---|---|
| `BitbucketUnauthorizedException` | 401: the credential is missing, expired, revoked or not accepted for the endpoint | unchecked |
| `BitbucketForbiddenException` | 403: the credential lacks a scope or permission (never a rate limit) | unchecked |
| `BitbucketNotFoundException` | 404: the resource is missing, or not visible to this credential | unchecked |
| `BitbucketValidationException` | 422, or 400 with the fields at fault: the payload was rejected; `errors()` lists the fields | unchecked |
| `BitbucketRateLimitException` | a 429 the client did not wait out (see [Rate limiting](rate-limiting.md#long-waits-fail-fast)) | unchecked |
| `BitbucketApiException` | any other unsuccessful status, such as a 400 without fields, 409 or 5xx after the retries | unchecked |
| `PaginationLimitExceededException` | the page limit of the configuration ended a list walk | unchecked |
| `HttpOriginViolationException` | a link or a target lies outside the API root; nothing was sent | unchecked |
| `IOException` | the transport failed: connection, timeout, TLS | checked |

The type depends on the status only, never on the text of the message. Every `BitbucketApiException` carries
`statusCode()`, `headers()`, `method()` and `uri()` and the message and raw body of the answer.

## What the client handles for you

- **Rate limits** are waited out within `maxRateLimitWait`; see [Rate limiting](rate-limiting.md).
- **Transient failures** are retried: I/O failures and the retryable `5xx` statuses of `RetryConfiguration`. A `POST`,
  `PATCH`, `PUT` or `DELETE` that fails after the request was sent is not repeated, because the change may have been
  applied.
- **A 304** is handled by the conditional cache; you do not see it.
- **Data Center's XSRF check**: the client adds the headers it asks for; see [Configuration](configuration.md#data-center-request-rules).

## What you should handle

- **Not found.** `BitbucketNotFoundException` does not prove the resource is missing: Bitbucket answers 404 for a
  resource the credential may not see. For a lookup of one resource, use `caller.find(...)`, which turns a 404 into an
  empty result.
- **Validation.** Read `errors()` of `BitbucketValidationException`: each `BitbucketValidationError` has the `field`
  (on Data Center, the context of the error) and its `messages`. The list is empty when the body names no field, as for
  a 422 with a text message. Retrying does not help.
- **Rate limits that outlast the wait.** Catch `BitbucketRateLimitException` and decide whether to schedule the call
  later.

```java
try {
    caller.send(call);
} catch (BitbucketValidationException e) {
    e.errors().forEach(error -> log.warn("{}: {}", error.field(), error.messages()));
}
```
