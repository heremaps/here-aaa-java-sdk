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

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * An RFC 9396 authorization detail returned with an access token.
 * Unlike {@link AuthorizationDetailRequest}, returned policy names are a list,
 * not a boolean flag.
 */
public class AuthorizationDetailResponse {
    private final String type;

    @JsonProperty("service_id")
    @JsonAlias("serviceId")
    private final String serviceId;

    @JsonProperty("service_id_alias")
    @JsonAlias("serviceIdAlias")
    private final String serviceIdAlias;

    private final String action;
    private final String resource;

    @JsonProperty("forward_policy_names")
    @JsonAlias("forwardPolicyNames")
    private final List<String> forwardPolicyNames;

    @JsonProperty("allowed_subresources")
    @JsonAlias("allowedSubresources")
    private final List<String> allowedSubresources;

    public AuthorizationDetailResponse() {
        this(null, null, null, null, null, null, null);
    }

    /**
     * Construct an authorization detail returned by the token endpoint.
     *
     * @param type authorization type: {@code decision}, {@code authorization}, or {@code external}
     * @param serviceId HERE service identifier, if applicable
     * @param serviceIdAlias case-sensitive alias identifying the same service, if defined
     * @param action authorized action, if applicable
     * @param resource resource identifier, if applicable
     * @param forwardPolicyNames policy names included in the token, or null if absent
     * @param allowedSubresources allowed subresources, or null if absent
     */
    public AuthorizationDetailResponse(String type, String serviceId, String serviceIdAlias,
                                       String action, String resource, List<String> forwardPolicyNames,
                                       List<String> allowedSubresources) {
        this.type = type;
        this.serviceId = serviceId;
        this.serviceIdAlias = serviceIdAlias;
        this.action = action;
        this.resource = resource;
        this.forwardPolicyNames = forwardPolicyNames;
        this.allowedSubresources = allowedSubresources;
    }

    /**
     * @return the authorization type
     */
    public String getType() {
        return type;
    }

    /**
     * @return the HERE service identifier, or null if absent
     */
    public String getServiceId() {
        return serviceId;
    }

    /**
     * @return the case-sensitive alias of the HERE service, or null if absent
     */
    public String getServiceIdAlias() {
        return serviceIdAlias;
    }

    /**
     * @return the authorized action, or null if absent
     */
    public String getAction() {
        return action;
    }

    /**
     * @return the resource identifier, or null if absent
     */
    public String getResource() {
        return resource;
    }

    /**
     * @return the policy names included in the token, or null if absent
     */
    public List<String> getForwardPolicyNames() {
        return forwardPolicyNames;
    }

    /**
     * @return the allowed subresources, or null if absent
     */
    public List<String> getAllowedSubresources() {
        return allowedSubresources;
    }
}
