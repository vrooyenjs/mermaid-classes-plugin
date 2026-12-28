package io.github.vrooyenjs.diagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Covers the arrow of each relationship. In each case, the code of the class {@code A} connects it
 * to {@code B}. Each case has a package of its own, so that the compiler runs once for a test.
 */
class RelationsTest {

    /** The type that most cases connect to. */
    private static final String PLAIN = "public class B {}";

    /** An interface to connect to. */
    private static final String INTERFACE = "public interface B {}";

    /** The line of an association. */
    private static final String ASSOCIATION = "A --> B";

    /** The line of an aggregation. */
    private static final String AGGREGATION = "A o-- \"*\" B";

    /** The line of a composition. */
    private static final String COMPOSITION = "A *-- B";

    /** The line of a dependency. */
    private static final String DEPENDENCY = "A ..> B";

    /** The line of a class that extends another one. */
    private static final String INHERITANCE = "B <|-- A";

    /** The line of a class that implements an interface. */
    private static final String REALIZATION = "B <|.. A";

    @TempDir private Path folder;

    /** The source files to compile. */
    private Sources sources;

    /** The lines that each case expects. */
    private final List<List<String>> expected = new ArrayList<>();

    /** The goal, set as Maven does. */
    private final GenerateMojo goal = new GenerateMojo();

    /** Sets the folders. */
    @BeforeEach
    void setUp() {
        sources = new Sources(folder.resolve("src"));
        goal.classesDirectory = folder.resolve("classes").toFile();
        goal.outputDirectory = folder.resolve("docs").toFile();
        goal.methods = List.of("none");
        goal.relations = List.of("all");
    }

