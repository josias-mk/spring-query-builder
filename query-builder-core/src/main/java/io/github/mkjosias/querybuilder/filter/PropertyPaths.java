package io.github.mkjosias.querybuilder.filter;

import org.springframework.data.core.PropertyPath;

public final class PropertyPaths {

    private PropertyPaths() {}

    public static PropertyPath resolve(Class<?> type, String text) {
        return PropertyPath.from(text, type);
    }

    public static boolean crossesAList(PropertyPath path) {
        return path.stream().anyMatch(PropertyPath::isCollection);
    }
}
