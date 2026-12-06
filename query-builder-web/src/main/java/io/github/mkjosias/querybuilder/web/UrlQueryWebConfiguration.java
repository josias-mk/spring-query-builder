package io.github.mkjosias.querybuilder.web;

import java.util.List;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class UrlQueryWebConfiguration implements WebMvcConfigurer {

    private final ApplicationContext context;

    public UrlQueryWebConfiguration(ApplicationContext context) {
        this.context = context;
    }

    @Bean
    static UrlQueryDeclarations urlQueryDeclarations() {
        return new UrlQueryDeclarations();
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new UrlQueryArgumentResolver(context.getBean(UrlQueryDeclarations.class)));
    }
}
