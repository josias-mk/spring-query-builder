package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.condition.Native;
import java.util.Objects;
import org.springframework.data.jpa.domain.Specification;

public record JpaNative<T>(Specification<T> specification) implements Native<T> {

    public JpaNative {
        Objects.requireNonNull(specification, "specification");
    }
}
