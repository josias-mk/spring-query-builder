package io.github.mkjosias.querybuilder.filter;

import java.time.temporal.Temporal;
import java.util.Date;
import java.util.UUID;
import org.springframework.data.core.PropertyPath;
import org.springframework.util.ClassUtils;

public final class PropertyPaths {

    private PropertyPaths() {}

    public static PropertyPath resolve(Class<?> type, String text) {
        return PropertyPath.from(text, type);
    }

    public static boolean crossesAList(PropertyPath path) {
        return path.stream().anyMatch(PropertyPath::isCollection);
    }

    public static boolean isBasic(PropertyPath path) {
        if (byte[].class.equals(path.getTypeInformation().getType())) {
            return true;
        }
        if (path.isCollection()) {
            return false;
        }
        return isBasicType(path.getLeafType());
    }

    public static boolean isBasicType(Class<?> leaf) {
        Class<?> type = ClassUtils.resolvePrimitiveIfNecessary(leaf);
        return CharSequence.class.isAssignableFrom(type)
                || Number.class.isAssignableFrom(type)
                || Boolean.class.equals(type)
                || Character.class.equals(type)
                || Temporal.class.isAssignableFrom(type)
                || Date.class.isAssignableFrom(type)
                || UUID.class.equals(type)
                || type.isEnum();
    }
}
