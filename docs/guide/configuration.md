# Configuration

Next: [Authentication in depth](authentication.md) · [Guide index](README.md)

`BitbucketClientConfiguration.builder()` builds an immutable configuration; `BitbucketClientConfiguration.defaults()`
targets Bitbucket Cloud. Pass it to `BitbucketClients.create(authentication, userAgent, configuration)`.

A configuration is a record of the `ServiceClientSettings` that every service client shares and the settings of the
Bitbucket service. The shared settings change through `settings(s -> ...)`, which hands over the `ServiceClientSettings`
builder; the changes of several calls add up.

| Shared setting, in `settings(...)` | What it sets |
|---|---|
| `baseUri` | The API root of Cloud, or the root of a Data Center instance. Default `https://api.bitbucket.org/2.0/`. See below |
| `defaultHeaders` | Headers sent with every request; never `User-Agent`, which is an argument of `create`, nor `Authorization`, which comes from the authentication |
| `transport` | Connection and concurrency limits of the HTTP transport, changed through `transport(t -> ...)` on the `HttpTransportConfiguration` builder |
| `retry` | How a failed request is retried; see [Rate limiting](rate-limiting.md) |
| `mutationInterval` | The least time between two requests that change state; zero for no pacing |
| `conditionalCache` | Limits of the conditional (ETag) cache: `maxEntries`, `maxBodyBytes` and `maxBytes` of `ConditionalCacheConfiguration` |
| `callObserver` | Observes every call |
| `allowInsecureHttp` | Allows `http://` to a remote host; off by default, and a loopback host never needs it |
| `pagination` | `perPage` and `maxPages` (or `unlimitedPages()`) |

| Bitbucket setting, on the builder | What it sets |
|---|---|
| `rateLimitListener` | Receives the quota that responses report; Cloud only |
| `flavor` | `CLOUD` or `DATA_CENTER`; taken from the host unless set |

The Javadoc of `BitbucketClientConfiguration` has the Bitbucket defaults and checks, and that of `ServiceClientSettings`
the defaults of the transport, retry and conditional cache and the limits of each shared setting.

## Flavors and API roots

| Flavor | Base URI | API root the client uses |
|---|---|---|
| `CLOUD` | `https://api.bitbucket.org/2.0/` (the default) | the same; a base URI without a path gets `/2.0` |
| `DATA_CENTER` | the instance root, such as `https://bitbucket.example.com` or `https://example.com/bitbucket` | the instance root plus `/rest/`, with the context path kept; a base URI that already ends in `/rest` is not extended again |

The flavor is `CLOUD` for the host `api.bitbucket.org` and `DATA_CENTER` for any other host. Set it with `flavor(...)`
when the host does not show it, such as a Data Center instance behind a proxy. The configuration refuses, with an
`IllegalArgumentException`, the web hosts `bitbucket.org` and `www.bitbucket.org`, whose API lives at
`api.bitbucket.org`, and the `DATA_CENTER` flavor on `api.bitbucket.org`. Request paths are relative to the API root:
`repositories/ws` reaches `https://api.bitbucket.org/2.0/repositories/ws`, and `api/latest/projects` reaches
`https://bitbucket.example.com/rest/api/latest/projects`.

A `BitbucketListSpec` and a `BitbucketCaller` follow the flavor of the client: a list of the other flavor is refused
before anything is sent.

## Data Center request rules

Data Center refuses a state-changing request that its XSRF check does not recognise. A Data Center client adds the
headers to every request it sends, retries and redirects included:

- `Content-Type: application/json` on a `POST`, `PUT` or `PATCH` that has neither a body nor a `Content-Type`.
- `X-Atlassian-Token: no-check` on a `multipart/form-data` request.

A header that the request sets itself is kept. A Cloud client adds neither.

## Example

```java
BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
        .settings(s -> s.baseUri(URI.create("https://bitbucket.example.com"))
                .pagination(PaginationConfiguration.builder().perPage(100).maxPages(20).build()))
        .flavor(BitbucketFlavor.DATA_CENTER)
        .build();

try (BitbucketClient client = BitbucketClients.create(
        BitbucketAuthenticationProviders.accessToken(token), "my-app/1.0", configuration)) {
    BitbucketCaller caller = BitbucketCaller.of(client);
}
```

## Reading a list

A `BitbucketListSpec` says where the items and the way to the next page are in the JSON of a page. A library built on the
client declares one for each list endpoint; by hand it looks like this, here for a Data Center list of projects:

```java
record Project(String key, String name) {}

record Projects(List<Project> values, Boolean isLastPage, Integer nextPageStart) {}

BitbucketListSpec<Project> spec = BitbucketListSpec.dataCenter(
        JsonTypes.of(Projects.class), Projects::values, Projects::isLastPage, Projects::nextPageStart);

BitbucketPage<Project> page =
        caller.list(HttpCall.get("api/latest/projects"), BitbucketPageRequest.byPage(50), spec);
page.stream().forEach(project -> System.out.println(project.name()));
```

## Pagination

`BitbucketPageRequest.byPage()` asks for the first page with the configured page size, `byPage(int)` with a page size
of your choice (Bitbucket accepts at most 100, and a Data Center administrator may set a lower cap), and `none()` sends
no page parameter. The size travels as `pagelen` on Cloud and as `limit` on Data Center.

A Cloud list follows the `next` link of each page exactly as Bitbucket sent it. A Data Center list asks for the same URI
with `start` set to the `nextPageStart` of the page just read, until a page has `isLastPage` set. A 204 answer is an
empty last page. The page limit of the configuration ends a walk with a `PaginationLimitExceededException` instead of
stopping silently.
