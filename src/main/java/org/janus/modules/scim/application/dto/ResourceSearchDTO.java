package org.janus.modules.scim.application.dto;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.janus.modules.scim.domain.filter.Filter;
import org.janus.modules.scim.domain.filter.FilterParser;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.resource.ScimProblem;
import org.janus.modules.scim.domain.schema.AttributePath;
import org.janus.modules.scim.domain.schema.ResourceSchema;
import org.janus.modules.scim.domain.schema.Returned;
import org.janus.shared.domain.result.Result;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * What somebody looks for, as it comes in the address (RFC 7644, section 3.4.2).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResourceSearchDTO {

    private static final int DEFAULT_COUNT = 100;
    public static final int MAX_COUNT = 200;

    @RestQuery
    @Size(max = 4000)
    @Parameter(description = "Which ones, such as `userName eq \"ana@example.com\"`")
    private @Nullable String filter;

    @RestQuery
    @Size(max = 200)
    @Parameter(description = "The attribute that they are sorted by. Without it, the ones that came first are first")
    private @Nullable String sortBy;

    @RestQuery
    @Pattern(regexp = "ascending|descending", message = "must be ascending or descending")
    @Parameter(description = "`ascending`, which is the default, or `descending`")
    private @Nullable String sortOrder;

    @RestQuery
    @Parameter(description = "The first one to answer, where they count from one")
    private @Nullable Integer startIndex;

    @RestQuery
    @Parameter(description = "How many to answer, 200 at most. With 0 the answer only says how many there are")
    private @Nullable Integer count;

    public Result<ResourceSearch> toSearch(ResourceSchema schema) {
        Result<Filter> parsed = filter == null || filter.isBlank()
                ? Result.ok(null)
                : FilterParser.parse(filter, schema);
        return parsed.flatMap(found -> sortPath(schema).flatMap(path -> Result.ok(new ResourceSearch(
                found, path, "descending".equals(sortOrder), firstIndex(), size()))));
    }

    /**
     * The protocol wants the nearest number that makes sense, and not a refusal.
     */
    private long firstIndex() {
        return startIndex == null ? 1 : Math.max(startIndex, 1);
    }

    private int size() {
        return count == null ? DEFAULT_COUNT : Math.clamp(count, 0, MAX_COUNT);
    }

    private Result<AttributePath> sortPath(ResourceSchema schema) {
        if (sortBy == null || sortBy.isBlank()) {
            return Result.ok(null);
        }
        return schema.path(sortBy.strip())
                .filter(path -> path.target().returned() != Returned.NEVER)
                .flatMap(AttributePath::toValue)
                .map(Result::ok)
                .orElseGet(() -> ScimProblem.INVALID_PATH.because("Nothing can be sorted by '" + sortBy + "'"));
    }
}
