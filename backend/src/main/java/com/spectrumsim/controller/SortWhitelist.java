package com.spectrumsim.controller;

import com.spectrumsim.exception.InvalidRequestException;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Only lets clients sort by a fixed set of fields.
 * Without this, {@code ?sort=anything} would either crash with a 500 (unknown field) or allow sorting by
 * fields that should stay private, such as {@code owner.passwordHash}.
 */
final class SortWhitelist {

    private SortWhitelist() {
    }

    static Pageable check(Pageable pageable, Set<String> allowedFields) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowedFields.contains(order.getProperty())) {
                throw new InvalidRequestException("Cannot sort by '" + order.getProperty() + "'. Allowed: "
                        + String.join(", ", allowedFields.stream().sorted().toList()));
            }
        }
        return pageable;
    }
}
