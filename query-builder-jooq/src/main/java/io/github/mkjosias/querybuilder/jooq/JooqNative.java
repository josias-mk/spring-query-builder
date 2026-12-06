package io.github.mkjosias.querybuilder.jooq;

import io.github.mkjosias.querybuilder.condition.Native;
import java.util.Objects;
import org.jooq.Condition;

public record JooqNative<T>(Condition condition) implements Native<T> {

    public JooqNative {
        Objects.requireNonNull(condition, "condition");
    }
}
