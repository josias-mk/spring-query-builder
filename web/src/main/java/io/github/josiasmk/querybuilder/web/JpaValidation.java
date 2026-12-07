package io.github.josiasmk.querybuilder.web;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import io.github.josiasmk.querybuilder.jpa.JpaPathModel;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.ApplicationContext;

final class JpaValidation {

    private JpaValidation() {}

    static QueryDeclaration<?, ?> validate(QueryDeclaration<?, ?> declaration, ApplicationContext context) {
        if (!(declaration.paths() instanceof JpaPathModel<?>)) {
            return declaration;
        }
        EntityManagerFactory factory = context.getBeanProvider(EntityManagerFactory.class).getIfUnique();
        return factory == null ? declaration : Jpa.validate(declaration, factory.getMetamodel());
    }
}
