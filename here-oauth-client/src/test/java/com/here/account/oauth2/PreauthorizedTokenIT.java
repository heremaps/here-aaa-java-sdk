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

import com.here.account.http.HttpProvider;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.Collections;

import static org.junit.Assert.*;

/**
 * Live HERE Account tests using the credentials supported by {@link AbstractCredentialTezt}.
 * Configure {@code here.preauthorized.serviceId}, {@code here.preauthorized.action},
 * {@code here.preauthorized.allowedResource}, and {@code here.preauthorized.deniedResource}
 * with an existing service/action and resources with known allow/deny decisions.
 * Each test makes one token request; allow for the service's per-identity rate limit
 * when running this class repeatedly or alongside other preauthorization tests.
 */
public class PreauthorizedTokenIT extends AbstractCredentialTezt {
    private HttpProvider httpProvider;
    private TokenEndpoint endpoint;
    private String serviceId;
    private String action;

    @Override
    @Before
    public void setUp() throws Exception {
        super.setUp();
        serviceId = fixture("serviceId");
        action = fixture("action");
        assertNotEquals("Configure real HERE credentials rather than the shared mock fallback",
                "https://mock.example.com", url);
        httpProvider = getHttpProvider();
        endpoint = HereAccount.getTokenEndpoint(httpProvider,
                (ClientAuthorizationRequestProvider) hereCredentialsProvider);
    }

    @After
    public void tearDown() throws IOException {
        if (httpProvider != null) {
            httpProvider.close();
        }
    }

    @Test
    public void requestsPreauthorizedTokenForAllowedDecision() {
        String resource = fixture("allowedResource");
        AccessTokenResponse response = endpoint.requestToken(request(resource));

        assertNotNull("Expected an access token", response.getAccessToken());
        assertFalse("Expected a nonblank access token", response.getAccessToken().trim().isEmpty());
        assertEquals("bearer", response.getTokenType());
        assertNotNull("Expected a token lifetime", response.getExpiresIn());
        assertTrue("Expected a positive token lifetime", response.getExpiresIn() > 0);
        assertNotNull("The service must return authorization details", response.getAuthorizationDetails());
        assertEquals(1, response.getAuthorizationDetails().size());

        AuthorizationDetailResponse detail = response.getAuthorizationDetails().get(0);
        assertEquals("decision", detail.getType());
        assertTrue("Expected the requested service ID or its alias",
                serviceId.equals(detail.getServiceId()) || serviceId.equals(detail.getServiceIdAlias()));
        assertEquals(action, detail.getAction());
        assertEquals(resource, detail.getResource());
        assertNotNull("Requested forwarded policy names must be returned", detail.getForwardPolicyNames());
        assertFalse("The allow fixture must match a named policy", detail.getForwardPolicyNames().isEmpty());
    }

    @Test
    public void rejectsPreauthorizedTokenForDeniedDecision() {
        String resource = fixture("deniedResource");
        AccessTokenRequest request = request(resource);
        try {
            endpoint.requestToken(request);
        } catch (AccessTokenException e) {
            assertEquals("A denied authorization decision must reject the token request", 403, e.getStatusCode());
            assertNotNull("Expected a parsed service error", e.getErrorResponse());
            return;
        }
        fail("Expected HTTP 403 for a denied decision");
    }

    private AccessTokenRequest request(String resource) {
        AuthorizationDetailRequest detail = new AuthorizationDetailRequest()
                .setType("decision")
                .setServiceId(serviceId)
                .setAction(action)
                .setResource(resource)
                .setForwardPolicyNames(true);
        return hereCredentialsProvider.getNewAccessTokenRequest()
                .setAuthorizationDetails(Collections.singletonList(detail));
    }

    private String fixture(String name) {
        String property = "here.preauthorized." + name;
        String value = System.getProperty(property);
        Assume.assumeTrue("Skipping live preauthorization test: set -D" + property,
                isNotBlank(value));
        return value;
    }
}
