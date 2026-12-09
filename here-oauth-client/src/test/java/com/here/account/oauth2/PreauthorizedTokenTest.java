package com.here.account.oauth2;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.here.account.auth.NoAuthorizer;
import com.here.account.http.HttpConstants;
import com.here.account.http.HttpProvider;
import com.here.account.util.Clock;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.MockitoAnnotations;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(Parameterized.class)
public class PreauthorizedTokenTest {
    @Parameterized.Parameters(name = "jwt={0}, alwaysRequestNewToken={1}")
    public static Collection<Object[]> modes() {
        return Arrays.asList(new Object[][] {
                {false, false}, {false, true}, {true, false}, {true, true}
        });
    }

    private final boolean jwt;
    private final boolean alwaysRequestNewToken;
    private HttpProvider httpProvider;
    private ClientAuthorizationRequestProvider credentials;
    private Clock clock;
    private final ObjectMapper mapper = new ObjectMapper();
    private final List<AuthorizationDetailRequest> details = Collections.singletonList(
            new AuthorizationDetailRequest().setType("decision").setServiceId("data")
                    .setAction("read").setResource("hrn:here:cda:us-east-1:my:dataset")
                    .setForwardPolicyNames(true));

    @Captor
    private ArgumentCaptor<Map<String, List<String>>> formCaptor;

    public PreauthorizedTokenTest(boolean jwt, boolean alwaysRequestNewToken) {
        this.jwt = jwt;
        this.alwaysRequestNewToken = alwaysRequestNewToken;
    }

