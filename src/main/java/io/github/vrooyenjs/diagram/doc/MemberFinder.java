package io.github.vrooyenjs.diagram.doc;

import io.github.vrooyenjs.diagram.read.JavaField;
import io.github.vrooyenjs.diagram.read.JavaMethod;
import io.github.vrooyenjs.diagram.read.JavaType;
import io.github.vrooyenjs.diagram.read.TypeName;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Finds the member that a comment names, among those that the page shows. */
final class MemberFinder {

    /** The type arguments of a type, without others inside them. */
    private static final Pattern ARGUMENTS = Pattern.compile("<[^<>]*>");

    /** Not used: this class has only static methods. */
    private MemberFinder() {}

    /**
     * Finds a member. Without parameters, a field comes before a method.
     *
     * @param type the type
     * @param reference the member, for example {@code total} or {@code find(java.lang.String name)}
     * @return its name in the address of the page, for example {@code find(String)}; empty if the
     *     page does not show it
     */
    static Optional<String> find(JavaType type, String reference) {
        int open = reference.indexOf('(');
        String name = open < 0 ? reference : reference.substring(0, open).strip();
        List<JavaMethod> methods =
                type.methods().stream().filter(method -> method.name().equals(name)).toList();
        if (open < 0) {
            return Stream.concat(
                            type.fields().stream()
                                    .map(JavaField::name)
                                    .filter(field -> field.equals(name)),
                            methods.stream().map(MemberFinder::keyOf))
                    .findFirst();
        }
        String parameters = reference.substring(open + 1).replace(")", "").strip();
        List<String> wanted =
                parameters.isEmpty()
                        ? List.of()
                        : Stream.of(parameters.split(",")).map(MemberFinder::simpleNameOf).toList();
        Optional<JavaMethod> exact =
                methods.stream()
                        .filter(method ->
                                method.parameters().stream()
                                        .map(MemberFinder::withoutArguments)
                                        .toList()
                                        .equals(wanted))
                        .findFirst();
        // A comment names a type variable by its bound, so the only method with the name counts.
        return exact.or(() -> methods.size() == 1 ? methods.stream().findFirst() : Optional.empty())
                .map(MemberFinder::keyOf);
    }

    /**
     * The name of a method in the address of the page. The script of the page makes the same name.
     *
     * @param method the method
     * @return for example {@code find(String, List<Order>)}
     */
    private static String keyOf(JavaMethod method) {
        return method.parameters().stream()
                .map(TypeName::text)
                .collect(Collectors.joining(", ", method.name() + "(", ")"));
    }

    /**
     * Writes the type of a parameter in a comment as a compiled class gives it.
     *
     * @param parameter the type, which can have a package before it and a name after it
     * @return for example {@code String[]} for {@code java.lang.String... names}
     */
    private static String simpleNameOf(String parameter) {
        String type = parameter.strip().replace("...", "[]").split("\\s+", 2)[0];
        return type.substring(type.lastIndexOf('.') + 1);
    }

    /**
     * Writes a type without its type arguments, because a comment cannot have them.
     *
     * @param type the type
     * @return for example {@code List} for {@code List<Order>}
     */
    private static String withoutArguments(TypeName type) {
        String text = type.text();
        String shorter = ARGUMENTS.matcher(text).replaceAll("");
        while (!shorter.equals(text)) {
            text = shorter;
            shorter = ARGUMENTS.matcher(text).replaceAll("");
        }
        return text;
    }
}
