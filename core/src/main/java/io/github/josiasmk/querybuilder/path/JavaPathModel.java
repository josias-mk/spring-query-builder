package io.github.josiasmk.querybuilder.path;

import io.github.josiasmk.querybuilder.filter.PropertyPaths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.core.PropertyPath;

public final class JavaPathModel implements PathModel {

    @FunctionalInterface
    public interface SegmentKinds {

        SegmentKinds JAVA_TYPES = JavaPathModel::javaKind;

        Kind kindOf(PropertyPath segment);
    }

    private static final Set<Class<?>> ONE_VALUE_ARRAYS = Set.of(byte[].class, char[].class, Byte[].class, Character[].class);

    private final Class<?> type;
    private final SegmentKinds kinds;

    public JavaPathModel(Class<?> type, SegmentKinds kinds) {
        this.type = Objects.requireNonNull(type, "type");
        this.kinds = Objects.requireNonNull(kinds, "kinds");
    }

    public JavaPathModel(Class<?> type) {
        this(type, SegmentKinds.JAVA_TYPES);
    }

    @Override
    public Class<?> type() {
        return type;
    }

    @Override
    public ResolvedPath resolve(String dotPath) {
        PropertyPath path = PropertyPaths.resolve(type, dotPath);
        List<Segment> segments = new ArrayList<>();
        for (PropertyPath segment : path) {
            Kind kind = kinds.kindOf(segment);
            Class<?> valueType = kind == Kind.VALUE ? segment.getTypeInformation().getType() : segment.getType();
            segments.add(new Segment(segment.getSegment(), kind, valueType));
        }
        return new ResolvedPath(path.toDotPath(), segments);
    }

    @Override
    public PathModel at(ResolvedPath relation) {
        return new JavaPathModel(relation.valueType(), kinds);
    }

    public static Kind javaKind(PropertyPath segment) {
        Class<?> raw = segment.getTypeInformation().getType();
        if (ONE_VALUE_ARRAYS.contains(raw)) {
            return Kind.VALUE;
        }
        if (segment.isCollection() || segment.getTypeInformation().isMap()) {
            return PropertyPaths.isBasicType(segment.getType()) ? Kind.ELEMENTS : Kind.MANY;
        }
        return PropertyPaths.isBasicType(raw) ? Kind.VALUE : Kind.ONE;
    }
}
