package io.github.josiasmk.querybuilder.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class NeutralModulesTests {

    private static final Pattern TOOL_IMPORT = Pattern.compile(
            "^import\\s+(static\\s+)?(io\\.github\\.josiasmk\\.querybuilder\\.(jpa|jooq)\\b|jakarta\\.persistence\\b"
                    + "|org\\.hibernate\\b|org\\.jooq\\b|org\\.springframework\\.data\\.jpa\\b)",
            Pattern.MULTILINE);

    private static List<Path> sources(String module) throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("..", module, "src", "main", "java"))) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }

    @Test
    void coreAndWebImportNoTool() throws IOException {
        for (String module : List.of("core", "web")) {
            List<Path> sources = sources(module);
            assertThat(sources).isNotEmpty();
            for (Path source : sources) {
                assertThat(TOOL_IMPORT.matcher(Files.readString(source)).find())
                        .as(source + " imports a tool")
                        .isFalse();
            }
        }
    }
}
