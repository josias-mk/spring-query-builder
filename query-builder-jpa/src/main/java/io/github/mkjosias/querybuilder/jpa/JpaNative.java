package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.condition.Native;
import java.util.Objects;
import org.springframework.data.jpa.domain.Specification;

public record JpaNative<T>(Specification<T> specification) implements Native<T> {

    public JpaNative {
        Objects.requireNonNull(specification, "specification");
    }
}
