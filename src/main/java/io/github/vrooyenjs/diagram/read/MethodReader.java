package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodSignature;
import java.lang.constant.ConstantDescs;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Reads the methods of one compiled class. */
final class MethodReader {

    /** The methods that each class has from {@code Object}, with their parameters. */
    private static final Set<String> OBJECT_METHODS =
            Set.of("equals(Object)", "hashCode()", "toString()");

    /** The methods that the compiler gives an enum, with their parameters. */
    private static final Set<String> ENUM_METHODS = Set.of("values()", "valueOf(String)");

    /** The type of a method that returns nothing. */
    private static final String VOID = "void";

    /** The name of the class, without its package. */
    private final String type;

    /** The kind of the class. */
    private final TypeKind kind;

    /** Writes the types. */
    private final TypeWriter names;

    /** The names of the fields that belong to an object. */
    private final Set<String> fields = new HashSet<>();

    /**
     * Makes a reader for one class.
     *
     * @param model the class
     * @param type its name, without its package
     * @param kind its kind
     * @param homes the types that a diagram shows
     */
    private MethodReader(ClassModel model, String type, TypeKind kind, TypeHomes homes) {
        names = new TypeWriter(homes);
        this.type = type;
        this.kind = kind;
        for (FieldModel field : model.fields()) {
            if (!field.flags().has(AccessFlag.STATIC)) {
                fields.add(field.fieldName().stringValue());
            }
        }
    }

    /**
     * Reads the methods. It leaves out those that only the compiler knows, such as a lambda.
     *
     * @param model the class
     * @param type its name, without its package
     * @param kind its kind
     * @param homes the types that a diagram shows
     * @return the constructors, and then the methods in the order of their names
     */
    static List<JavaMethod> read(ClassModel model, String type, TypeKind kind, TypeHomes homes) {
        MethodReader reader = new MethodReader(model, type, kind, homes);
        List<JavaMethod> methods = new ArrayList<>();
        for (MethodModel method : model.methods()) {
            boolean hidden =
                    method.flags().has(AccessFlag.SYNTHETIC)
                            || method.methodName().equalsString(ConstantDescs.CLASS_INIT_NAME);
            if (!hidden) {
                methods.add(reader.read(method));
            }
        }
        methods.sort(
                Comparator.comparing(
                                (JavaMethod method) -> method.role() != MethodRole.CONSTRUCTORS)
                        .thenComparing(JavaMethod::name)
                        .thenComparing(method -> textOf(method.parameters()))
                        .thenComparing(method -> method.result().text()));
        return methods;
    }

    /**
     * Reads a method.
     *
     * @param method the method
     * @return the method
     */
    private JavaMethod read(MethodModel method) {
        MethodSignature signature =
                method.findAttribute(Attributes.signature())
                        .map(attribute -> attribute.asMethodSignature())
                        .orElseGet(() -> MethodSignature.of(method.methodTypeSymbol()));
        List<TypeName> parameters = signature.arguments().stream().map(names::nameOf).toList();
        TypeName result = names.nameOf(signature.result());
        boolean isVoid = VOID.equals(result.text());
        boolean constructor = method.methodName().equalsString(ConstantDescs.INIT_NAME);
        String name = constructor ? type : method.methodName().stringValue();
        boolean isStatic = method.flags().has(AccessFlag.STATIC);
        return new JavaMethod(
                name,
                Visibility.of(method.flags()),
                constructor ? MethodRole.CONSTRUCTORS : roleOf(name, parameters, isVoid, isStatic),
                isStatic,
                method.flags().has(AccessFlag.ABSTRACT),
                parameters,
                isVoid ? new TypeName(List.of()) : result);
    }

    /**
     * Writes the parameters of a method.
     *
     * @param parameters their types
     * @return the types with a comma between them
     */
    private static String textOf(List<TypeName> parameters) {
        return parameters.stream().map(TypeName::text).collect(Collectors.joining(","));
    }

    /**
     * What a method is for.
     *
     * @param name its name
     * @param parameters the types of its parameters
     * @param isVoid true if it returns nothing
     * @param isStatic true if it needs no object
     * @return the role
     */
    private MethodRole roleOf(
            String name, List<TypeName> parameters, boolean isVoid, boolean isStatic) {
        String call = name + "(" + textOf(parameters) + ")";
        if (isStatic) {
            return kind == TypeKind.ENUM && ENUM_METHODS.contains(call)
                    ? MethodRole.ENUM
                    : MethodRole.OWN;
        }
        if (OBJECT_METHODS.contains(call)) {
            return MethodRole.OBJECT;
        }
        boolean reads =
                parameters.isEmpty()
                        && !isVoid
                        && (isFieldAfter("get", name)
                                || isFieldAfter("is", name)
                                || kind == TypeKind.RECORD && fields.contains(name));
        boolean sets = parameters.size() == 1 && isFieldAfter("set", name);
        return reads || sets ? MethodRole.ACCESSORS : MethodRole.OWN;
    }

    /**
     * Whether a method has the name of a field after a word.
     *
     * @param word the word, such as {@code get}
     * @param name the name of the method, such as {@code getOrder}
     * @return true if the class has the field {@code order}
     */
    private boolean isFieldAfter(String word, String name) {
        if (!name.startsWith(word) || name.length() == word.length()) {
            return false;
        }
        String rest = name.substring(word.length());
        String field = rest.substring(0, 1).toLowerCase(Locale.ROOT) + rest.substring(1);
        return fields.contains(field) || fields.contains(rest) || fields.contains(name);
    }
}
