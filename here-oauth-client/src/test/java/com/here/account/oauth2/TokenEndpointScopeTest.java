/*
 * Copyright (c) 2026 HERE Europe B.V.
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
package com.here.account.oauth2;

import com.here.account.auth.JwtClientAssertionProvider;
import com.here.account.auth.NoAuthorizer;
import com.here.account.auth.OAuth1ClientCredentialsProvider;
import com.here.account.auth.OAuth1Signer;
import com.here.account.http.HttpProvider;
import com.here.account.util.SettableSystemClock;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TokenEndpointScopeTest {
    private static final String TOKEN_ENDPOINT = "https://account.api.here.com/oauth2/token";
    private static final String SERVICE_SCOPE = "hlr:geoCode";
    private static final String MULTIPLE_SERVICE_SCOPES = "hlr:geoCode hlr:traffic";
    private static final String PROJECT_SCOPE =
            "hrn:here:authorization::test-realm:project/test-project";
    private static final String SERVICE_AND_PROJECT_SCOPE = MULTIPLE_SERVICE_SCOPES + " " + PROJECT_SCOPE;

    @Test
    public void oauth1ProviderForwardsServiceAndProjectScopesUnchanged() throws Exception {
        assertOAuth1ScopeForwarded(SERVICE_SCOPE);
        assertOAuth1ScopeForwarded(MULTIPLE_SERVICE_SCOPES);
        assertOAuth1ScopeForwarded(SERVICE_AND_PROJECT_SCOPE);
        assertOAuth1ScopeForwarded(PROJECT_SCOPE);
        assertOAuth1ScopeForwarded(null);
    }

    @Test
    public void privateKeyJwtProviderForwardsServiceAndProjectScopesUnchanged() throws Exception {
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
        keyPairGenerator.initialize(2048);
        KeyPair keyPair = keyPairGenerator.generateKeyPair();

        assertJwtScopeForwarded(keyPair, SERVICE_SCOPE);
        assertJwtScopeForwarded(keyPair, MULTIPLE_SERVICE_SCOPES);
        assertJwtScopeForwarded(keyPair, SERVICE_AND_PROJECT_SCOPE);
        assertJwtScopeForwarded(keyPair, PROJECT_SCOPE);
        assertJwtScopeForwarded(keyPair, null);
    }

    @Test
    public void returnsPartlyGrantedScopeUnchanged() throws Exception {
        String requestedScope = SERVICE_AND_PROJECT_SCOPE;
        String grantedScope = SERVICE_SCOPE;
        CapturingHttpProvider httpProvider = new CapturingHttpProvider(200, successResponse(grantedScope));
        ClientAuthorizationRequestProvider authorizationProvider = new OAuth1ClientCredentialsProvider(
                new SettableSystemClock(), TOKEN_ENDPOINT, "test-access-key-id", "test-access-key-secret",
                requestedScope);
        TokenEndpoint tokenEndpoint = HereAccount.getTokenEndpoint(httpProvider, authorizationProvider);

        AccessTokenResponse response = tokenEndpoint.requestToken(new ClientCredentialsGrantRequest());

        assertEquals(Collections.singletonList(requestedScope), httpProvider.formParams.get("scope"));
        assertEquals(grantedScope, response.getScope());
    }

    @Test
    public void returnsNullWhenGrantedScopeIsAbsent() throws Exception {
        CapturingHttpProvider httpProvider = new CapturingHttpProvider(200, successResponse(null));
        ClientAuthorizationRequestProvider authorizationProvider = new OAuth1ClientCredentialsProvider(
                new SettableSystemClock(), TOKEN_ENDPOINT, "test-access-key-id", "test-access-key-secret",
                PROJECT_SCOPE);
        TokenEndpoint tokenEndpoint = HereAccount.getTokenEndpoint(httpProvider, authorizationProvider);

        AccessTokenResponse response = tokenEndpoint.requestToken(new ClientCredentialsGrantRequest());

        assertEquals(Collections.singletonList(PROJECT_SCOPE), httpProvider.formParams.get("scope"));
        assertNull(response.getScope());
    }

    @Test
    public void rejectedScopePreservesHereErrorCodeAndMessage() throws Exception {
        int expectedErrorCode = 42107;
        String expectedMessage = "Requested service scope is not allowed";
        String errorResponse = "{\"error\":\"invalid_scope\",\"errorCode\":" + expectedErrorCode
                + ",\"message\":\"" + expectedMessage + "\"}";
        CapturingHttpProvider httpProvider = new CapturingHttpProvider(400, errorResponse);
        ClientAuthorizationRequestProvider authorizationProvider = new OAuth1ClientCredentialsProvider(
                new SettableSystemClock(), TOKEN_ENDPOINT, "test-access-key-id", "test-access-key-secret",
                SERVICE_SCOPE);
        TokenEndpoint tokenEndpoint = HereAccount.getTokenEndpoint(httpProvider, authorizationProvider);

        try {
            tokenEndpoint.requestToken(new ClientCredentialsGrantRequest());
        } catch (AccessTokenException exception) {
            assertEquals(expectedErrorCode, exception.getErrorResponse().getErrorCode().intValue());
            assertEquals(expectedMessage, exception.getErrorResponse().getMessage());
            return;
        }
        throw new AssertionError("Expected the token request to be rejected");
    }

    private void assertOAuth1ScopeForwarded(String scope) throws Exception {
        CapturingHttpProvider httpProvider = new CapturingHttpProvider(successResponse(scope));
        ClientAuthorizationRequestProvider authorizationProvider = new OAuth1ClientCredentialsProvider(
                new SettableSystemClock(), TOKEN_ENDPOINT, "test-access-key-id", "test-access-key-secret", scope);
        TokenEndpoint tokenEndpoint = HereAccount.getTokenEndpoint(httpProvider, authorizationProvider);

        AccessTokenResponse response = tokenEndpoint.requestToken(new ClientCredentialsGrantRequest());

        assertEquals(scope == null ? null : Collections.singletonList(scope),
                httpProvider.formParams.get("scope"));
        assertEquals(scope, response.getScope());
        assertTrue(httpProvider.authorizer instanceof OAuth1Signer);
        assertEquals("POST", httpProvider.method);
        assertEquals(TOKEN_ENDPOINT, httpProvider.url);
        assertNotNull(httpProvider.authorizationHeader);
        assertTrue(httpProvider.authorizationHeader.startsWith("OAuth "));
    }

    private void assertJwtScopeForwarded(KeyPair keyPair, String scope) throws Exception {
        CapturingHttpProvider httpProvider = new CapturingHttpProvider(successResponse(scope));
        JwtClientAssertionProvider authorizationProvider = new JwtClientAssertionProvider(
                new SettableSystemClock(), TOKEN_ENDPOINT, "test-client-id", keyPair.getPrivate(), scope);
        TokenEndpoint tokenEndpoint = HereAccount.getTokenEndpoint(
                httpProvider, (ClientAuthorizationRequestProvider) authorizationProvider);

        AccessTokenResponse response = tokenEndpoint.requestToken(authorizationProvider.getNewAccessTokenRequest());

        assertEquals(scope == null ? null : Collections.singletonList(scope),
                httpProvider.formParams.get("scope"));
        assertEquals(scope, response.getScope());
        assertTrue(httpProvider.authorizer instanceof NoAuthorizer);
        assertEquals("POST", httpProvider.method);
        assertEquals(TOKEN_ENDPOINT, httpProvider.url);
        assertNull(httpProvider.authorizationHeader);
        assertNotNull(httpProvider.formParams.get("client_assertion"));
    }

    private static String successResponse(String scope) {
        return "{\"access_token\":\"test-token\",\"token_type\":\"Bearer\",\"expires_in\":3600"
                + (scope == null ? "" : ",\"scope\":\"" + scope + "\"") + "}";
    }

    private static final class CapturingHttpProvider implements HttpProvider {
        private final int statusCode;
        private final String responseBody;
        private HttpRequestAuthorizer authorizer;
        private String method;
        private String url;
        private Map<String, List<String>> formParams;
        private String authorizationHeader;

        private CapturingHttpProvider(String responseBody) {
            this(200, responseBody);
        }

        private CapturingHttpProvider(int statusCode, String responseBody) {
            this.statusCode = statusCode;
            this.responseBody = responseBody;
        }

        @Override
        public HttpRequest getRequest(HttpRequestAuthorizer authorizer, String method, String url,
                                      Map<String, List<String>> formParams) {
            this.authorizer = authorizer;
            this.method = method;
            this.url = url;
            this.formParams = formParams;
            HttpRequest request = new HttpRequest() {
                @Override
                public void addAuthorizationHeader(String value) {
                    authorizationHeader = value;
                }
            };
            authorizer.authorize(request, method, url, formParams);
            return request;
        }

        @Override
        public HttpRequest getRequest(HttpRequestAuthorizer authorizer, String method, String url,
                                      String requestBodyJson) {
            throw new UnsupportedOperationException("Token endpoint should use form parameters");
        }

        @Override
        public HttpResponse execute(HttpRequest request) {
            return new HttpResponse() {
                @Override
                public int getStatusCode() {
                    return statusCode;
                }

                @Override
                public long getContentLength() {
                    return responseBody.getBytes(StandardCharsets.UTF_8).length;
                }

                @Override
                public InputStream getResponseBody() throws IOException {
                    return new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
                }

                @Override
                public Map<String, List<String>> getHeaders() {
                    return Collections.singletonMap("Content-Type", Collections.singletonList("application/json"));
                }
            };
        }

        @Override
        public void close() throws IOException {
        }
    }
}
