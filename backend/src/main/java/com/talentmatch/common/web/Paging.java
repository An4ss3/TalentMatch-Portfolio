package com.talentmatch.common.web;

import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.talentmatch.common.exception.BadRequestException;

/** Builds a Pageable from page/size/sort query parameters, with a whitelist of sortable fields. */
public final class Paging {

    public static final int MAX_SIZE = 50;

    private Paging() {
    }

    /**
     * @param sort     "field" or "field,asc|desc"; null for the default order
     * @param sortable public sort name -> entity property path
     */
    public static Pageable of(int page, int size, String sort, Map<String, String> sortable, Sort defaultSort) {
        if (page < 0) {
            throw new BadRequestException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_SIZE);
        }
        Sort order = defaultSort;
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            String property = sortable.get(parts[0].trim());
            if (property == null) {
                throw new BadRequestException("Unsupported sort field '" + parts[0].trim() + "'. Allowed: " + sortable.keySet());
            }
            Sort.Direction direction = Sort.Direction.ASC;
            if (parts.length > 1) {
                direction = Sort.Direction.fromOptionalString(parts[1].trim())
                    .orElseThrow(() -> new BadRequestException("Sort direction must be asc or desc"));
            }
            order = Sort.by(direction, property);
        }
        return PageRequest.of(page, size, order.and(Sort.by("id")));
    }
}