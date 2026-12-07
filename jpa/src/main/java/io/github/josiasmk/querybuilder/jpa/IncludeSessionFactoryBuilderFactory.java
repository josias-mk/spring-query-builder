package io.github.josiasmk.querybuilder.jpa;

import org.hibernate.SessionFactory;
import org.hibernate.boot.SessionFactoryBuilder;
import org.hibernate.boot.spi.AbstractDelegatingSessionFactoryBuilderImplementor;
import org.hibernate.boot.spi.MetadataImplementor;
import org.hibernate.boot.spi.SessionFactoryBuilderFactory;
import org.hibernate.boot.spi.SessionFactoryBuilderImplementor;
import org.hibernate.engine.spi.SessionFactoryImplementor;

public final class IncludeSessionFactoryBuilderFactory implements SessionFactoryBuilderFactory {

    @Override
    public SessionFactoryBuilder getSessionFactoryBuilder(MetadataImplementor metadata, SessionFactoryBuilderImplementor defaultBuilder) {
        return new Builder(defaultBuilder);
    }

    private static final class Builder extends AbstractDelegatingSessionFactoryBuilderImplementor<SessionFactoryBuilderImplementor> {

        Builder(SessionFactoryBuilderImplementor delegate) {
            super(delegate);
        }

        @Override
        public SessionFactoryBuilderImplementor getThis() {
            return this;
        }

        @Override
        public SessionFactory build() {
            return new IncludeSessionFactory((SessionFactoryImplementor) super.build());
        }
    }
}
