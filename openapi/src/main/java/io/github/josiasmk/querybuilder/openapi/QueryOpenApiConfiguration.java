package io.github.josiasmk.querybuilder.openapi;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.web.QueryDeclarations;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.util.ClassUtils;

@AutoConfiguration
@ConditionalOnClass(OperationCustomizer.class)
public class QueryOpenApiConfiguration {

    static {
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(BaseQuery.class);
        for (String tool : new String[] {
            "io.github.josiasmk.querybuilder.jpa.Query", "io.github.josiasmk.querybuilder.jooq.Query"
        }) {
            if (ClassUtils.isPresent(tool, QueryOpenApiConfiguration.class.getClassLoader())) {
                SpringDocUtils.getConfig().addRequestWrapperToIgnore(
                        ClassUtils.resolveClassName(tool, QueryOpenApiConfiguration.class.getClassLoader()));
            }
        }
    }

    @Bean
    @ConditionalOnBean(QueryDeclarations.class)
    OperationCustomizer queryOperationCustomizer(QueryDeclarations declarations) {
        return new QueryOperationCustomizer(declarations);
    }
}
