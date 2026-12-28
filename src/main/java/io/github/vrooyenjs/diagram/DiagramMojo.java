package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.read.ClassFolder;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.NestedTypes;
import io.github.vrooyenjs.diagram.read.ProjectClasses;
import io.github.vrooyenjs.diagram.read.TypePatterns;
import io.github.vrooyenjs.diagram.write.DiagramFile;
import io.github.vrooyenjs.diagram.write.FocusDiagram;
import io.github.vrooyenjs.diagram.write.OtherTypes;
import io.github.vrooyenjs.diagram.write.PackageDiagram;
import io.github.vrooyenjs.diagram.write.PackageGraph;
import io.github.vrooyenjs.diagram.write.PackageOverview;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Parameter;

/** The settings that the goals share, and the diagrams that the classes give. */
abstract class DiagramMojo extends AbstractMojo {

    /** The command that corrects the diagrams. It compiles first, because a diagram needs it. */
    static final String COMMAND = "mvn process-classes mermaid-classes:generate";

    /** Each relation but the dependency, which gives a large diagram the most lines. */
    private static final String STRUCTURE =
            "inheritance,realization,composition,aggregation,association";

    /** The count of packages that needs no overview. */
    private static final int SINGLE = 1;

    /** True to do nothing. */
    @Parameter(property = "mermaid-classes.skip", defaultValue = "false")
    boolean skip;

    /** The folder of the compiled classes. */
    @Parameter(defaultValue = "${project.build.outputDirectory}", required = true)
    File classesDirectory;

    /** The folder for the diagrams. Each module needs a folder of its own. */
    @Parameter(
            property = "mermaid-classes.outputDirectory",
            defaultValue = "${project.basedir}/docs/diagrams",
            required = true)
    File outputDirectory;

    /**
     * How many types of its package one diagram can have. A larger package is split; 0 for no
     * limit.
     */
    @Parameter(property = "mermaid-classes.maxTypes", defaultValue = "15")
    int maxTypes = 15;

    /**
     * How many packages the overview can show. A larger project gets only links; 0 for no limit.
     */
    @Parameter(property = "mermaid-classes.maxPackages", defaultValue = "15")
    int maxPackages = 15;

    /** The classes to zoom into, with their package. Each gets a diagram of the types near it. */
    @Parameter(property = "mermaid-classes.focus")
    List<String> focus;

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

    /**
     * The relations that the diagram of a package shows: {@code inheritance}, {@code realization},
     * {@code composition}, {@code aggregation}, {@code association}, {@code dependency}.
     */
    @Parameter(property = "mermaid-classes.relations", defaultValue = STRUCTURE)
    List<String> relations = List.of(STRUCTURE.split(","));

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
    DiagramMojo() {
        super();
    }

    /**
     * Makes the diagram of each package and of each class to zoom into, and the overview. It warns
     * about each diagram that is too large.
     *
     * @return the text of each file, by the name of the file
     * @throws IOException if a class cannot be read
     * @throws MojoExecutionException if a setting is wrong
     */
    SortedMap<String, String> diagrams() throws IOException, MojoExecutionException {
        if (maxTypes < 0) {
            throw new MojoExecutionException("maxTypes is " + maxTypes + ". Use 0 or more.");
        }
        if (maxPackages < 0) {
            throw new MojoExecutionException("maxPackages is " + maxPackages + ". Use 0 or more.");
        }
        if (levels <= 0) {
            throw new MojoExecutionException("levels is " + levels + ". Use 1 or more.");
        }
        ProjectClasses classes =
                ClassFolder.read(
                        classesDirectory.toPath(), nested(), new TypePatterns(includes, excludes));
        TypeFilter filter = TypeFilter.parse(methods, usualMethods, "relations", relations);
        TypeFilter focusFilter =
                TypeFilter.parse(methods, usualMethods, "focusRelations", focusRelations);
        List<JavaType> types = classes.types();
        SortedMap<String, List<JavaType>> packages =
                types.stream()
                        .collect(
                                Collectors.groupingBy(
                                        JavaType::packageName, TreeMap::new, Collectors.toList()));
        PackageGraph graph = new PackageGraph(packages.keySet(), classes.packageUses());
        OtherTypes others = new OtherTypes(types, graph);
        Set<String> starts = starts();
        List<DiagramFile> diagrams = new ArrayList<>();
        for (Map.Entry<String, List<JavaType>> entry : packages.entrySet()) {
            List<JavaType> shown = entry.getValue().stream().map(filter::apply).toList();
            diagrams.add(PackageDiagram.of(entry.getKey(), shown, maxTypes, starts, others, graph));
        }
        // An overview of one package says nothing.
        if (packages.size() > SINGLE) {
            diagrams.add(PackageOverview.of(graph, maxPackages));
        }
        for (JavaType type : types) {
            if (starts.remove(type.fullName())) {
                List<JavaType> all =
                        packages.get(type.packageName()).stream().map(focusFilter::apply).toList();
                diagrams.add(FocusDiagram.of(type, all, levels, maxTypes, others));
            }
        }
        // A module with no classes gets the settings of its parent too.
        if (!types.isEmpty()) {
            for (String name : starts) {
                getLog().warn(
                                "No class "
                                        + name
                                        + " to focus on. Give a class that the diagrams show, with its package.");
            }
        }
        SortedMap<String, String> files = new TreeMap<>();
        for (DiagramFile diagram : diagrams) {
            diagram.warnings().forEach(getLog()::warn);
            files.put(diagram.name(), diagram.text());
        }
        return files;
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

    /**
     * The classes to zoom into.
     *
     * @return their names, without spaces around them
     */
    private Set<String> starts() {
        Set<String> starts = new TreeSet<>();
        if (focus != null) {
            for (String name : focus) {
                if (name != null && !name.isBlank()) {
                    starts.add(name.strip());
                }
            }
        }
        return starts;
    }
}
