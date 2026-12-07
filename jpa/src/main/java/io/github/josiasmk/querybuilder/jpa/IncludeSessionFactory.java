package io.github.josiasmk.querybuilder.jpa;

import jakarta.persistence.SynchronizationType;
import java.util.Map;
import org.hibernate.Session;
import org.hibernate.engine.creation.spi.SessionBuilderImplementor;
import org.hibernate.engine.spi.AbstractDelegatingSessionBuilderImplementor;
import org.hibernate.engine.spi.SessionFactoryDelegatingImpl;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.engine.spi.SessionImplementor;

final class IncludeSessionFactory extends SessionFactoryDelegatingImpl {

    IncludeSessionFactory(SessionFactoryImplementor delegate) {
        super(delegate);
    }

    private static Session wrap(Session session) {
        return new IncludeSession((SessionImplementor) session);
    }

    @Override
    public Session createEntityManager() {
        return wrap(super.createEntityManager());
    }

    @Override
    public Session createEntityManager(Map map) {
        return wrap(super.createEntityManager(map));
    }

    @Override
    public Session createEntityManager(SynchronizationType synchronizationType) {
        return wrap(super.createEntityManager(synchronizationType));
    }

    @Override
    public Session createEntityManager(SynchronizationType synchronizationType, Map map) {
        return wrap(super.createEntityManager(synchronizationType, map));
    }

    @Override
    public SessionImplementor openSession() {
        return new IncludeSession(super.openSession());
    }

    @Override
    public SessionBuilderImplementor withOptions() {
        return new AbstractDelegatingSessionBuilderImplementor(super.withOptions()) {
            @Override
            public SessionImplementor openSession() {
                return new IncludeSession(super.openSession());
            }
        };
    }
}
