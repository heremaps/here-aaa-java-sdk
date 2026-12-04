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

import java.util.HashMap;
import java.util.Map;

/**
 * An RFC 9396 authorization detail requested when obtaining an access token.
 * Validation of supported types and required fields is performed by the server.
 */
public class AuthorizationDetailRequest {
    private String type;
    private String serviceId;
    private String action;
    private String resource;
    private Boolean forwardPolicyNames;

    /**
     * @return the authorization type
     */
    public String getType() {
        return type;
    }

    /**
     * Set the authorization type. With {@code decision}, every requested decision
     * must allow access or the token request fails with HTTP 403; the token is
     * restricted to those decisions. With {@code authorization}, only allowed
     * decisions are included, without restricting other access. With
     * {@code external}, the token is scoped to realm-level subscription entitlements.
     *
     * @param type {@code decision}, {@code authorization}, or {@code external}
     * @return this
     */
    public AuthorizationDetailRequest setType(String type) {
        this.type = type;
        return this;
    }

    /**
     * @return the HERE service identifier
     */
    public String getServiceId() {
        return serviceId;
    }

    /**
     * @param serviceId HERE service identifier, such as {@code data}; applicable
     *                  to {@code decision} and {@code authorization}
     * @return this
     */
    public AuthorizationDetailRequest setServiceId(String serviceId) {
        this.serviceId = serviceId;
        return this;
    }

    /**
     * @return the requested action
     */
    public String getAction() {
        return action;
    }

    /**
     * @param action action on the service, such as {@code read}; applicable
     *               to {@code decision} and {@code authorization}
     * @return this
     */
    public AuthorizationDetailRequest setAction(String action) {
        this.action = action;
        return this;
    }

    /**
     * @return the resource identifier
     */
    public String getResource() {
        return resource;
    }

    /**
     * @param resource resource identifier, if applicable to the decision
     * @return this
     */
    public AuthorizationDetailRequest setResource(String resource) {
        this.resource = resource;
        return this;
    }

    /**
     * @return whether policy names should be included, or null if not specified
     */
    public Boolean getForwardPolicyNames() {
        return forwardPolicyNames;
    }

    /**
     * @param forwardPolicyNames whether to include policy names in the token;
     *                           applicable to {@code decision} and {@code authorization}
     * @return this
     */
    public AuthorizationDetailRequest setForwardPolicyNames(Boolean forwardPolicyNames) {
        this.forwardPolicyNames = forwardPolicyNames;
        return this;
    }

    Map<String, Object> toFormValue() {
        Map<String, Object> value = new HashMap<>();
        value.put("type", type);
        value.put("service_id", serviceId);
        value.put("action", action);
        value.put("resource", resource);
        value.put("forward_policy_names", forwardPolicyNames);
        return value;
    }
}
