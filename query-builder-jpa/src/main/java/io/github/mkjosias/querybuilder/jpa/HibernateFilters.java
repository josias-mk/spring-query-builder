package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.hibernate.Session;
import org.hibernate.UnknownFilterException;
import org.hibernate.engine.spi.FilterDefinition;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.engine.spi.SessionImplementor;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

final class HibernateFilters {

    private HibernateFilters() {}

    static void enable(HibernateFilterRequest<?> request) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("a Hibernate filter needs a transaction: annotate the method with @Transactional");
        }
        Session session = sessionOfTheTransaction(request);
        SessionImplementor actual = session.unwrap(SessionImplementor.class);
        if (request.enabledOn() == actual) {
            return;
        }
        String hibernateName = request.hibernateName();
        FilterDefinition definition = factoryOf(session).getFilterDefinition(hibernateName);
        Set<String> parameters = definition.getParameterNames();
        if (parameters.size() != 1) {
            throw new IllegalStateException("filter " + request.name() + ": the Hibernate filter " + hibernateName
                    + " must have exactly one parameter, it has " + parameters.size());
        }
        if (session.getEnabledFilter(hibernateName) != null) {
            throw new IllegalStateException("filter " + request.name() + ": the Hibernate filter " + hibernateName
                    + " is already enabled, the URL cannot change it");
        }
        String parameter = parameters.iterator().next();
        Class<?> type = definition.getParameterJdbcMapping(parameter).getJavaTypeDescriptor().getJavaTypeClass();
        Object value = value(request, type);
        session.enableFilter(hibernateName).setParameter(parameter, value);
        request.enabledOn(actual);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                request.enabledOn(null);
                if (actual.isOpen()) {
                    actual.disableFilter(hibernateName);
                }
            }
        });
    }

    private static Session sessionOfTheTransaction(HibernateFilterRequest<?> request) {
        List<Session> sessions = new ArrayList<>();
        for (Object resource : TransactionSynchronizationManager.getResourceMap().values()) {
            if (resource instanceof EntityManagerHolder holder) {
                sessions.add(holder.getEntityManager().unwrap(Session.class));
            }
        }
        if (sessions.isEmpty()) {
            throw new IllegalStateException("a Hibernate filter needs the EntityManager of the transaction: "
                    + "the transaction must be a JpaTransactionManager transaction");
        }
        if (sessions.size() == 1) {
            return sessions.get(0);
        }
        List<Session> defining = sessions.stream().filter(session -> defines(session, request.hibernateName())).toList();
        if (defining.size() != 1) {
            throw new IllegalStateException("filter " + request.name() + ": " + defining.size()
                    + " EntityManagers of the transaction define the Hibernate filter " + request.hibernateName()
                    + ", exactly one is needed");
        }
        return defining.get(0);
    }

    private static boolean defines(Session session, String hibernateName) {
        try {
            return factoryOf(session).getFilterDefinition(hibernateName) != null;
        } catch (UnknownFilterException e) {
            return false;
        }
    }

    private static SessionFactoryImplementor factoryOf(Session session) {
        return session.getSessionFactory().unwrap(SessionFactoryImplementor.class);
    }

    private static Object value(HibernateFilterRequest<?> request, Class<?> type) {
        try {
            return request.conversion().convert(request.raw(), type);
        } catch (IllegalArgumentException e) {
            throw new InvalidFilterValueException(request.name(), e.getMessage());
        }
    }
}
