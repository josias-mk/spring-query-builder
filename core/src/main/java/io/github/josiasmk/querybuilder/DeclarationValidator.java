package io.github.josiasmk.querybuilder;

import org.springframework.beans.factory.ListableBeanFactory;

public interface DeclarationValidator {

    QueryDeclaration<?, ?> validate(QueryDeclaration<?, ?> declaration, ListableBeanFactory beans);
}
