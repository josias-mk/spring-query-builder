package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.hibernate.Session;
import org.hibernate.engine.spi.FilterDefinition;
import org.hibernate.engine.spi.SessionFactoryImplementor;

final class HibernateFilters {

    private record Prepared(HibernateFilterRequest<?> request, String parameter, Object value) {}

    private HibernateFilters() {}

    static <R> R run(List<HibernateFilterRequest<?>> requests, EntityManager entityManager, Supplier<R> reading) {
        if (!entityManager.isJoinedToTransaction()) {
            throw new IllegalStateException("a Hibernate filter needs a transaction: annotate the method with @Transactional");
        }
        Session session = entityManager.unwrap(Session.class);
        List<Prepared> prepared = prepare(requests, session);
        List<Prepared> enabled = new ArrayList<>();
        try {
            for (Prepared filter : prepared) {
                session.enableFilter(filter.request().hibernateName()).setParameter(filter.parameter(), filter.value());
                filter.request().applied(true);
                enabled.add(filter);
            }
            return reading.get();
        } finally {
            for (Prepared filter : enabled) {
                session.disableFilter(filter.request().hibernateName());
                filter.request().applied(false);
            }
        }
    }

    private static List<Prepared> prepare(List<HibernateFilterRequest<?>> requests, Session session) {
        SessionFactoryImplementor factory = session.getSessionFactory().unwrap(SessionFactoryImplementor.class);
        Map<String, Prepared> prepared = new LinkedHashMap<>();
        for (HibernateFilterRequest<?> request : requests) {
            String hibernateName = request.hibernateName();
            FilterDefinition definition = factory.getFilterDefinition(hibernateName);
            Set<String> parameters = definition.getParameterNames();
            if (parameters.size() != 1) {
                throw new IllegalStateException("filter " + request.name() + ": the Hibernate filter " + hibernateName
                        + " must have exactly one parameter, it has " + parameters.size());
            }
            if (session.getEnabledFilter(hibernateName) != null || prepared.containsKey(hibernateName)) {
                throw new IllegalStateException("filter " + request.name() + ": the Hibernate filter " + hibernateName
                        + " is already enabled, the URL cannot change it");
            }
            String parameter = parameters.iterator().next();
            Class<?> type = definition.getParameterJdbcMapping(parameter).getJavaTypeDescriptor().getJavaTypeClass();
            prepared.put(hibernateName, new Prepared(request, parameter, value(request, type)));
        }
        return List.copyOf(prepared.values());
    }

    private static Object value(HibernateFilterRequest<?> request, Class<?> type) {
        try {
            return request.conversion().convert(request.raw(), type);
        } catch (IllegalArgumentException e) {
            throw new InvalidFilterValueException(request.name(), e.getMessage());
        }
    }
}
