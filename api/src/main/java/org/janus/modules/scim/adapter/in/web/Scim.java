package org.janus.modules.scim.adapter.in.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How the protocol calls things (RFC 7644).
 */
final class Scim {

    static final String JSON = "application/scim+json";
    static final String PATH = "/scim/v2";

    static final String LIST = "urn:ietf:params:scim:api:messages:2.0:ListResponse";
    static final String ERROR = "urn:ietf:params:scim:api:messages:2.0:Error";
    static final String SETTINGS = "urn:ietf:params:scim:schemas:core:2.0:ServiceProviderConfig";
    static final String RESOURCE_TYPE = "urn:ietf:params:scim:schemas:core:2.0:ResourceType";
    static final String SCHEMA = "urn:ietf:params:scim:schemas:core:2.0:Schema";

    static final String SCHEMAS = "schemas";

    private Scim() {
    }

    static Map<String, Object> list(long total, long startIndex, List<Map<String, Object>> resources) {
        Map<String, Object> list = new LinkedHashMap<>();
        list.put(SCHEMAS, List.of(LIST));
        list.put("totalResults", total);
        list.put("startIndex", startIndex);
        list.put("itemsPerPage", resources.size());
        list.put("Resources", resources);
        return list;
    }

    static Map<String, Object> meta(String type, String location) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("resourceType", type);
        meta.put("location", location);
        return meta;
    }
}
