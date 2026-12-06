package io.github.mkjosias.querybuilder.web;

import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import io.github.mkjosias.querybuilder.jpa.JpaPathModel;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.ApplicationContext;

final class JpaValidation {

    private JpaValidation() {}

    static UrlQueryDeclaration<?> validate(UrlQueryDeclaration<?> declaration, ApplicationContext context) {
        if (!(declaration.paths() instanceof JpaPathModel<?>)) {
            return declaration;
        }
        EntityManagerFactory factory = context.getBeanProvider(EntityManagerFactory.class).getIfUnique();
        return factory == null ? declaration : Jpa.validate(declaration, factory.getMetamodel());
    }
}
