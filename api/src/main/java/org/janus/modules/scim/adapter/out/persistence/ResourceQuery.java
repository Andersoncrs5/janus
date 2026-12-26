package org.janus.modules.scim.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.jdbc.RowMapper;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.util.List;
import java.util.Optional;

/**
 * Looks for resources in their view.
 */
@ApplicationScoped
@RequiredArgsConstructor
class ResourceQuery {

    private final JdbcExecutor jdbc;

    /**
     * @return nothing when the view does not have what the search is about
     */
    <T> Optional<Found<T>> find(ResourceSearch search, ResourceColumns resource, RowMapper<T> mapper) {
        Select select = new Select(resource.view());
        if (search.filter() != null) {
            SqlStatement condition = FilterSql.conditionOf(search.filter(), resource).orElse(null);
            if (condition == null) {
                return Optional.empty();
            }
            select.and(condition.sql(), condition.parameters().toArray());
        }
        if (search.sortBy() != null) {
            String order = FilterSql.orderOf(search.sortBy(), resource).orElse(null);
            if (order == null) {
                return Optional.empty();
            }
            select.orderBy(order + (search.descending() ? " DESC" : ""));
        } else if (search.descending()) {
            select.orderBy("created_at DESC");
        } else {
            select.orderBy("created_at");
        }
        long total = jdbc.count(select.toCount());
        List<T> items = search.count() == 0 || total < search.startIndex()
                ? List.of()
                : jdbc.list(select.orderBy("id").limit(search.count()).offset(search.startIndex() - 1).toSql(), mapper);
        return Optional.of(new Found<>(total, search.startIndex(), items));
    }
}
