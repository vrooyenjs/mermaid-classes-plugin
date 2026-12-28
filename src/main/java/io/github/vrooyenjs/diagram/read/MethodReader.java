package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodSignature;
import java.lang.classfile.Signature;
import java.lang.constant.ClassDesc;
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

    /** The types that a diagram shows. */
    private final TypeHomes homes;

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
        this.homes = homes;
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
                        .thenComparing(method -> String.join(",", method.parameters()))
                        .thenComparing(JavaMethod::result));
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
        List<String> parameters = signature.arguments().stream().map(this::nameOf).toList();
        String result = nameOf(signature.result());
        boolean constructor = method.methodName().equalsString(ConstantDescs.INIT_NAME);
        String name = constructor ? type : method.methodName().stringValue();
        boolean isStatic = method.flags().has(AccessFlag.STATIC);
        return new JavaMethod(
                name,
                visibilityOf(method),
                constructor
                        ? MethodRole.CONSTRUCTORS
                        : roleOf(name, parameters, VOID.equals(result), isStatic),
                isStatic,
                method.flags().has(AccessFlag.ABSTRACT),
                parameters,
                VOID.equals(result) ? "" : result);
    }

    /**
     * Who can call a method.
     *
     * @param method the method
     * @return the visibility
     */
    private static Visibility visibilityOf(MethodModel method) {
        if (method.flags().has(AccessFlag.PUBLIC)) {
            return Visibility.PUBLIC;
        }
        if (method.flags().has(AccessFlag.PROTECTED)) {
            return Visibility.PROTECTED;
        }
        return method.flags().has(AccessFlag.PRIVATE) ? Visibility.PRIVATE : Visibility.PACKAGE;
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
            String name, List<String> parameters, boolean isVoid, boolean isStatic) {
        String call = name + "(" + String.join(",", parameters) + ")";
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

    /**
     * The name of a type for a reader.
     *
     * @param signature the type
     * @return for example {@code Map<String, Order[]>}
     */
    private String nameOf(Signature signature) {
        return switch (signature) {
            case Signature.BaseTypeSig base ->
                    ClassDesc.ofDescriptor(String.valueOf(base.baseType())).displayName();
            case Signature.TypeVarSig variable -> variable.identifier();
            case Signature.ArrayTypeSig array -> nameOf(array.componentSignature()) + "[]";
            case Signature.ClassTypeSig named -> {
                String simple = simpleNameOf(named.classDesc());
                yield named.typeArgs().isEmpty()
                        ? simple
                        : named.typeArgs().stream()
                                .map(this::nameOf)
                                .collect(Collectors.joining(", ", simple + "<", ">"));
            }
        };
    }

    /**
     * The name of a class without its package and the classes around it.
     *
     * @param type the class
     * @return for example {@code Entry} for {@code java.util.Map.Entry}
     */
    private String simpleNameOf(ClassDesc type) {
        if (homes.shows(type)) {
            String name = homes.of(type);
            return name.substring(name.lastIndexOf('.') + 1);
        }
        String name = type.displayName();
        return name.substring(name.lastIndexOf('$') + 1);
    }

    /**
     * The name of a type argument for a reader.
     *
     * @param argument the type argument
     * @return for example {@code ? extends Order}
     */
    private String nameOf(Signature.TypeArg argument) {
        return switch (argument) {
            case Signature.TypeArg.Unbounded _ -> "?";
            case Signature.TypeArg.Bounded bounded ->
                    switch (bounded.wildcardIndicator()) {
                        case NONE -> nameOf(bounded.boundType());
                        case EXTENDS -> "? extends " + nameOf(bounded.boundType());
                        case SUPER -> "? super " + nameOf(bounded.boundType());
                    };
        };
    }
}
