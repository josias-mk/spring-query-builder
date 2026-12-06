package io.github.mkjosias.querybuilder.openapi;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.web.UrlQueryDeclarations;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnClass(OperationCustomizer.class)
public class UrlQueryOpenApiConfiguration {

    static {
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(ParsedQuery.class);
    }

    @Bean
    @ConditionalOnBean(UrlQueryDeclarations.class)
    OperationCustomizer urlQueryOperationCustomizer(UrlQueryDeclarations declarations) {
        return new UrlQueryOperationCustomizer(declarations);
    }
}
