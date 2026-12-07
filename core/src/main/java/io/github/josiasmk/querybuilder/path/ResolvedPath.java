package io.github.josiasmk.querybuilder.path;

import java.util.List;

public record ResolvedPath(String dotPath, List<Segment> segments) {

    public ResolvedPath {
        segments = List.copyOf(segments);
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("a path has at least one segment: " + dotPath);
        }
    }

    public Segment leaf() {
        return segments.get(segments.size() - 1);
    }

    public boolean crossesAList() {
        return segments.stream().anyMatch(segment -> segment.kind().isList());
    }

    public boolean relationBeforeLeaf() {
        return segments.subList(0, segments.size() - 1).stream().anyMatch(segment -> segment.kind().isRelation());
    }

    public Class<?> valueType() {
        return leaf().valueType();
    }
}
