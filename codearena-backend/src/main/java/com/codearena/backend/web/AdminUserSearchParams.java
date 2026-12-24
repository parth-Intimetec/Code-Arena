package com.codearena.backend.web;

import com.codearena.contracts.identity.UserRole;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.identity.UserFilter;
import java.util.Optional;

record AdminUserSearchParams(String search, UserRole role, Integer page, Integer size) {

    UserFilter toFilter() {
        Optional<String> normalizedSearch =
                Optional.ofNullable(search).map(String::trim).filter(value -> !value.isEmpty());
        return new UserFilter(normalizedSearch, Optional.ofNullable(role));
    }

    PageRequest toPageRequest() {
        int safePage = page == null ? 0 : Math.max(0, page);
        int safeSize = size == null ? 50 : Math.min(100, Math.max(1, size));
        return new PageRequest(safePage, safeSize);
    }
}
