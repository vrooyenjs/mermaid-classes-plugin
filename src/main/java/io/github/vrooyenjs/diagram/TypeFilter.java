package io.github.vrooyenjs.diagram;

import io.github.vrooyenjs.diagram.read.JavaMethod;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.MethodRole;
import io.github.vrooyenjs.diagram.read.RelationKind;
import io.github.vrooyenjs.diagram.read.Visibility;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.maven.plugin.MojoExecutionException;

/**
 * Selects the methods and the relations that the diagrams show.
 *
 * @param visibilities who can call them
 * @param roles what they are for
 * @param relations how two types are connected
 */
record TypeFilter(
        Set<Visibility> visibilities, Set<MethodRole> roles, Set<RelationKind> relations) {

    /** The word that selects each value of a setting. */
    private static final String ALL = "all";

    /** The word that selects no value of a setting. */
    private static final String NONE = "none";

    /** Keeps copies of the sets. */
    TypeFilter {
        visibilities = Set.copyOf(visibilities);
        roles = Set.copyOf(roles);
        relations = Set.copyOf(relations);
    }

    /**
     * Reads the settings.
     *
     * @param methods the words of the setting {@code methods}
     * @param usualMethods the words of the setting {@code usualMethods}
     * @param relations the words of the setting {@code relations}
     * @return the filter
     * @throws MojoExecutionException if a word is wrong
     */
    static TypeFilter parse(List<String> methods, List<String> usualMethods, List<String> relations)
            throws MojoExecutionException {
        Set<Visibility> visibilities =
                parse("methods", methods, EnumSet.allOf(Visibility.class), Visibility.class);
        Set<MethodRole> roles =
                parse(
                        "usualMethods",
                        usualMethods,
                        EnumSet.complementOf(EnumSet.of(MethodRole.OWN)),
                        MethodRole.class);
        roles.add(MethodRole.OWN);
        Set<RelationKind> kinds =
                parse(
                        "relations",
                        relations,
                        EnumSet.allOf(RelationKind.class),
                        RelationKind.class);
        return new TypeFilter(visibilities, roles, kinds);
    }

    /**
     * Leaves out what the diagrams do not show.
     *
     * @param type a type
     * @return the type with the rest
     */
    JavaType apply(JavaType type) {
        return new JavaType(
                type.packageName(),
                type.name(),
                type.kind(),
                type.relations().stream()
                        .filter(relation -> relations.contains(relation.kind()))
                        .toList(),
                type.methods().stream().filter(this::shows).toList());
    }

    /**
     * Whether the diagrams show a method.
     *
     * @param method the method
     * @return true if both settings select it
     */
    private boolean shows(JavaMethod method) {
        return visibilities.contains(method.visibility()) && roles.contains(method.role());
    }

    /**
     * Reads one setting.
     *
     * @param setting its name
     * @param words its words; null and empty words do not count
     * @param known the values that a word can select
     * @param type the class of the values
     * @param <E> the class of the values
     * @return the selected values
     * @throws MojoExecutionException if a word is wrong
     */
    private static <E extends Enum<E>> Set<E> parse(
            String setting, List<String> words, Set<E> known, Class<E> type)
            throws MojoExecutionException {
        Set<E> selected = EnumSet.noneOf(type);
        for (String word : words == null ? List.<String>of() : words) {
            String clean = word == null ? "" : word.strip().toLowerCase(Locale.ROOT);
            List<E> found =
                    known.stream()
                            .filter(value -> ALL.equals(clean) || wordOf(value).equals(clean))
                            .toList();
            if (found.isEmpty() && !clean.isEmpty() && !NONE.equals(clean)) {
                throw new MojoExecutionException(
                        setting
                                + " has the word \""
                                + word
                                + "\". Use "
                                + known.stream()
                                        .map(TypeFilter::wordOf)
                                        .collect(Collectors.joining(", "))
                                + ", all or none.");
            }
            selected.addAll(found);
        }
        return selected;
    }

    /**
     * The word that selects a value.
     *
     * @param value the value
     * @return its name in small letters
     */
    private static String wordOf(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
