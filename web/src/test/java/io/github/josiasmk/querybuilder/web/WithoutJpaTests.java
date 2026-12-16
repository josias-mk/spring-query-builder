package io.github.josiasmk.querybuilder.web;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.Declaration;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class WithoutJpaTests {

    private static final String JPA_SERVICE = "META-INF/services/io.github.josiasmk.querybuilder.DeclarationValidator";

    private static final List<String> HIDDEN = List.of(
            "io.github.josiasmk.querybuilder.jpa.", "jakarta.persistence.", "org.springframework.data.jpa.", "org.hibernate.");

    @Test
    void theWebModuleStartsAndReadsAnUrlWhenJpaIsNotOnTheClasspath() throws Exception {
        URL[] urls = Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
                .map(entry -> {
                    try {
                        return new File(entry).toURI().toURL();
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                })
                .toArray(URL[]::new);
        try (URLClassLoader withoutJpa = new URLClassLoader(urls, ClassLoader.getPlatformClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (HIDDEN.stream().anyMatch(name::startsWith)) {
                    throw new ClassNotFoundException(name);
                }
                return super.loadClass(name, resolve);
            }

            @Override
            public Enumeration<URL> getResources(String name) throws IOException {
                return name.equals(JPA_SERVICE) ? Collections.emptyEnumeration() : super.getResources(name);
            }
        }) {
            assertThatThrownBy(() -> withoutJpa.loadClass("io.github.josiasmk.querybuilder.jpa.Jpa"))
                    .isInstanceOf(ClassNotFoundException.class);

            Class<?> scenario = withoutJpa.loadClass(Scenario.class.getName());
            scenario.getMethod("run").invoke(null);
        }
    }

    public record Row(String name) {}

    public static class Declarations {

        @Declaration("rows")
        public QueryDeclaration<Row, ?> rows() {
            return QueryDeclaration.of(Row.class).filterables(bind("name")).build();
        }
    }

    public static class Scenario {

        public static void run() {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.registerBean(Declarations.class);
                context.registerBean(QueryDeclarations.class);
                context.refresh();

                BaseQuery<?> query = context.getBean(QueryDeclarations.class)
                        .find(Row.class, "rows")
                        .read(Map.of("filter[name]", List.of("Chai")));

                assertThat(query.condition()).isPresent();
            }
        }
    }
}
