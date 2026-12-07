package io.github.josiasmk.querybuilder.jpa;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Id;
import java.beans.Introspector;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

final class PrimaryKey {

    private PrimaryKey() {}

    static List<String> attributes(Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (isKey(field)) {
                    names.add(field.getName());
                }
            }
            for (Method method : current.getDeclaredMethods()) {
                if (isKey(method) && method.getParameterCount() == 0) {
                    names.add(property(method.getName()));
                }
            }
        }
        return List.copyOf(names);
    }

    private static boolean isKey(AnnotatedElement element) {
        return element.isAnnotationPresent(Id.class) || element.isAnnotationPresent(EmbeddedId.class);
    }

    private static String property(String getter) {
        if (getter.startsWith("get") && getter.length() > 3) {
            return Introspector.decapitalize(getter.substring(3));
        }
        if (getter.startsWith("is") && getter.length() > 2) {
            return Introspector.decapitalize(getter.substring(2));
        }
        return getter;
    }
}
