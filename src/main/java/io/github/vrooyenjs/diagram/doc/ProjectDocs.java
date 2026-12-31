package io.github.vrooyenjs.diagram.doc;

import io.github.vrooyenjs.diagram.read.JavaMethod;
import io.github.vrooyenjs.diagram.read.TypeName;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The comments of a project, as HTML. A type or a member without a comment has an empty text. */
public final class ProjectDocs {

    /** The text of each comment, by the name of its type or member. */
    private final Map<String, String> texts = new HashMap<>();

    /** The names with parameters of the methods, by the name without them. */
    private final Map<String, List<String>> overloads = new HashMap<>();

    /** Makes an empty set of comments. */
    public ProjectDocs() {
        super();
    }

    /**
     * Adds the comment of a type.
     *
     * @param type the full name of the type
     * @param text the HTML
     */
    void addType(String type, String text) {
        texts.put(type, text);
    }

    /**
     * Adds the comment of a field.
     *
     * @param type the full name of its type
     * @param field its name
     * @param text the HTML
     */
    void addField(String type, String field, String text) {
        texts.put(memberOf(type, field), text);
    }

    /**
     * Adds a method, also one without a comment.
     *
     * @param type the full name of its type
     * @param method its name
     * @param parameters the types of its parameters
     * @param text the HTML
     */
    void addMethod(String type, String method, List<String> parameters, String text) {
        String name = memberOf(type, method);
        String call = callOf(name, parameters);
        texts.put(call, text);
        overloads.computeIfAbsent(name, key -> new ArrayList<>()).add(call);
    }

    /**
     * Finds the comment of a type.
     *
     * @param type the full name of the type
     * @return the HTML
     */
    public String ofType(String type) {
        return texts.getOrDefault(type, "");
    }

    /**
     * Finds the comment of a field.
     *
     * @param type the full name of its type
     * @param field its name
     * @return the HTML
     */
    public String ofField(String type, String field) {
        return texts.getOrDefault(memberOf(type, field), "");
    }

    /**
     * Finds the comment of a method. The compiler can add parameters, for example to the
     * constructor of an enum. So the only method with a name also counts with other parameters.
     *
     * @param type the full name of its type
     * @param method the method
     * @return the HTML
     */
    public String ofMethod(String type, JavaMethod method) {
        String name = memberOf(type, method.name());
        String call = callOf(name, method.parameters().stream().map(TypeName::text).toList());
        List<String> calls = overloads.getOrDefault(name, List.of());
        String found = calls.size() == 1 ? calls.getFirst() : call;
        return texts.getOrDefault(found, "");
    }

    /**
     * The key of a member.
     *
     * @param type the full name of its type
     * @param member its name
     * @return the key
     */
    private static String memberOf(String type, String member) {
        return type + "#" + member;
    }

    /**
     * The key of a method.
     *
     * @param name the key without the parameters
     * @param parameters the types of the parameters
     * @return the key
     */
    private static String callOf(String name, List<String> parameters) {
        return parameters.stream().collect(Collectors.joining(",", name + "(", ")"));
    }
}
