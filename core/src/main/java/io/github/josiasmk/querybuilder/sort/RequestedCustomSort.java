package io.github.josiasmk.querybuilder.sort;

import org.springframework.data.domain.Sort;

public record RequestedCustomSort(Sort.Order order, int after) {}
