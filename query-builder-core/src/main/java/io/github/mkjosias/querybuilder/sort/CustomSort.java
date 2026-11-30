package io.github.mkjosias.querybuilder.sort;

import org.springframework.data.domain.Sort;

public record CustomSort(String name, Object rule, Sort.Direction direction) {}
