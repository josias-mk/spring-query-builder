package io.github.josiasmk.querybuilder.jooq;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;

class MixedModulesTests {

    @Test
    void entriesOfTheModuleAndOfEveryModuleCompile() throws IOException {
        assertThat(errors("""
                QueryDeclaration.of(Jooq.model(table))
                        .filterables(
                                QueryDeclaration.bind("status"),
                                Jooq.<Record, Boolean>custom("shipped", (Boolean shipped) -> DSL.noCondition()))
                        .sortables(Jooq.custom("name_length", (orders, ascending) -> DSL.field("id").asc()))
                        .includables(Jooq.includable.custom("one", (orders, context) -> DSL.inline(1)));
                QueryDeclaration.of(Jpa.model(Record.class))
                        .filterables(
                                QueryDeclaration.bind("status"),
                                Jpa.<Record, Boolean>custom("shipped", (Boolean shipped) -> (root, query, cb) -> cb.conjunction()))
                        .sortables(Jpa.<Record>custom("name_length", (root, cb, ascending) -> cb.asc(root.get("id"))))
                        .includables(Jpa.includable.<Record>custom("one", (root, context) -> context.builder().literal(1)));
                """)).isEmpty();
    }

    @Test
    void aFilterWrittenForJpaDoesNotCompileInAJooqDeclaration() throws IOException {
        assertThat(errors("""
                QueryDeclaration.of(Jooq.model(table)).filterables(
                        Jpa.<Record, Boolean>custom("shipped", (Boolean shipped) -> (root, query, cb) -> cb.conjunction()));
                """)).isNotEmpty();
    }

    @Test
    void aSortWrittenForJpaDoesNotCompileInAJooqDeclaration() throws IOException {
        assertThat(errors("""
                QueryDeclaration.of(Jooq.model(table)).sortables(
                        Jpa.<Record>custom("name_length", (root, cb, ascending) -> cb.asc(root.get("id"))));
                """)).isNotEmpty();
    }

    @Test
    void aComputationWrittenForJpaDoesNotCompileInAJooqDeclaration() throws IOException {
        assertThat(errors("""
                QueryDeclaration.of(Jooq.model(table)).includables(
                        Jpa.includable.<Record>custom("one", (root, context) -> context.builder().literal(1)));
                """)).isNotEmpty();
    }

    @Test
    void aFilterWrittenForJooqDoesNotCompileInAJpaDeclaration() throws IOException {
        assertThat(errors("""
                QueryDeclaration.of(Jpa.model(Record.class)).filterables(
                        Jooq.<Record, Boolean>custom("shipped", (Boolean shipped) -> DSL.noCondition()));
                """)).isNotEmpty();
    }

    private static List<String> errors(String statements) throws IOException {
        String source = """
                import io.github.josiasmk.querybuilder.QueryDeclaration;
                import io.github.josiasmk.querybuilder.jooq.Jooq;
                import io.github.josiasmk.querybuilder.jpa.Jpa;
                import org.jooq.Record;
                import org.jooq.Table;
                import org.jooq.impl.DSL;

                class Mixed {

                    static void declare(Table<Record> table) {
                %s
                    }
                }
                """.formatted(statements);
        JavaFileObject file = new SimpleJavaFileObject(URI.create("string:///Mixed.java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        List<String> options = List.of(
                "-classpath", System.getProperty("java.class.path"),
                "-d", Files.createTempDirectory("mixed").toString());
        compiler.getTask(null, null, diagnostics, options, null, List.of(file)).call();
        return diagnostics.getDiagnostics().stream()
                .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
                .map(diagnostic -> diagnostic.getMessage(Locale.ROOT))
                .toList();
    }
}
