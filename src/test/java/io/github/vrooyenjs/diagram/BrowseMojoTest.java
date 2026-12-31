package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers the page to browse the classes. */
class BrowseMojoTest {

    /** The source file of the small cases. */
    private static final String FILE = "A.java";

    @TempDir private Path folder;

    /** The source files to compile. */
    private Sources sources;

    /** The goal, set as Maven does. */
    private final BrowseMojo goal = new BrowseMojo();

    /** Sets the folders. */
    @BeforeEach
    void setUp() {
        sources = new Sources(folder.resolve("src"));
        goal.classesDirectory = folder.resolve("classes").toFile();
        goal.browserDirectory = folder.resolve("page").toFile();
        goal.title = "My \"shop\"";
    }

    @Test
    void givesEachTypeADiagramWithLinks() throws IOException, MojoExecutionException {
        sources.add("bank/Money.java", "package bank; public class Money {}");
        sources.add(
                "shop/Order.java",
                "package shop; public class Order { bank.Money total; public void pay() {} }");

        assertThat(classes())
                .isEqualTo(
                        """
                        const project = {"title": "My \\"shop\\"", "types": [
                        {"package": "bank", "name": "Money", "id": "bank.Money", "kind": "", \
                        "diagram": "classDiagram\\n    class Money\\n\
                            click Money href \\"#bank.Money\\""},
                        {"package": "shop", "name": "Order", "id": "shop.Order", "kind": "", \
                        "diagram": "classDiagram\\n    class Order {\\n        +pay()\\n    }\\n\
                            class other1[\\"bank.Money\\"]\\n\
                            style other1 stroke:#999,stroke-dasharray:5\\n\
                            Order --> other1\\n\
                            click other1 href \\"#bank.Money\\"\\n\
                            click Order href \\"#shop.Order\\""}
                        ]};
                        """);
    }

    @Test
    void writesTheOtherFilesOfThePage() throws IOException, MojoExecutionException {
        sources.add(FILE, "class A {}");

        assertThat(classes()).contains("\"package\": \"(no name)\"");
        assertThat(goal.browserDirectory.list())
                .containsExactlyInAnyOrder(
                        "index.html",
                        "browser.css",
                        "browser.js",
                        "classes.js",
                        "mermaid.min.js",
                        "mermaid-LICENSE.txt");
    }

    @Test
    void writesAnUnusualNameInAscii() throws IOException, MojoExecutionException {
        sources.add("shop/Names.java", "package shop; class Names {} class $\u00e9 {}");

        assertThat(classes())
                .contains("\"id\": \"shop.$\\u00e9\"")
                .contains("click type1 href \\\"#shop.%24%C3%A9\\\"")
                .matches("[\\n -~]*");
    }

    @Test
    void levelsSaysHowFarADiagramGoes() throws IOException, MojoExecutionException {
        sources.add(FILE, "class A { B b; } class B { C c; } class C {}");

        assertThat(classes().lines().filter(line -> line.contains("\"id\": \"A\"")))
                .singleElement()
                .asString()
                .doesNotContain("class C");
        goal.levels = 2;
        goal.execute();
        assertThat(goal.browserDirectory.toPath().resolve("classes.js"))
                .content()
                .containsPattern("\"id\": \"A\".*class C");
    }

    @Test
    void writesNothingWhenSkipped() throws IOException, MojoExecutionException {
        sources.add(FILE, "class A {}");
        sources.compile(goal.classesDirectory.toPath());
        goal.skip = true;

        goal.execute();

        assertThat(goal.browserDirectory).doesNotExist();
    }

    @Test
    void writesNothingWithoutClasses() throws MojoExecutionException {
        goal.execute();

        assertThat(goal.browserDirectory).doesNotExist();
    }

    @Test
    void refusesAWrongSetting() {
        goal.levels = 0;

        assertThatThrownBy(goal::execute)
                .isInstanceOf(MojoExecutionException.class)
                .hasMessage("levels is 0. Use 1 or more.");
    }

    @Test
    void saysWhyItCannotWrite() throws IOException {
        sources.add(FILE, "class A {}");
        sources.compile(goal.classesDirectory.toPath());
        Files.writeString(goal.browserDirectory.toPath(), "");

        assertThatThrownBy(goal::execute)
                .isInstanceOf(MojoExecutionException.class)
                .hasMessageStartingWith("The class browser failed: ");
    }

    /** Compiles the sources, runs the goal and reads the classes of the page. */
    private String classes() throws IOException, MojoExecutionException {
        sources.compile(goal.classesDirectory.toPath());
        goal.execute();
        return Files.readString(goal.browserDirectory.toPath().resolve("classes.js"));
    }
}
