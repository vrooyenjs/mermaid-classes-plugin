package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers names that Mermaid or Markdown would read as something else. */
class NamesTest {

    /** The package of most cases. */
    private static final String SHOP = "shop";

    @TempDir private Path folder;

    /** The source files to compile. */
    private Sources sources;

    /** The goal, set as Maven does. */
    private final GenerateMojo goal = new GenerateMojo();

    /** Sets the folders. */
    @BeforeEach
    void setUp() {
        sources = new Sources(folder.resolve("src"));
        goal.classesDirectory = folder.resolve("classes").toFile();
        goal.outputDirectory = folder.resolve("docs").toFile();
    }

    @Test
    void aWordThatMermaidKeepsBecomesALabel() throws IOException, MojoExecutionException {
        sources.add("shop/note.java", "package shop; class note { Order order; note next; }");
        sources.add("shop/Order.java", "package shop; class Order extends link { note[] notes; }");
        sources.add("shop/link.java", "package shop; class link {}");

        assertThat(diagram(SHOP))
                .contains(
                        """
                            class Order
                            class type1["link"]
                            class type2["note"]
                            type1 <|-- Order
                            Order o-- "*" type2
                            type2 --> Order
                            type2 --> type2
                        """);
    }

    @Test
    void eachUnusualNameBecomesALabel() throws IOException, MojoExecutionException {
        List<String> names =
                List.of(
                        "__proto__",
                        "_a_",
                        "call",
                        "callback",
                        "classDef",
                        "click",
                        "constructor",
                        "cssClass",
                        "href",
                        "namespace",
                        "o",
                        "style",
                        "toString",
                        "Ünit",
                        "クラス");
        for (String name : names) {
            sources.add("shop/" + name + ".java", "package shop; class " + name + " {}");
        }

        List<String> lines = diagram(SHOP).lines().filter(l -> l.contains("class ")).toList();

        assertThat(lines)
                .hasSameSizeAs(names)
                .allMatch(line -> line.matches("    class type\\d+\\[\"[^\"_]+\"]"))
                .anyMatch(line -> line.endsWith("[\"#95;#95;proto#95;#95;\"]"))
                .anyMatch(line -> line.endsWith("[\"クラス\"]"));
    }

    @Test
    void escapesMethodsAndTheirTypes() throws IOException, MojoExecutionException {
        sources.add(
                "shop/Order.java",
                "package shop; public class Order { public Cash$ __pay__(java.util.List<Cash$> c,"
                        + " int a_b) { return null; } public void x$() {} }");
        sources.add("shop/Cash$.java", "package shop; public class Cash$ {}");

        // A "$" at the end of a line means a static method.
        assertThat(diagram(SHOP))
                .contains(
                        "        +#95;#95;pay#95;#95;(List&lt;Cash#36;&gt;, int) Cash#36;\n",
                        "        +x#36;()\n");
    }

    @Test
    void keepsADollarInTheNameOfATopLevelClass() throws IOException, MojoExecutionException {
        sources.add(
                "shop/$First.java",
                "package shop; class $First { Mid$dle middle; public Mid$dle.In$ner m(Mid$dle x) { return null; } }");
        sources.add(
                "shop/Mid$dle.java",
                "package shop; sealed interface Mid$dle { record In$ner() implements Mid$dle {} }");
        goal.focus = List.of("shop.$First");

        assertThat(diagram(SHOP))
                .contains(
                        "class type1[\"#36;First\"]",
                        "class type2[\"Mid#36;dle\"] <<Interface>>",
                        "class type3[\"Mid#36;dle.In#36;ner\"] <<Record>>",
                        "+m(Mid#36;dle) In#36;ner\n",
                        "type2 <|.. type3",
                        "type1 --> type2");
        assertThat(goal.outputDirectory.toPath().resolve("focus-shop.$First.md"))
                .content()
                .contains("# Around shop.\\$First\n");
    }

    @Test
    void escapesPackagesInDiagramsAndHeadings() throws IOException, MojoExecutionException {
        sources.add("a/_b_/A.java", "package a._b_; class A { a.end.B b; }");
        sources.add("a/end/B.java", "package a.end; public class B {}");

        assertThat(diagram("a._b_"))
                .contains("# Package a.\\_b\\_\n", "p1[\"#95;b#95;\"]\n", "p2[\"end\"]\n");
        assertThat(goal.outputDirectory.toPath().resolve("package-overview.md"))
                .content()
                .contains("- [\\_b\\_](a._b_.md)\n");
    }

    /** Compiles the source files, runs the goal and reads the file of a package. */
    private String diagram(String name) throws IOException, MojoExecutionException {
        sources.compile(goal.classesDirectory.toPath());
        goal.execute();
        return Files.readString(goal.outputDirectory.toPath().resolve(name + ".md"));
    }
}
