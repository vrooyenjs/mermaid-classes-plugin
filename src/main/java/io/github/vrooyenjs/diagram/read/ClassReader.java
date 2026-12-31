package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.ClassModel;
import java.lang.constant.ClassDesc;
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
     * @param homes the types that a diagram shows
     * @param names the types that its code names, also the code of its nested classes
     * @return the type
     * @throws IllegalArgumentException if a part of the file is wrong
     */
    static JavaType read(ClassModel model, TypeHomes homes, Set<String> names) {
        ClassDesc self = model.thisClass().asSymbol();
        String fullName = homes.of(self);
        String packageName = self.packageName();
        TypeKind kind = kindOf(model);
        return new JavaType(
                packageName,
                packageName.isEmpty() ? fullName : fullName.substring(packageName.length() + 1),
                kind,
                RelationReader.read(model, homes, names),
                FieldReader.read(model, homes),
                MethodReader.read(
                        model, fullName.substring(fullName.lastIndexOf('.') + 1), kind, homes));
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
                        .filter(parent -> RECORD.equals(TypeHomes.binaryNameOf(parent.asSymbol())))
                        .isPresent();
        if (isRecord) {
            return TypeKind.RECORD;
        }
        return model.flags().has(AccessFlag.ABSTRACT) ? TypeKind.ABSTRACT_CLASS : TypeKind.CLASS;
    }
}
