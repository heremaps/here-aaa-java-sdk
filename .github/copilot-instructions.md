# Copilot instructions

## Build and tests

Use Java 8 source compatibility and Maven from the repository root.

- Build/package without running tests: `mvn -DskipTests clean package`
- Run the full build and tests: `mvn clean verify`
- Run one unit test class: `mvn -pl here-oauth-client -Dtest=HereAccessTokenProviderTest test`
- Run one integration test class: `mvn -pl here-oauth-client -Dit.test=SignInWithClientCredentialsIT verify`

Unit tests use JUnit 4 and are selected by Surefire (`*Test`); integration tests use Failsafe (`*IT`) and run through `verify`. Integration tests that contact HERE require valid credentials. Supply them through `~/.here/credentials.properties`, `-DhereCredentialsFile=<path>`, or the system properties used in CI (`here.token.endpoint.url`, `here.access.key.id`, and `here.access.key.secret`). The example module contains tutorials and their own tests; `here-oauth-client-dist` assembles the distribution bundle. No separate lint command is configured.

## Architecture

The root Maven project builds three modules: `here-oauth-client` is the published Java library, `examples/here-oauth-client-example` contains runnable tutorials, and `here-oauth-client-dist` packages the library, Javadocs, and example into a distribution.

The library separates credential/authentication providers (`auth` and `auth.provider`), token and OAuth request/response behavior (`oauth2`), and the HTTP transport contract (`http`). `HereAccessTokenProvider.Builder` composes those pieces: its default credential chain checks system properties, `~/.here/credentials.ini`, `~/.here/credentials.properties`, then the run-as-id token file; its default transport is Apache HTTP Client. `HereAccount` builds a `TokenEndpoint` from the transport and authorization provider, and `TokenEndpoint` sends and parses token requests. The access-token provider caches and refreshes tokens by default; `setAlwaysRequestNewToken(true)` requests a token on every call. HTTP transport, credentials, serializer, clock, and retry policy can be injected where supported, so tests and alternate integrations can avoid live network dependencies.

OAuth 1.0 client-credential signing remains supported. `private_key_jwt` is another supported token-endpoint authentication mode; the system-properties provider detects it when `here.auth.method=private_key_jwt` and its required client ID/private key are present. Its request provider generates a new assertion for each token request. Keep changes to either mode consistent with credential loading, request construction, and token endpoint handling.

## Repository conventions

- Keep production and test package paths aligned under `here-oauth-client/src/{main,test}/java/com/here/account`.
- Use `*Test` for unit tests and `*IT` for integration tests. Unit tests commonly inject a fake `HttpProvider` and a controllable `Clock`; keep tests of network behavior separate from credential-backed integration tests.
- Credential-backed tests use the shared `AbstractCredentialTezt` setup. It supports the default credentials file, `hereCredentialsFile`, and CI system properties; tests can fall back to mock values when they do not need a real account.
- Credential-provider precedence is meaningful: system properties override file-based sources, and the default chain falls through in its documented order. Preserve this when changing provider discovery.
- The public API is documented in Javadocs, and README usage examples describe supported token acquisition patterns. Update relevant Javadocs or README guidance when changing public behavior.
