package com.here.account.oauth2;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.here.account.util.JacksonSerializer;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class AuthorizationDetailResponseTest {
    private final JacksonSerializer serializer = new JacksonSerializer();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String snakeCaseDetails = "[{\"type\":\"decision\",\"service_id\":\"SERVICE-123\","
            + "\"service_id_alias\":\"data\",\"action\":\"read\","
            + "\"resource\":\"hrn:here:cda:us-east-1:my:dataset\","
            + "\"forward_policy_names\":[\"Policy1\",\"Policy2\"],"
            + "\"allowed_subresources\":[\"subresource1\",\"subresource2\"]}]";

    @Test
    public void parsesSnakeCaseResponseAndRoundTrips() throws Exception {
        String json = "{\"access_token\":\"token\",\"token_type\":\"bearer\",\"expires_in\":3600,"
                + "\"scope\":\"project\",\"authorization_details\":" + snakeCaseDetails + "}";
        AccessTokenResponse response = parse(json, AccessTokenResponse.class);
        assertEquals("token", response.getAccessToken());
        assertEquals("bearer", response.getTokenType());
        assertEquals(Long.valueOf(3600), response.getExpiresIn());
        assertEquals("project", response.getScope());
        assertDetails(response);

        JsonNode serialized = mapper.readTree(serializer.objectToJson(response));
        assertEquals(mapper.readTree(json), serialized);
        assertDetails(parse(serialized.toString(), AccessTokenResponse.class));
    }

    @Test
    public void parsesCamelCaseAuthorizationDetails() {
        String json = "{\"access_token\":\"token\",\"authorizationDetails\":["
                + "{\"type\":\"decision\",\"serviceId\":\"SERVICE-123\",\"serviceIdAlias\":\"data\","
                + "\"action\":\"read\",\"resource\":\"hrn:here:cda:us-east-1:my:dataset\","
                + "\"forwardPolicyNames\":[\"Policy1\",\"Policy2\"],"
                + "\"allowedSubresources\":[\"subresource1\",\"subresource2\"]}]}";
        assertDetails(parse(json, AccessTokenResponse.class));
    }

    @Test
    public void preservesMultipleDetailsAndOptionalFields() {
        AccessTokenResponse response = parse("{\"authorization_details\":[{\"type\":\"authorization\","
                + "\"service_id\":\"data\",\"forward_policy_names\":[],\"allowed_subresources\":[]},"
                + "{\"type\":\"decision\",\"service_id\":\"account\",\"action\":\"read\"}]}",
                AccessTokenResponse.class);
        assertEquals(2, response.getAuthorizationDetails().size());
        AuthorizationDetailResponse first = response.getAuthorizationDetails().get(0);
        assertEquals("authorization", first.getType());
        assertEquals("data", first.getServiceId());
        assertTrue(first.getForwardPolicyNames().isEmpty());
        assertTrue(first.getAllowedSubresources().isEmpty());
        assertNull(first.getAction());
        assertNull(first.getResource());
        assertNull(first.getServiceIdAlias());
        AuthorizationDetailResponse second = response.getAuthorizationDetails().get(1);
        assertEquals("account", second.getServiceId());
        assertEquals("read", second.getAction());
        assertNull(second.getForwardPolicyNames());
        assertNull(second.getAllowedSubresources());
    }

    @Test
    public void parsesExternalDetailWithoutDecisionFields() throws Exception {
        String json = "{\"authorization_details\":[{\"type\":\"external\"}]}";
        AccessTokenResponse response = parse(json, AccessTokenResponse.class);
        AuthorizationDetailResponse external = response.getAuthorizationDetails().get(0);
        assertEquals("external", external.getType());
        assertNull(external.getServiceId());
        assertNull(external.getServiceIdAlias());
        assertNull(external.getAction());
        assertNull(external.getResource());
        assertNull(external.getForwardPolicyNames());
        assertNull(external.getAllowedSubresources());
        assertEquals(mapper.readTree(json), mapper.readTree(serializer.objectToJson(response)));
    }

    @Test
    public void preservesAbsentNullAndEmptyDetails() throws Exception {
        assertNull(parse("{}", AccessTokenResponse.class).getAuthorizationDetails());
        assertNull(parse("{\"authorization_details\":null}", AccessTokenResponse.class).getAuthorizationDetails());
        AccessTokenResponse empty = parse("{\"authorization_details\":[]}", AccessTokenResponse.class);
        assertTrue(empty.getAuthorizationDetails().isEmpty());
        assertEquals(mapper.readTree("{\"authorization_details\":[]}"),
                mapper.readTree(serializer.objectToJson(empty)));
        assertNull(new AccessTokenResponse().getAuthorizationDetails());
        assertNull(new AccessTokenResponse("token", "bearer", 3600L, null, null, null).getAuthorizationDetails());
        AccessTokenResponse legacy = new AccessTokenResponse("token", "bearer", 3600L, null, null, "scope");
        assertNull(legacy.getAuthorizationDetails());
        assertFalse(mapper.readTree(serializer.objectToJson(legacy)).has("authorization_details"));
    }

    @Test
    public void supportsConstructionWithDetails() {
        AuthorizationDetailResponse detail = new AuthorizationDetailResponse("decision", "SERVICE-123",
                "data", "read", "hrn:here:cda:us-east-1:my:dataset",
                Arrays.asList("Policy1", "Policy2"), Arrays.asList("subresource1", "subresource2"));
        AccessTokenResponse response = new AccessTokenResponse("token", "bearer", 3600L, null, null, null,
                Collections.singletonList(detail));
        assertDetails(response);
    }

    @Test
    public void parsesDetailsInFileTokenResponses() {
        FileAccessTokenResponse response = parse("{\"access_token\":\"token\",\"exp\":2000000000,"
                + "\"authorization_details\":" + snakeCaseDetails + "}", FileAccessTokenResponse.class);
        assertDetails(response);
        assertEquals(Long.valueOf(2000000000L), response.getExp());
    }

    private void assertDetails(AccessTokenResponse response) {
        assertEquals(1, response.getAuthorizationDetails().size());
        AuthorizationDetailResponse detail = response.getAuthorizationDetails().get(0);
        assertEquals("decision", detail.getType());
        assertEquals("SERVICE-123", detail.getServiceId());
        assertEquals("data", detail.getServiceIdAlias());
        assertEquals("read", detail.getAction());
        assertEquals("hrn:here:cda:us-east-1:my:dataset", detail.getResource());
        assertEquals(Arrays.asList("Policy1", "Policy2"), detail.getForwardPolicyNames());
        assertEquals(Arrays.asList("subresource1", "subresource2"), detail.getAllowedSubresources());
    }

    private <T> T parse(String json, Class<T> type) {
        return serializer.jsonToPojo(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), type);
    }
}
