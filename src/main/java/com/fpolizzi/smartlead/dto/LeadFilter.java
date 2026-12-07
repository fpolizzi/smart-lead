package com.fpolizzi.smartlead.dto;

import com.fpolizzi.smartlead.entity.enums.Category;
import com.fpolizzi.smartlead.entity.enums.LeadType;
import com.fpolizzi.smartlead.entity.enums.Priority;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Optional filters for the lead list. Every field is nullable; a null field does not restrict the result.
 * The text is trimmed and capped, and blank text is treated as absent.
 */
public record LeadFilter(
        String searchString,
        LeadType leadType,
        Priority priority,
        Category category,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo) {

    public static final int MAX_QUERY_LENGTH = 100;

    public LeadFilter {
        searchString = normalize(searchString);
    }

    public static LeadFilter empty() {
        return new LeadFilter(null, null, null, null, null, null);
    }

    public boolean isEmpty() {
        return searchString == null && leadType == null && priority == null && category == null
                && createdFrom == null && createdTo == null;
    }

    /** The active filters as request parameters, so links can keep them. Inactive filters are left out. */
    public Map<String, Object> toParams() {
        Map<String, Object> params = new LinkedHashMap<>();
        if (searchString != null) params.put("searchString", searchString);
        if (leadType != null) params.put("leadType", leadType);
        if (priority != null) params.put("priority", priority);
        if (category != null) params.put("category", category);
        if (createdFrom != null) params.put("createdFrom", createdFrom);
        if (createdTo != null) params.put("createdTo", createdTo);
        return params;
    }

    private static String normalize(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > MAX_QUERY_LENGTH ? trimmed.substring(0, MAX_QUERY_LENGTH) : trimmed;
    }
}