    @Test
    void inheritanceIsForAParentOfTheSameKind() throws IOException, MojoExecutionException {
        add("class A extends B {}", PLAIN, INHERITANCE);
        add("abstract class A extends B {}", "public abstract class B {}", INHERITANCE);
        add("interface A extends B {}", INTERFACE, INHERITANCE);
        add("non-sealed class A extends B {}", "sealed class B permits A {}", INHERITANCE);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void realizationIsForAnInterfaceOfAClass() throws IOException, MojoExecutionException {
        add("class A implements B {}", INTERFACE, REALIZATION);
        add("abstract class A implements B {}", INTERFACE, REALIZATION);
        add("record A() implements B {}", INTERFACE, REALIZATION);
        add("enum A implements B { ONE }", INTERFACE, REALIZATION);
        add("record A() implements B {}", "sealed interface B permits A {}", REALIZATION);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void compositionIsForAFieldThatTheClassMakes() throws IOException, MojoExecutionException {
        add("class A { B b = new B(); }", PLAIN, COMPOSITION);
        add("class A { final B b; A() { b = new B(); } }", PLAIN, COMPOSITION);
        add("class A { B b; void open() { this.b = new B(); } }", PLAIN, COMPOSITION);
        add(
                "class A { B b = new B(new int[] {1}, \"x\"); }",
                "class B { B(int[] a, String b) {} }", COMPOSITION);
        add("class A { B b = new B() {}; }", INTERFACE, COMPOSITION);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void aggregationIsForAFieldThatHoldsMany() throws IOException, MojoExecutionException {
        add("class A { java.util.List<B> b; }", PLAIN, AGGREGATION);
        add(
                "class A { java.util.Set<? extends B> b = new java.util.HashSet<>(); }",
                PLAIN,
                AGGREGATION);
        add("class A { java.util.Map<String, B> b; }", PLAIN, AGGREGATION);
        add("class A { java.util.Map<String, java.util.List<B>> b; }", PLAIN, AGGREGATION);
        add("class A { java.util.List<java.util.Optional<B>> b; }", PLAIN, AGGREGATION);
        add("class A { java.util.concurrent.BlockingQueue<B> b; }", PLAIN, AGGREGATION);
        add("class A { java.util.stream.Stream<B> b; }", PLAIN, AGGREGATION);
        add("class A { Iterable<B> b; }", PLAIN, AGGREGATION);
        add("class A { B[] b = new B[2]; }", PLAIN, AGGREGATION);
        add("class A { B[][] b; }", PLAIN, AGGREGATION);
        add("record A(java.util.List<B> b) {}", PLAIN, AGGREGATION);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void associationIsForAnyOtherField() throws IOException, MojoExecutionException {
        add("class A { B b; }", PLAIN, ASSOCIATION);
        add("class A { B b; A(B other) { b = other; } }", PLAIN, ASSOCIATION);
        add("class A { static B b = new B(); }", PLAIN, ASSOCIATION);
        add("record A(B b) {}", PLAIN, ASSOCIATION);
        add("enum A { ONE; B b; }", PLAIN, ASSOCIATION);
        add("class A { java.util.function.Supplier<B> b; }", PLAIN, ASSOCIATION);
        add("class A { java.util.concurrent.atomic.AtomicReference<B> b; }", PLAIN, ASSOCIATION);
        add("class A { java.util.Optional<B> b; }", PLAIN, "A --> \"0..1\" B");
        add("class A { A next; }", PLAIN, "A --> A");
        add("class A { java.util.List<A> children; }", PLAIN, "A o-- \"*\" A");
        // Each object has the other one.
        add("class A { B b; }", "class B { A a; }", ASSOCIATION, "B --> A");

        assertThatEachCaseHasItsLines();
    }

    @Test
    void dependencyIsForCodeWithoutAField() throws IOException, MojoExecutionException {
        add("class A { void m(B b) {} }", PLAIN, DEPENDENCY);
        add("class A { B m() { return null; } }", PLAIN, DEPENDENCY);
        add("class A { java.util.List<B> m() { return null; } }", PLAIN, DEPENDENCY);
        add("class A { void m() { new B(); } }", PLAIN, DEPENDENCY);
        add("class A { void m() { B.go(); } }", "class B { static void go() {} }", DEPENDENCY);
        add("class A { void m() throws B {} }", "class B extends Exception {}", DEPENDENCY);
        add(
                "class A { void m() { try { hashCode(); } catch (B e) { } } }",
                "class B extends RuntimeException {}",
                DEPENDENCY);
        add("class A { Runnable m() { return () -> new B(); } }", PLAIN, DEPENDENCY);
        add("class A { static class Nested { B b; } }", PLAIN, DEPENDENCY);
        add("class A<T extends B> {}", PLAIN, DEPENDENCY);
        add("abstract class A implements Comparable<B> {}", PLAIN, DEPENDENCY);
        add("@B class A {}", "@interface B {}", DEPENDENCY);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void theStrongestRelationOfAFieldWins() throws IOException, MojoExecutionException {
        add("class A { java.util.List<B> all; B one; }", PLAIN, AGGREGATION);
        add("class A { B one; java.util.List<B> all; B made = new B(); }", PLAIN, COMPOSITION);
        add("class A { B one; java.util.Optional<B> none; }", PLAIN, "A --> \"0..1\" B");
        add("class A { B one; B m(B b) { return new B(); } }", PLAIN, ASSOCIATION);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void aParentCanAlsoBeAField() throws IOException, MojoExecutionException {
        // The patterns Composite and Decorator.
        add("class A implements B { java.util.List<B> b; }", INTERFACE, REALIZATION, AGGREGATION);
        add("class A extends B { B b; }", PLAIN, INHERITANCE, ASSOCIATION);
        add("class A extends B { void m(B b) {} }", PLAIN, INHERITANCE);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void typesWithoutAConnectionHaveNoLine() throws IOException, MojoExecutionException {
        add("class A { String name; }", PLAIN);
        add("enum A { ONE, TWO }", PLAIN);
        add("class A { static final A ONLY = new A(); }", PLAIN);
        add("class A { Nested own; static class Nested {} }", PLAIN);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void theSettingSelectsTheLines() throws IOException, MojoExecutionException {
        goal.relations = List.of("inheritance", "composition");
        add("class A extends B { B made = new B(); }", PLAIN, INHERITANCE, COMPOSITION);
        add("class A { B b; }", PLAIN);
        add("class A { void m(B b) {} }", PLAIN);

        assertThatEachCaseHasItsLines();
    }

    @Test
    void onlyAFocusedDiagramShowsDependenciesByDefault()
            throws IOException, MojoExecutionException {
        goal.relations = new GenerateMojo().relations;
        goal.focus = List.of("case10.A");
        add("class A { void m(B b) {} }", "class B implements Runnable { public void run() {} }");
        add("class A extends B { B b; }", PLAIN, INHERITANCE, ASSOCIATION);

        assertThatEachCaseHasItsLines();
        assertThat(goal.outputDirectory.toPath().resolve("focus-case10.A.md"))
                .content()
                .contains("    class B\n    A ..> B\n");

        goal.focusRelations = goal.relations;
        goal.execute();
        assertThat(goal.outputDirectory.toPath().resolve("focus-case10.A.md"))
                .content()
                .doesNotContain("class B");
    }

    @Test
    void refusesARelationThatIsWrong() {
        goal.focusRelations = List.of("friendship");

        assertThatThrownBy(goal::execute)
                .hasMessage(
                        "focusRelations has the word \"friendship\". Use inheritance, realization,"
                                + " composition, aggregation, association, dependency, all or"
                                + " none.");
    }

    /** Adds a case: the code of A and of B, and the lines between them. */
    private void add(String first, String second, String... lines) throws IOException {
        String name = "case" + (expected.size() + 10);
        sources.add(name + "/A.java", "package " + name + "; " + first);
        sources.add(name + "/B.java", "package " + name + "; " + second);
        expected.add(List.of(lines));
    }

    /** Compiles the cases, runs the goal and compares the lines of each diagram. */
    private void assertThatEachCaseHasItsLines() throws IOException, MojoExecutionException {
        sources.compile(goal.classesDirectory.toPath());
        goal.execute();
        List<List<String>> actual = new ArrayList<>();
        for (int i = 0; i < expected.size(); i++) {
            Path file = goal.outputDirectory.toPath().resolve("case" + (i + 10) + ".md");
            try (var lines = Files.lines(file)) {
                actual.add(
                        lines.filter(line -> line.matches("    [AB] .*[AB]"))
                                .map(String::strip)
                                .toList());
            }
        }
        assertThat(actual).isEqualTo(expected);
    }
}
