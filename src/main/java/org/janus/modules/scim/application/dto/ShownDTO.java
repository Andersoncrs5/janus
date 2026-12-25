package org.janus.modules.scim.application.dto;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.janus.modules.scim.domain.resource.Projection;
import org.janus.modules.scim.domain.schema.ResourceSchema;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * What somebody wants to see of a resource, as it comes in the address (RFC 7644, section 3.9).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShownDTO {

    @RestQuery
    @Size(max = 2000)
    @Parameter(description = "Only these attributes, separated by commas, such as `userName,emails.value`")
    private @Nullable String attributes;

    @RestQuery
    @Size(max = 2000)
    @Parameter(description = "Everything but these attributes. Without `members`, a large group comes much faster")
    private @Nullable String excludedAttributes;

    /**
     * @return whether somebody said what they want to see
     */
    public boolean isChosen() {
        return attributes != null || excludedAttributes != null;
    }

    public Projection toProjection(ResourceSchema schema) {
        return Projection.of(attributes, excludedAttributes, schema);
    }
}
