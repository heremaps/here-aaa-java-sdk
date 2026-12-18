package com.here.account.oauth2;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.here.account.util.JacksonSerializer;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class AuthorizationDetailRequestTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    public void serializesJsonWithCamelCaseNames() throws Exception {
        AuthorizationDetailRequest detail = decision();
        AccessTokenRequest request = new ClientCredentialsGrantRequest()
                .setAuthorizationDetails(Collections.singletonList(detail));

        JsonNode json = mapper.readTree(new JacksonSerializer().objectToJson(request));
        JsonNode entry = json.get("authorizationDetails").get(0);
        assertEquals("decision", entry.get("type").asText());
        assertEquals("data", entry.get("serviceId").asText());
        assertEquals("read", entry.get("action").asText());
        assertEquals(detail.getResource(), entry.get("resource").asText());
        assertTrue(entry.get("forwardPolicyNames").asBoolean());
        assertFalse(entry.has("service_id"));
        assertFalse(entry.has("forward_policy_names"));
        assertEquals(json.get("authorizationDetails"),
                mapper.readTree(request.toJson()).get("authorizationDetails"));
    }

    @Test
    public void serializesOneJsonArrayFormValueForBothAuthenticationModes() throws Exception {
        AuthorizationDetailRequest detail = decision();
        for (AccessTokenRequest request : requests()) {
            assertSame(request, request.setAuthorizationDetails(Collections.singletonList(detail)));
            assertEquals(Collections.singletonList(detail), request.getAuthorizationDetails());
            Map<String, List<String>> form = request.toFormParams();
            assertFalse(form.containsKey("authorizationDetails"));
            assertEquals(1, form.get("authorization_details").size());
            JsonNode array = mapper.readTree(form.get("authorization_details").get(0));
            assertEquals(1, array.size());
            JsonNode entry = array.get(0);
            assertEquals(5, entry.size());
            assertEquals("decision", entry.get("type").asText());
            assertEquals("data", entry.get("service_id").asText());
            assertEquals("read", entry.get("action").asText());
            assertEquals(detail.getResource(), entry.get("resource").asText());
            assertTrue(entry.get("forward_policy_names").asBoolean());
            assertFalse(entry.has("serviceId"));
            assertFalse(entry.has("forwardPolicyNames"));
            assertEquals(Collections.singletonList("client_credentials"), form.get("grant_type"));
        }
    }

    @Test
    public void preservesMultipleDetailsFalseAndEscapedValues() throws Exception {
        String resource = "hrn:here:cda:us-east-1:my:dataset/\"a\\b&c=+ \u00e9";
        AuthorizationDetailRequest first = decision().setResource(resource).setForwardPolicyNames(false);
        AuthorizationDetailRequest second = decision().setType("authorization").setAction("write")
                .setForwardPolicyNames(null);
        AccessTokenRequest request = new ClientCredentialsGrantRequest()
                .setAuthorizationDetails(Arrays.asList(first, second))
                .setScope("project-scope")
                .setExpiresIn(3600L)
                .setResource(Collections.singletonList("https://example.com/api"));

        Map<String, List<String>> form = request.toFormParams();
        JsonNode details = mapper.readTree(form.get("authorization_details").get(0));
        assertEquals(2, details.size());
        assertEquals(resource, details.get(0).get("resource").asText());
        assertFalse(details.get(0).get("forward_policy_names").asBoolean());
        assertEquals("authorization", details.get(1).get("type").asText());
        assertEquals("write", details.get(1).get("action").asText());
        assertFalse(details.get(1).has("forward_policy_names"));
        assertEquals(Collections.singletonList("project-scope"), form.get("scope"));
        assertEquals(Collections.singletonList("3600"), form.get("expires_in"));
        assertEquals(Collections.singletonList("https://example.com/api"), form.get("resource"));
    }

    @Test
    public void omitsUnsetOptionalFieldsForExternalDetails() throws Exception {
        AuthorizationDetailRequest external = new AuthorizationDetailRequest().setType("external");
        AccessTokenRequest request = new ClientCredentialsGrantRequest()
                .setAuthorizationDetails(Collections.singletonList(external));
        assertEquals(mapper.readTree("[{\"type\":\"external\"}]"),
                mapper.readTree(request.toFormParams().get("authorization_details").get(0)));
        assertEquals(mapper.readTree("{\"type\":\"external\"}"),
                mapper.readTree(new JacksonSerializer().objectToJson(external)));
        assertNull(external.getServiceId());
        assertNull(external.getAction());
        assertNull(external.getResource());
        assertNull(external.getForwardPolicyNames());
    }

    @Test
    public void omitsNullDetailsAndSendsExplicitEmptyArray() throws Exception {
        for (AccessTokenRequest request : requests()) {
            assertNull(request.getAuthorizationDetails());
            assertFalse(request.toFormParams().containsKey("authorization_details"));
            assertFalse(mapper.readTree(new JacksonSerializer().objectToJson(request))
                    .has("authorizationDetails"));

            request.setAuthorizationDetails(Collections.<AuthorizationDetailRequest>emptyList());
            assertEquals(Collections.singletonList("[]"), request.toFormParams().get("authorization_details"));
            request.setAuthorizationDetails(null);
            assertFalse(request.toFormParams().containsKey("authorization_details"));
        }
    }

    private List<AccessTokenRequest> requests() {
        return Arrays.asList(new ClientCredentialsGrantRequest(),
                new ClientAssertionCredentialsGrantRequest("signed-assertion"));
    }

    private AuthorizationDetailRequest decision() {
        return new AuthorizationDetailRequest().setType("decision").setServiceId("data")
                .setAction("read").setResource("hrn:here:cda:us-east-1:my:dataset")
                .setForwardPolicyNames(true);
    }
}
