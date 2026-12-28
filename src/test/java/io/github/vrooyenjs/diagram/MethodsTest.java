package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Covers the methods that a diagram shows, on source code that each test compiles. */
class MethodsTest {

    /** The word that selects each value of a setting. */
    private static final String ALL = "all";

    @TempDir private Path folder;

    /** The source files to compile. */
    private Sources sources;

    /** The goal, set as Maven does. */
    private final GenerateMojo goal = new GenerateMojo();

    /** Makes a class with a method of each visibility and each role. */
    @BeforeEach
    void setUp() throws IOException {
        sources = new Sources(folder.resolve("src"));
        goal.classesDirectory = folder.resolve("classes").toFile();
        goal.outputDirectory = folder.resolve("docs").toFile();
        sources.add(
                "shop/Order.java",
                """
                package shop;
                public abstract class Order implements Comparable<Order> {
                    private String name; private boolean paid; static int count;
                    public Order(String name) { Runnable r = () -> pack(1); }
                    private Order() {}
                    public String getName() { return name; }
                    public void setName(String value) { name = value; }
                    public boolean isPaid() { return paid; }
                    public String getAddress() { return ""; }
                    public String getName(int length) { return name; }
                    public String get() { return name; }
                    public static int getCount() { return count; }
                    public boolean equals(Object other) { return this == other; }
                    public boolean equals(Order other) { return this == other; }
                    public int hashCode() { return 1; }
                    public String toString() { return name; }
                    public int compareTo(Order other) { return 0; }
                    public abstract void send();
                    protected void check() {}
                    void pack(int boxes) {}
                    private void print() {}
                }
                """);
    }

    @Test
    void showsPublicMethodsWithoutTheUsualOnes() throws IOException, MojoExecutionException {
        assertThat(diagram())
                .contains(
                        """
                            class Order <<Abstract>> {
                                +compareTo(Order) int
                                +equals(Order) boolean
                                +get() String
                                +getAddress() String
                                +getCount() int$
                                +getName(int) String
                                +send()*
                            }
                        """);
    }

    @Test
    void showsTheOtherVisibilities() throws IOException, MojoExecutionException {
        goal.methods = List.of("protected", " Package ", "private");

        assertThat(diagram())
                .contains(
                        """
                            class Order <<Abstract>> {
                                #check()
                                ~pack(int)
                                -print()
                            }
                        """);
    }

    @Test
    void addsEachUsualMethod() throws IOException, MojoExecutionException {
        goal.usualMethods = List.of("constructors");
        assertThat(diagram())
                .contains("{\n        +Order(String)\n        +compareTo")
                .doesNotContain("-Order()", "getName()", "hashCode");

        goal.usualMethods = List.of("accessors");
        assertThat(diagram())
                .contains("+getName() String\n", "+isPaid() boolean\n", "+setName(String)\n")
                .doesNotContain("+Order(", "hashCode");

        goal.usualMethods = List.of("object");
        assertThat(diagram())
                .contains("+equals(Object) boolean\n", "+hashCode() int\n", "+toString() String\n")
                .doesNotContain("+Order(", "getName()");
    }

    @Test
    void allShowsEachMethodThatThePersonWrote() throws IOException, MojoExecutionException {
        goal.methods = List.of(ALL);
        goal.usualMethods = List.of(ALL);

        String diagram = diagram();

        assertThat(diagram).contains("-Order()\n        +Order(String)\n").doesNotContain("lambda");
        assertThat(diagram.lines().filter(line -> line.startsWith("        "))).hasSize(18);
    }

    @Test
    void noneShowsNoMethod() throws IOException, MojoExecutionException {
        for (List<String> none : List.of(List.of("none"), Arrays.asList(null, ""))) {
            goal.methods = none;
            goal.usualMethods = List.of(ALL);

            assertThat(diagram()).contains("    class Order <<Abstract>>\n```");
        }
    }

    @Test
    void recordsAndEnumsHaveUsualMethodsOfTheirOwn() throws IOException, MojoExecutionException {
        sources.add(
                "shop/Line.java",
                "package shop; public record Line(int count) { public int total() { return 1; } }");
        sources.add("shop/State.java", "package shop; public enum State { NEW; State() {} }");

        assertThat(diagram())
                .contains(
                        "    class Line <<Record>> {\n        +total() int\n    }\n",
                        "    class State <<Enumeration>>\n");

        goal.methods = List.of(ALL);
        goal.usualMethods = List.of("accessors", "enum", "constructors");
        assertThat(diagram())
                .contains(
                        "        +Line(int)\n        +count() int\n        +total() int\n",
                        """
                                -State()
                                +valueOf(String) State$
                                +values() State[]$
                        """);
    }

    @Test
    void writesTypesThatMermaidCanShow() throws IOException, MojoExecutionException {
        sources.add(
                "shop/Finder.java",
                """
                package shop;
                import java.util.*;
                public interface Finder<T> {
                    Map<String, List<Order>> a(List<? extends T> x, Comparator<? super T> y);
                    <K> K[] b(int[][] numbers, List<?> any, String... words);
                    Map.Entry<T, Optional<T>> c(Outer.Inner inner);
                    class Outer { static class Inner {} }
                }
                """);

        assertThat(diagram())
                .contains(
                        """
                            class Finder <<Interface>> {
                                +a(List&lt;? extends T&gt;, Comparator&lt;? super T&gt;) Map&lt;String, List&lt;Order&gt;&gt;*
                                +b(int[][], List&lt;?&gt;, String[]) K[]*
                                +c(Inner) Entry&lt;T, Optional&lt;T&gt;&gt;*
                            }
                        """);
    }

    @Test
    void refusesAWordThatIsWrong() throws IOException {
        sources.compile(goal.classesDirectory.toPath());
        goal.methods = List.of("publik");
        assertThatThrownBy(goal::execute)
                .isInstanceOf(MojoExecutionException.class)
                .hasMessage(
                        "methods has the word \"publik\". Use public, protected, package, private,"
                                + " all or none.");

        goal.methods = List.of("public");
        goal.usualMethods = List.of("own");
        assertThatThrownBy(goal::execute)
                .hasMessage(
                        "usualMethods has the word \"own\". Use constructors, accessors, object,"
                                + " enum, all or none.");
        assertThat(goal.outputDirectory).doesNotExist();
    }

    /** Compiles the source files, runs the goal and reads the diagram. */
    private String diagram() throws IOException, MojoExecutionException {
        sources.compile(goal.classesDirectory.toPath());
        goal.execute();
        return Files.readString(goal.outputDirectory.toPath().resolve("shop.md"));
    }
}
