package io.github.josiasmk.querybuilder.web;

import java.util.List;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class QueryWebConfiguration implements WebMvcConfigurer {

    private final ApplicationContext context;

    public QueryWebConfiguration(ApplicationContext context) {
        this.context = context;
    }

    @Bean
    static QueryDeclarations queryDeclarationsBean() {
        return new QueryDeclarations();
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new QueryArgumentResolver(context.getBean(QueryDeclarations.class)));
    }
}