    @Before
    public void setUp() throws Exception {
        MockitoAnnotations.initMocks(this);
        httpProvider = mock(HttpProvider.class);
        HttpProvider.HttpResponse response = mock(HttpProvider.HttpResponse.class);
        when(response.getStatusCode()).thenReturn(200);
        String body = "{\"access_token\":\"preauthorized-token\",\"expires_in\":3600,"
                + "\"authorization_details\":[{\"type\":\"decision\",\"service_id\":\"data\","
                + "\"action\":\"read\",\"resource\":\"hrn:here:cda:us-east-1:my:dataset\","
                + "\"forward_policy_names\":[\"Policy1\"]}]}";
        when(response.getResponseBody()).thenAnswer(invocation ->
                new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
        when(httpProvider.execute(any(HttpProvider.HttpRequest.class))).thenReturn(response);
        HttpProvider.HttpRequest request = mock(HttpProvider.HttpRequest.class);
        when(httpProvider.getRequest(any(HttpProvider.HttpRequestAuthorizer.class),
                anyString(), anyString(), org.mockito.Matchers.<Map<String, List<String>>>any()))
                .thenReturn(request);

        clock = mock(Clock.class);
        when(clock.currentTimeMillis()).thenAnswer(invocation -> System.currentTimeMillis());
        credentials = mock(ClientAuthorizationRequestProvider.class);
        when(credentials.getClock()).thenReturn(clock);
        when(credentials.getTokenEndpointUrl()).thenReturn("https://example.com/oauth2/token");
        when(credentials.getHttpMethod()).thenReturn(HttpConstants.HttpMethods.POST);
        when(credentials.getClientAuthorizer()).thenReturn(new NoAuthorizer());
        AtomicInteger assertionCounter = new AtomicInteger();
        when(credentials.getNewAccessTokenRequest()).thenAnswer(invocation -> jwt
                ? new ClientAssertionCredentialsGrantRequest("assertion-" + assertionCounter.incrementAndGet())
                : new ClientCredentialsGrantRequest());
    }

    @Test
    public void sendsDetailsOnEveryNewOrRefreshedRequest() throws Exception {
        try (HereAccessTokenProvider provider = builder().setAuthorizationDetails(details).build()) {
            assertTokenResponse(provider.getAccessTokenResponse());
            if (alwaysRequestNewToken) {
                assertTokenResponse(provider.getAccessTokenResponse());
            } else {
                assertTokenResponse(provider.getAccessTokenResponse());
                verify(httpProvider, times(1)).execute(any(HttpProvider.HttpRequest.class));
                ArgumentCaptor<Runnable> refresh = ArgumentCaptor.forClass(Runnable.class);
                verify(clock).schedule(any(), refresh.capture(), anyLong());
                refresh.getValue().run();
                assertTokenResponse(provider.getAccessTokenResponse());
            }
        }
        verifyForms(2, true);
        verify(credentials, times(2)).getNewAccessTokenRequest();
        if (jwt) {
            assertEquals(Collections.singletonList("assertion-1"),
                    formCaptor.getAllValues().get(0).get("client_assertion"));
            assertEquals(Collections.singletonList("assertion-2"),
                    formCaptor.getAllValues().get(1).get("client_assertion"));
        }
    }

    @Test
    public void leavesExistingRequestsUnchangedWhenNotConfigured() throws Exception {
        try (HereAccessTokenProvider provider = builder().build()) {
            assertEquals("preauthorized-token", provider.getAccessToken());
        }
        verifyForms(1, false);
    }

    @Test
    public void preservesDetailsFromCustomCredentialProvider() throws Exception {
        AccessTokenRequest request = (jwt
                ? new ClientAssertionCredentialsGrantRequest("custom-assertion")
                : new ClientCredentialsGrantRequest()).setAuthorizationDetails(details);
        when(credentials.getNewAccessTokenRequest()).thenReturn(request);
        try (HereAccessTokenProvider provider = builder().build()) {
            assertEquals("preauthorized-token", provider.getAccessToken());
        }
        verifyForms(1, true);
    }

    private HereAccessTokenProvider.Builder builder() {
        return HereAccessTokenProvider.builder().setHttpProvider(httpProvider)
                .setClientAuthorizationRequestProvider(credentials)
                .setAlwaysRequestNewToken(alwaysRequestNewToken);
    }

    private void assertTokenResponse(AccessTokenResponse response) {
        assertEquals("preauthorized-token", response.getAccessToken());
        assertEquals(1, response.getAuthorizationDetails().size());
        AuthorizationDetailResponse detail = response.getAuthorizationDetails().get(0);
        assertEquals("decision", detail.getType());
        assertEquals("data", detail.getServiceId());
        assertEquals("read", detail.getAction());
        assertEquals("hrn:here:cda:us-east-1:my:dataset", detail.getResource());
        assertEquals(Collections.singletonList("Policy1"), detail.getForwardPolicyNames());
    }

    private void verifyForms(int count, boolean hasDetails) throws Exception {
        verify(httpProvider, times(count)).getRequest(any(HttpProvider.HttpRequestAuthorizer.class),
                eq("POST"), eq("https://example.com/oauth2/token"), formCaptor.capture());
        for (Map<String, List<String>> form : formCaptor.getAllValues()) {
            assertEquals(Collections.singletonList("client_credentials"), form.get("grant_type"));
            if (hasDetails) {
                assertEquals(1, form.get("authorization_details").size());
                JsonNode array = mapper.readTree(form.get("authorization_details").get(0));
                assertEquals(mapper.readTree("[{\"type\":\"decision\",\"service_id\":\"data\","
                        + "\"action\":\"read\",\"resource\":\"hrn:here:cda:us-east-1:my:dataset\","
                        + "\"forward_policy_names\":true}]"), array);
            } else {
                assertFalse(form.containsKey("authorization_details"));
            }
            if (jwt) {
                assertEquals(Collections.singletonList(
                        ClientAssertionCredentialsGrantRequest.CLIENT_ASSERTION_TYPE_JWT_BEARER),
                        form.get("client_assertion_type"));
                assertNotNull(form.get("client_assertion"));
            } else {
                assertFalse(form.containsKey("client_assertion"));
                assertFalse(form.containsKey("client_assertion_type"));
            }
        }
    }
}
