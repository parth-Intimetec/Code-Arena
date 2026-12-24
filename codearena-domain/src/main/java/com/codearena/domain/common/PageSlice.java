package com.codearena.domain.common;

import java.util.List;

public record PageSlice<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

    public PageSlice {
        items = List.copyOf(items);
    }
}
