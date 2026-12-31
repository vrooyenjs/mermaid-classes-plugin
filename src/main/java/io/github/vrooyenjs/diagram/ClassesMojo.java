package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.read.ClassFolder;
import io.github.vrooyenjs.diagram.read.NestedTypes;
import io.github.vrooyenjs.diagram.read.ProjectClasses;
import io.github.vrooyenjs.diagram.read.TypePatterns;
import java.io.File;
import java.io.IOException;
import java.util.List;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Parameter;

/** The settings that all goals share. They select the classes, and what a diagram shows of them. */
abstract class ClassesMojo extends AbstractMojo {

    /** True to do nothing. */
    @Parameter(property = "mermaid-classes.skip", defaultValue = "false")
    boolean skip;

    /** The folder of the compiled classes. */
    @Parameter(defaultValue = "${project.build.outputDirectory}", required = true)
    File classesDirectory;

    /** How many connections a focused diagram follows from its class, in both directions. */
    @Parameter(property = "mermaid-classes.levels", defaultValue = "1")
    int levels = 1;

    /** The methods to show: {@code public}, {@code protected}, {@code package}, {@code private}. */
    @Parameter(property = "mermaid-classes.methods", defaultValue = "public")
    List<String> methods = List.of("public");

    /**
     * The usual methods to show too: {@code constructors}, {@code accessors}, {@code object},
     * {@code enum}.
     */
    @Parameter(property = "mermaid-classes.usualMethods", defaultValue = "none")
    List<String> usualMethods = List.of("none");

    /** The relations that a focused diagram shows and follows, in the same words. */
    @Parameter(property = "mermaid-classes.focusRelations", defaultValue = "all")
    List<String> focusRelations = List.of("all");

    /**
     * The nested types to show: {@code variants} for those of a sealed type, {@code all} or {@code
     * none}.
     */
    @Parameter(property = "mermaid-classes.nestedTypes", defaultValue = "variants")
    String nestedTypes = "variants";

    /**
     * The only types and packages to show, with their full names; empty for all. A {@code *} stands
     * for any characters: for example {@code shop.cart} or {@code shop.bank.*}.
     */
    @Parameter(property = "mermaid-classes.includes")
    List<String> includes;

    /** The types and packages to leave out, in the same form. It is stronger than the includes. */
    @Parameter(property = "mermaid-classes.excludes")
    List<String> excludes;

    /** Makes the goal; Maven sets its parameters. */
    ClassesMojo() {
        super();
    }

    /**
     * Reads the compiled classes.
     *
     * @return the types that the settings select
     * @throws IOException if a class cannot be read
     * @throws MojoExecutionException if a setting is wrong
     */
    ProjectClasses classes() throws IOException, MojoExecutionException {
        return ClassFolder.read(
                classesDirectory.toPath(), nested(), new TypePatterns(includes, excludes));
    }

    /**
     * Makes the filter for a diagram of the types near a class. It also checks {@code levels}.
     *
     * @return the filter
     * @throws MojoExecutionException if a setting is wrong
     */
    TypeFilter focusFilter() throws MojoExecutionException {
        if (levels <= 0) {
            throw new MojoExecutionException("levels is " + levels + ". Use 1 or more.");
        }
        return TypeFilter.parse(methods, usualMethods, "focusRelations", focusRelations);
    }

    /**
     * Reads the setting for nested types.
     *
     * @return the value
     * @throws MojoExecutionException if the word is wrong
     */
    private NestedTypes nested() throws MojoExecutionException {
        for (NestedTypes value : NestedTypes.values()) {
            if (value.name().equalsIgnoreCase(nestedTypes.strip())) {
                return value;
            }
        }
        throw new MojoExecutionException(
                "nestedTypes has the word \"" + nestedTypes + "\". Use none, variants or all.");
    }
}
