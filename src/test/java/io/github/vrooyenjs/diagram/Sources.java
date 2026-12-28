package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.ToolProvider;

/** Source code that a test compiles. */
final class Sources {

    /** The folder for the source files. */
    private final Path folder;

    /** The source files. */
    private final List<String> files = new ArrayList<>();

    /** Makes an empty set of files in a folder. */
    Sources(Path folder) {
        this.folder = folder;
    }

    /** Adds a source file. */
    void add(String name, String code) throws IOException {
        Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, code);
        files.add(file.toString());
    }

    /** Compiles the files to a folder. */
    void compile(Path classes) {
        List<String> arguments = new ArrayList<>(List.of("-proc:none", "-d", classes.toString()));
        arguments.addAll(files);
        int result =
                ToolProvider.getSystemJavaCompiler()
                        .run(null, null, null, arguments.toArray(String[]::new));
        assertThat(result).isZero();
    }
}
