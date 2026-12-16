package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.DeclarationValidator;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.ListableBeanFactory;

public final class JpaDeclarationValidator implements DeclarationValidator {

    @Override
    public QueryDeclaration<?, ?> validate(QueryDeclaration<?, ?> declaration, ListableBeanFactory beans) {
        if (!(declaration.paths() instanceof JpaPathModel<?>)) {
            return declaration;
        }
        EntityManagerFactory factory = beans.getBeanProvider(EntityManagerFactory.class).getIfUnique();
        return factory == null ? declaration : Jpa.validate(declaration, factory.getMetamodel());
    }
}
