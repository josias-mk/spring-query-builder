package io.github.josiasmk.querybuilder.jpa;

import jakarta.persistence.criteria.CriteriaQuery;
import org.hibernate.engine.spi.SessionDelegatorBaseImpl;
import org.hibernate.engine.spi.SessionImplementor;
import org.hibernate.query.SelectionQuery;
import org.hibernate.query.spi.QueryImplementor;

final class IncludeSession extends SessionDelegatorBaseImpl {

    IncludeSession(SessionImplementor delegate) {
        super(delegate);
    }

    @Override
    public <T> QueryImplementor<T> createQuery(CriteriaQuery<T> criteria) {
        return IncludeLoading.attach(criteria, super.createQuery(criteria), this);
    }

    @Override
    public <R> SelectionQuery<R> createSelectionQuery(CriteriaQuery<R> criteria) {
        return IncludeLoading.attach(criteria, super.createSelectionQuery(criteria), this);
    }
}
