package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.include.Include;
import jakarta.persistence.criteria.CriteriaQuery;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.hibernate.FlushMode;
import org.hibernate.Hibernate;
import org.hibernate.engine.spi.SessionImplementor;
import org.hibernate.query.SelectionQuery;
import org.springframework.util.ClassUtils;

final class IncludeLoading {

    private static final int OWNERS_PER_QUERY = 500;
    private static final ThreadLocal<Note> PENDING = new ThreadLocal<>();

    private IncludeLoading() {}

    static void arm(CriteriaQuery<?> criteria, Class<?> type, List<? extends Include<?>> includes) {
        List<String[]> paths = includes.stream()
                .filter(Include::list)
                .map(include -> include.path().split("\\."))
                .toList();
        if (paths.isEmpty()) {
            PENDING.remove();
        } else {
            PENDING.set(new Note(criteria, type, paths));
        }
    }

    static <T, Q extends SelectionQuery<T>> Q attach(CriteriaQuery<T> criteria, Q query, SessionImplementor session) {
        Note note = PENDING.get();
        if (note == null || note.criteria() != criteria) {
            return query;
        }
        PENDING.remove();
        query.setResultListTransformer(rows -> {
            load(session, note, rows);
            return rows;
        });
        return streaming(query, session, note);
    }

    @SuppressWarnings("unchecked")
    private static <Q> Q streaming(Q query, SessionImplementor session, Note note) {
        Object proxy = Proxy.newProxyInstance(query.getClass().getClassLoader(), ClassUtils.getAllInterfaces(query), (self, method, args) -> {
            Object result;
            try {
                result = method.invoke(query, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
            if (result == query) {
                return self;
            }
            if (result instanceof Stream<?> stream && (method.getName().equals("getResultStream") || method.getName().equals("stream"))) {
                return chunked(stream, session, note);
            }
            return result;
        });
        return (Q) proxy;
    }

    private static <T> Stream<T> chunked(Stream<T> source, SessionImplementor session, Note note) {
        Iterator<T> iterator = source.iterator();
        Spliterator<T> spliterator = new Spliterators.AbstractSpliterator<>(Long.MAX_VALUE, Spliterator.ORDERED) {
            private final Deque<T> ready = new ArrayDeque<>();

            @Override
            public boolean tryAdvance(Consumer<? super T> action) {
                if (ready.isEmpty()) {
                    List<T> chunk = new ArrayList<>();
                    while (chunk.size() < OWNERS_PER_QUERY && iterator.hasNext()) {
                        chunk.add(iterator.next());
                    }
                    if (chunk.isEmpty()) {
                        return false;
                    }
                    load(session, note, chunk);
                    ready.addAll(chunk);
                }
                action.accept(ready.poll());
                return true;
            }
        };
        return StreamSupport.stream(spliterator, false).onClose(source::close);
    }

    private record Note(CriteriaQuery<?> criteria, Class<?> type, List<String[]> paths) {}

    @SuppressWarnings("unchecked")
    private static void load(SessionImplementor session, Note note, List<?> rows) {
        List<Object> owners = rows.stream()
                .filter(row -> note.type().isInstance(row) && Hibernate.isInitialized(row))
                .map(Object.class::cast)
                .toList();
        for (String[] path : note.paths()) {
            List<Object> missing = owners.stream().filter(owner -> !complete(session, owner, path, 0)).toList();
            if (missing.isEmpty()) {
                continue;
            }
            StringBuilder hql = new StringBuilder("select distinct o from ").append(note.type().getName()).append(" o");
            String parent = "o";
            for (int position = 0; position < path.length; position++) {
                String alias = "j" + position;
                hql.append(" left join fetch ").append(parent).append('.').append(path[position]).append(' ').append(alias);
                parent = alias;
            }
            hql.append(" where o in :owners");
            for (int from = 0; from < missing.size(); from += OWNERS_PER_QUERY) {
                session.createSelectionQuery(hql.toString(), (Class<Object>) note.type())
                        .setParameterList("owners", missing.subList(from, Math.min(from + OWNERS_PER_QUERY, missing.size())))
                        .setHibernateFlushMode(FlushMode.MANUAL)
                        .getResultList();
            }
        }
    }

    private static boolean complete(SessionImplementor session, Object owner, String[] path, int position) {
        Object entity = Hibernate.unproxy(owner);
        Object value = session.getFactory()
                .getMappingMetamodel()
                .getEntityDescriptor(Hibernate.getClass(entity))
                .getPropertyValue(entity, path[position]);
        if (value == null) {
            return true;
        }
        if (!Hibernate.isInitialized(value)) {
            return false;
        }
        if (position + 1 == path.length) {
            return true;
        }
        if (value instanceof Collection<?> elements) {
            return elements.stream().allMatch(element -> complete(session, element, path, position + 1));
        }
        if (value instanceof Map<?, ?> elements) {
            return elements.values().stream().allMatch(element -> complete(session, element, path, position + 1));
        }
        return complete(session, value, path, position + 1);
    }
}
