package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.exception.InvalidRequestException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.function.Function;

final class PageQueries {
    private static final Sort ID_ASC = Sort.by(Sort.Direction.ASC, "id");

    private PageQueries() {}

    static <T> Page<T> fetch(int page, int size, Function<Pageable, Page<T>> query) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidRequestException("Page must be nonnegative and size must be between 1 and 100");
        }
        PageRequest requested = PageRequest.of(page, size, ID_ASC);
        if (requested.getOffset() > Integer.MAX_VALUE) {
            // JPA cannot represent larger offsets. Count through the same filtered query.
            long total = query.apply(PageRequest.of(0, 1, ID_ASC)).getTotalElements();
            if (requested.getOffset() >= total) {
                return new PageImpl<>(List.of(), requested, total);
            }
        }
        return query.apply(requested);
    }
}
