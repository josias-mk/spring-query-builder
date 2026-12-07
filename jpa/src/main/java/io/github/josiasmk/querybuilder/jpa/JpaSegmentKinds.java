package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.path.JavaPathModel;
import io.github.josiasmk.querybuilder.path.Kind;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import java.beans.Introspector;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.core.PropertyPath;

final class JpaSegmentKinds implements JavaPathModel.SegmentKinds {

    static final JpaSegmentKinds INSTANCE = new JpaSegmentKinds();

    private static final Set<String> HIBERNATE_ONE = Set.of("org.hibernate.annotations.Any");
    private static final Set<String> HIBERNATE_MANY = Set.of("org.hibernate.annotations.ManyToAny");

    private JpaSegmentKinds() {}

    @Override
    public Kind kindOf(PropertyPath segment) {
        List<AnnotatedElement> members = members(segment);
        if (has(members, OneToMany.class) || has(members, ManyToMany.class) || hasNamed(members, HIBERNATE_MANY)) {
            return Kind.MANY;
        }
        if (has(members, ElementCollection.class)) {
            return Kind.ELEMENTS;
        }
        if (has(members, ManyToOne.class) || has(members, OneToOne.class) || hasNamed(members, HIBERNATE_ONE)) {
            return Kind.ONE;
        }
        Class<?> type = segment.getTypeInformation().getType();
        if (has(members, Embedded.class) || has(members, EmbeddedId.class) || type.isAnnotationPresent(Embeddable.class)) {
            return Kind.EMBEDDED;
        }
        return type.isAnnotationPresent(Entity.class) ? Kind.ONE : Kind.VALUE;
    }

    private static boolean has(List<AnnotatedElement> members, Class<? extends Annotation> annotation) {
        return members.stream().anyMatch(member -> member.isAnnotationPresent(annotation));
    }

    private static boolean hasNamed(List<AnnotatedElement> members, Set<String> names) {
        return members.stream().flatMap(member -> List.of(member.getAnnotations()).stream())
                .anyMatch(annotation -> names.contains(annotation.annotationType().getName()));
    }

    private static List<AnnotatedElement> members(PropertyPath segment) {
        List<AnnotatedElement> found = new ArrayList<>();
        String name = segment.getSegment();
        for (Class<?> owner = segment.getOwningType().getType(); owner != null && owner != Object.class;
                owner = owner.getSuperclass()) {
            try {
                found.add(owner.getDeclaredField(name));
            } catch (NoSuchFieldException ignored) {
            }
            for (Method method : owner.getDeclaredMethods()) {
                String methodName = method.getName();
                boolean getter = methodName.startsWith("get") || methodName.startsWith("is");
                if (getter && method.getParameterCount() == 0
                        && Introspector.decapitalize(methodName.substring(methodName.startsWith("get") ? 3 : 2)).equals(name)) {
                    found.add(method);
                }
            }
        }
        return found;
    }
}
