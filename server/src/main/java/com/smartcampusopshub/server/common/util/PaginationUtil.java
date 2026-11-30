package com.smartcampusopshub.server.common.util;

import com.smartcampusopshub.server.common.exception.BadRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PaginationUtil {

    public static final int MAX_PAGE_SIZE = 100;

    private PaginationUtil() {
    }

    public static Pageable createPageRequest(int page, int size) {
        validate(page, size);
        return PageRequest.of(page, size);
    }

    public static Pageable createPageRequest(int page, int size, Sort sort) {
        validate(page, size);
        return PageRequest.of(page, size, sort);
    }

    public static void validate(int page, int size) {
        if (page < 0) {
            throw new BadRequestException("Page index must not be negative");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }
}
