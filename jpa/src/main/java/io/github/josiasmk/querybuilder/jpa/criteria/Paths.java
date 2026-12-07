package io.github.josiasmk.querybuilder.jpa.criteria;

import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.metamodel.PluralAttribute;
import jakarta.persistence.metamodel.SingularAttribute;
import jakarta.persistence.metamodel.Type;

final class Paths {

    private Paths() {}

    static Path<?> resolve(From<?, ?> root, String dotPath) {
        String[] segments = dotPath.split("\\.");
        From<?, ?> from = root;
        for (int i = 0; i < segments.length - 1; i++) {
            from = join(from, segments[i]);
        }
        return from.get(segments[segments.length - 1]);
    }

    static Path<?> resolveElements(From<?, ?> root, String dotPath) {
        From<?, ?> from = root;
        for (String segment : dotPath.split("\\.")) {
            from = join(from, segment);
        }
        return from;
    }

    static boolean endsOnValues(Root<?> root, String dotPath) {
        String[] segments = dotPath.split("\\.");
        ManagedType<?> type = root.getModel();
        for (int i = 0; i < segments.length - 1; i++) {
            Attribute<?, ?> attribute = type.getAttribute(segments[i]);
            type = attribute instanceof PluralAttribute<?, ?, ?> plural
                    ? (ManagedType<?>) plural.getElementType()
                    : (ManagedType<?>) ((SingularAttribute<?, ?>) attribute).getType();
        }
        Attribute<?, ?> last = type.getAttribute(segments[segments.length - 1]);
        return last instanceof PluralAttribute<?, ?, ?> plural
                && plural.getElementType().getPersistenceType() == Type.PersistenceType.BASIC;
    }

    static boolean crossesAList(Root<?> root, String dotPath) {
        String[] segments = dotPath.split("\\.");
        ManagedType<?> type = root.getModel();
        for (int i = 0; i < segments.length - 1; i++) {
            Attribute<?, ?> attribute = type.getAttribute(segments[i]);
            if (attribute.isCollection()) {
                return true;
            }
            type = (ManagedType<?>) ((SingularAttribute<?, ?>) attribute).getType();
        }
        return false;
    }

    static String listOf(Root<?> root, String dotPath, boolean emptiness) {
        String[] segments = dotPath.split("\\.");
        ManagedType<?> type = root.getModel();
        for (int i = 0; i < segments.length - 1; i++) {
            Attribute<?, ?> attribute = type.getAttribute(segments[i]);
            if (attribute.isCollection()) {
                return String.join(".", java.util.Arrays.copyOfRange(segments, 0, i + 1));
            }
            type = (ManagedType<?>) ((SingularAttribute<?, ?>) attribute).getType();
        }
        return !emptiness && endsOnValues(root, dotPath) ? dotPath : null;
    }

    static Path<?> resolveRow(From<?, ?> correlated, String dotPath, boolean onElements) {
        String[] segments = dotPath.split("\\.");
        int joined = onElements ? segments.length : segments.length - 1;
        From<?, ?> from = correlated;
        boolean throughList = false;
        for (int i = 0; i < joined; i++) {
            Join<?, ?> join = join(from, segments[i], throughList ? JoinType.LEFT : JoinType.INNER);
            throughList = throughList || join.getAttribute().isCollection();
            from = join;
        }
        return onElements ? from : from.get(segments[segments.length - 1]);
    }

    private static From<?, ?> join(From<?, ?> from, String attribute) {
        return join(from, attribute, JoinType.LEFT);
    }

    private static Join<?, ?> join(From<?, ?> from, String attribute, JoinType type) {
        for (Join<?, ?> existing : from.getJoins()) {
            if (existing.getAttribute().getName().equals(attribute)) {
                return existing;
            }
        }
        return from.join(attribute, type);
    }
}
