package io.github.mkjosias.querybuilder.web;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.Declaration;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class WithoutJpaTests {

    private static final List<String> HIDDEN = List.of(
            "io.github.mkjosias.querybuilder.jpa.", "jakarta.persistence.", "org.springframework.data.jpa.", "org.hibernate.");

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
        }) {
            assertThatThrownBy(() -> withoutJpa.loadClass("io.github.mkjosias.querybuilder.jpa.Jpa"))
                    .isInstanceOf(ClassNotFoundException.class);

            Class<?> scenario = withoutJpa.loadClass(Scenario.class.getName());
            scenario.getMethod("run").invoke(null);
        }
    }

    public record Row(String name) {}

    public static class Declarations {

        @Declaration("rows")
        public UrlQueryDeclaration<Row> rows() {
            return UrlQuery.of(Row.class).filterables(bind("name")).build();
        }
    }

    public static class Scenario {

        public static void run() {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.registerBean(Declarations.class);
                context.registerBean(UrlQueryDeclarations.class);
                context.refresh();

                ParsedQuery<?> query = context.getBean(UrlQueryDeclarations.class)
                        .find(Row.class, "rows")
                        .read(Map.of("filter[name]", List.of("Chai")));

                assertThat(query.condition()).isPresent();
            }
        }
    }
}
