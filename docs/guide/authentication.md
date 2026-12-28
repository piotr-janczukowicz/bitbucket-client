# Authentication in depth

Previous: [Configuration](configuration.md) · Next: [Rate limiting in depth](rate-limiting.md) · [Guide index](README.md)

`BitbucketAuthenticationProviders` creates a provider for each credential that Bitbucket documents for its REST APIs
([Cloud authentication](https://developer.atlassian.com/cloud/bitbucket/rest/intro/#authentication),
[Data Center REST API](https://developer.atlassian.com/server/bitbucket/rest/)).

| Factory | Credential | Flavor | Sent as |
|---|---|---|---|
| `apiToken(email, token)` | API token with the email of the Atlassian account | Cloud | `Authorization: Basic` of `email:token` |
| `accessToken(token)` | Workspace, project or repository access token | Cloud | `Authorization: Bearer` |
| `accessToken(token)` | HTTP access token | Data Center | `Authorization: Bearer` |
| `oauth(tokens, canRenew)` | OAuth 2.0 access token | Cloud | `Authorization: Bearer` |
| `basic(user, password)` | Username and password | Data Center | `Authorization: Basic` of `user:password` |

App passwords are not supported: Atlassian removed them from Bitbucket Cloud, so there is no factory for them. Use an
API token with its email instead. A provider does not check the flavor of the client it is used with; Bitbucket answers
401 for a credential the service does not accept.

## API tokens and access tokens

`apiToken(email, token)` takes the email of the Atlassian account the token belongs to, which is not blank and has no
`:`. `accessToken(token)` takes a token that is bound to a workspace, a project or a repository on Cloud, or to a user
or project on Data Center. Give a token only the scopes or permissions the calls need, and an expiry date.

```java
BitbucketClient client = BitbucketClients.create(
        BitbucketAuthenticationProviders.apiToken(email, System.getenv("BITBUCKET_API_TOKEN")), "my-app/1.0");
```

## OAuth 2.0 tokens

An OAuth 2.0 access token of Bitbucket Cloud expires, and your code refreshes it. `oauth(tokens, canRenew)` reads the
current token from `tokens` on each request. After a 401 the client asks `canRenew` with the refused token; if it
answers `true`, the request is sent once more with the token that `tokens` returns then.

```java
AuthenticationProvider provider = BitbucketAuthenticationProviders.oauth(
        store::accessToken,
        refused -> store.refresh(refused));
```

- `canRenew` answers `true` only when `tokens` now returns a different token; answer `false` when the refresh failed, so
  the 401 reaches your code.
- An exception that the supplier throws reaches the caller of that request unchanged. A blank token is an
  `IllegalArgumentException`, a `null` token a `NullPointerException`.

A bearer token that you replace without a renewal step comes from `AuthenticationProviders.bearer(identity, supplier)`
of the common core.

## Unauthenticated access

`AuthenticationProviders.none()` sends no `Authorization` header. Use it only for public data: both flavors hide most
endpoints from unauthenticated callers, and Cloud limits them per IP address.

```java
BitbucketClient client = BitbucketClients.create(AuthenticationProviders.none(), "my-app/1.0");
```

## Errors

- `BitbucketUnauthorizedException` (401): the credential is missing, expired, revoked, malformed or not accepted for
  this endpoint; the status alone does not say which.
- `BitbucketForbiddenException` (403): the credential is valid but its scopes or permissions fall short. A 403 is never
  a rate limit.
- `BitbucketNotFoundException` (404): the resource does not exist, or the credential may not see it.

```java
try {
    return caller.fetch(HttpCall.get("user"), CurrentUser.class);
} catch (BitbucketUnauthorizedException e) {
    throw new IllegalStateException("Credential expired or revoked, re-authenticate", e);
}
```

## Security

- A credential is sent in a header, never in the query string.
- A credential does not show in `toString` of a provider, and secrets in response headers are hidden when an exception
  is printed.
- Default headers in the configuration cannot set `Authorization`; the provider does.
- Keep tokens and passwords out of source code and logs.
