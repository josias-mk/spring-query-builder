package io.github.josiasmk.querybuilder.computed;

import io.github.josiasmk.querybuilder.filter.PropertyPaths;
import io.github.josiasmk.querybuilder.path.Kind;
import io.github.josiasmk.querybuilder.path.ResolvedPath;
import java.util.Locale;
import org.springframework.util.ClassUtils;

public record Aggregation(Function function, String path, boolean onColumn, Class<?> leaf) {

    public enum Function {
        COUNT,
        SUM,
        MIN,
        MAX,
        AVG,
        EXISTS
    }

    public static Aggregation check(Function function, ResolvedPath resolved) {
        String path = resolved.dotPath();
        String label = function.name().toLowerCase(Locale.ROOT);
        Class<?> leafType = ClassUtils.resolvePrimitiveIfNecessary(resolved.valueType());
        boolean column = resolved.leaf().kind() == Kind.VALUE;
        boolean elements = resolved.leaf().kind() == Kind.ELEMENTS && PropertyPaths.isBasicType(leafType);
        boolean onValues = function != Function.COUNT && function != Function.EXISTS;
        if (onValues && !column && !elements) {
            throw new IllegalArgumentException(label + " needs an attribute, not a relation: " + path);
        }
        if (column && resolved.segments().size() == 1) {
            throw new IllegalArgumentException(label + " needs a path through a relation: " + path);
        }
        if ((function == Function.SUM || function == Function.AVG) && !Number.class.isAssignableFrom(leafType)) {
            throw new IllegalArgumentException(label + " needs a number: " + path);
        }
        return new Aggregation(function, path, column, leafType);
    }

    public Class<?> resultType() {
        return switch (function) {
            case COUNT, EXISTS -> Long.class;
            case AVG -> Double.class;
            case SUM -> sumType();
            case MIN, MAX -> leaf;
        };
    }

    public Class<?> sumType() {
        if (Integer.class.equals(leaf) || Short.class.equals(leaf) || Byte.class.equals(leaf) || Long.class.equals(leaf)) {
            return Long.class;
        }
        if (Float.class.equals(leaf) || Double.class.equals(leaf)) {
            return Double.class;
        }
        return leaf;
    }
}
