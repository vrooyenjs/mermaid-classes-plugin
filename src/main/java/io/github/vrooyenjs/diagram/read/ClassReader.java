package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.ClassModel;
import java.lang.reflect.AccessFlag;
import java.util.Set;

/** Reads one compiled class. */
final class ClassReader {

    /** The class that each record extends. */
    private static final String RECORD = "java.lang.Record";

    /** Not used: this class has only static methods. */
    private ClassReader() {}

    /**
     * Reads a class.
     *
     * @param model the parsed file
     * @param names the types that its code names, also the code of its nested classes
     * @return the type
     * @throws IllegalArgumentException if a part of the file is wrong
     */
    static JavaType read(ClassModel model, Set<String> names) {
        String fullName = TypeNames.nameOf(model.thisClass().asSymbol());
        int dot = fullName.lastIndexOf('.');
        String name = fullName.substring(dot + 1);
        TypeKind kind = kindOf(model);
        boolean isInterface = model.flags().has(AccessFlag.INTERFACE);
        return new JavaType(
                dot < 0 ? "" : fullName.substring(0, dot),
                name,
                kind,
                RelationReader.read(model, isInterface, names),
                MethodReader.read(model, name, kind));
    }

    /**
     * The kind of a class.
     *
     * @param model the class
     * @return the kind
     */
    private static TypeKind kindOf(ClassModel model) {
        if (model.flags().has(AccessFlag.ANNOTATION)) {
            return TypeKind.ANNOTATION;
        }
        if (model.flags().has(AccessFlag.INTERFACE)) {
            return TypeKind.INTERFACE;
        }
        // An enum with a method that each value writes itself is abstract too.
        if (model.flags().has(AccessFlag.ENUM)) {
            return TypeKind.ENUM;
        }
        boolean isRecord =
                model.superclass()
                        .filter(parent -> RECORD.equals(TypeNames.nameOf(parent.asSymbol())))
                        .isPresent();
        if (isRecord) {
            return TypeKind.RECORD;
        }
        return model.flags().has(AccessFlag.ABSTRACT) ? TypeKind.ABSTRACT_CLASS : TypeKind.CLASS;
    }
}
