package com.fpolizzi.smartlead.repository;

import com.fpolizzi.smartlead.dto.LeadFilter;
import com.fpolizzi.smartlead.entity.Ticket;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalTime;
import java.util.Locale;

/** Builds the JPA query for the lead list filters. */
public final class TicketSpecifications {

    private TicketSpecifications() {
    }

    public static Specification<Ticket> from(LeadFilter filter) {
        return Specification.allOf(
                text(filter.searchString()),
                (root, query, cb) -> filter.leadType() == null ? null : cb.equal(root.get("leadType"), filter.leadType()),
                (root, query, cb) -> filter.priority() == null ? null : cb.equal(root.get("priority"), filter.priority()),
                (root, query, cb) -> filter.category() == null ? null : cb.equal(root.get("category"), filter.category()),
                // createdTo is inclusive: the whole day is included.
                (root, query, cb) -> filter.createdFrom() == null ? null
                        : cb.greaterThanOrEqualTo(root.get("createdAt"), filter.createdFrom().atStartOfDay()),
                (root, query, cb) -> filter.createdTo() == null ? null
                        : cb.lessThan(root.get("createdAt"), filter.createdTo().plusDays(1).atTime(LocalTime.MIN)));
    }

    /** Case-insensitive "contains" match on title, summary and the sender's email. */
    private static Specification<Ticket> text(String q) {
        return (root, query, cb) -> {
            if (q == null) {
                return null;
            }
            String pattern = "%" + escapeLike(q.toLowerCase(Locale.ROOT)) + "%";
            Predicate title = cb.like(cb.lower(root.get("title")), pattern, '\\');
            Predicate summary = cb.like(cb.lower(root.get("summary")), pattern, '\\');
            Predicate sender = cb.like(cb.lower(root.get("comment").get("senderEmail")), pattern, '\\');
            return cb.or(title, summary, sender);
        };
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
