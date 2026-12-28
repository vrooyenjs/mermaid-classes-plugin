package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.logging.SystemStreamLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers the goal on two packages whose diagrams are right at the start of each test. */
class CheckMojoTest {

    @TempDir private Path folder;

    /** The folder of the diagrams. */
    private Path docs;

    /** The errors that the goal logs. */
    private final List<String> errors = new ArrayList<>();

    /** The goal, set as Maven does. */
    private final CheckMojo goal = new CheckMojo();

    /** Makes two classes and their diagrams. */
    @BeforeEach
    void setUp() throws IOException, MojoExecutionException {
        docs = folder.resolve("docs");
        Path classes = Files.createDirectories(folder.resolve("classes"));
        for (String name : List.of("bank.Account", "shop.Order")) {
            byte[] bytes = ClassFile.of().build(ClassDesc.of(name), builder -> {});
            Files.write(classes.resolve(name + ".class"), bytes);
        }
        goal.classesDirectory = classes.toFile();
        goal.outputDirectory = docs.toFile();
        goal.setLog(
                new SystemStreamLog() {
                    @Override
                    public void error(CharSequence content) {
                        errors.add(content.toString());
                    }
                });
        GenerateMojo generate = new GenerateMojo();
        generate.classesDirectory = goal.classesDirectory;
        generate.outputDirectory = goal.outputDirectory;
        generate.execute();
    }

    @Test
    void acceptsWhatGenerateWrites() {
        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void namesEachWrongFileAndTheCommandAndChangesNothing() throws IOException {
        Path wrong = docs.resolve("bank.md");
        Path missing = docs.resolve("shop.md");
        Path leftOver = Files.copy(wrong, docs.resolve("gone.md"));
        Files.writeString(wrong, Files.readString(wrong) + "More text.\n");
        Files.delete(missing);

        assertThatThrownBy(goal::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessage(
                        "Wrong class diagrams: 3. Each is listed above. To correct them, run: "
                                + "mvn process-classes mermaid-classes:generate");

        assertThat(errors)
                .containsExactly(
                        wrong + " differs from the classes.",
                        missing + " is missing.",
                        leftOver + " is left over: no package or focus gives it.");
        assertThat(wrong).content().endsWith("More text.\n");
        assertThat(missing).doesNotExist();
        assertThat(leftOver).exists();
    }

    @Test
    void failsWhenThereIsNoFolderOfDiagrams() {
        goal.outputDirectory = folder.resolve("none").toFile();

        assertThatThrownBy(goal::execute).isInstanceOf(MojoFailureException.class);

        assertThat(errors).hasSize(2).allMatch(error -> error.endsWith(" is missing."));
        assertThat(goal.outputDirectory).doesNotExist();
    }

    @Test
    void acceptsTheLineEndsOfWindows() throws IOException {
        Path file = docs.resolve("shop.md");
        Files.writeString(file, Files.readString(file).replace("\n", "\r\n"));

        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void acceptsAFileThatThePluginDidNotMake() throws IOException {
        Files.writeString(docs.resolve("notes.md"), "# Notes\n");

        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void asksToCompileWhenThereAreDiagramsAndNoClasses() {
        goal.classesDirectory = folder.resolve("none").toFile();

        assertThatThrownBy(goal::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("Compile the project first.");

        assertThat(errors).isEmpty();
    }

    @Test
    void acceptsAProjectWithNoClassesAndNoDiagrams() {
        goal.classesDirectory = folder.resolve("none").toFile();
        goal.outputDirectory = goal.classesDirectory;

        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void acceptsWrongFilesWhenSkipped() throws IOException {
        Files.delete(docs.resolve("shop.md"));
        goal.skip = true;

        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void namesTheFileThatIsNotAClass() throws IOException {
        Files.writeString(goal.classesDirectory.toPath().resolve("Broken.class"), "text");

        assertThatThrownBy(goal::execute)
                .isInstanceOf(MojoExecutionException.class)
                .hasMessageContaining("Broken.class is not a class file");
    }
}
