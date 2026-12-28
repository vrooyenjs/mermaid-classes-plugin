package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.Signature;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reads one compiled class. */
final class ClassReader {

    /** The class that each record extends. */
    private static final String RECORD = "java.lang.Record";

    /** The classes that each type of a kind extends. A diagram does not show them. */
    private static final Set<String> HIDDEN_SUPERCLASSES =
            Set.of("java.lang.Object", "java.lang.Enum", RECORD);

    /** Not used: this class has only static methods. */
    private ClassReader() {}

    /**
     * Reads a class.
     *
     * @param model the parsed file
     * @return the type
     * @throws IllegalArgumentException if a part of the file is wrong
     */
    static JavaType read(ClassModel model) {
        String fullName = nameOf(model.thisClass());
        int dot = fullName.lastIndexOf('.');
        String superclass = model.superclass().map(ClassReader::nameOf).orElse("");
        Set<String> uses = new HashSet<>();
        for (FieldModel field : model.fields()) {
            collect(typeOf(field), uses);
        }
        uses.remove(fullName);
        String name = fullName.substring(dot + 1);
        TypeKind kind = kindOf(model, superclass);
        return new JavaType(
                dot < 0 ? "" : fullName.substring(0, dot),
                name,
                kind,
                HIDDEN_SUPERCLASSES.contains(superclass) ? "" : superclass,
                model.interfaces().stream().map(ClassReader::nameOf).toList(),
                List.copyOf(uses),
                MethodReader.read(model, name, kind));
    }

    /**
     * The kind of a class.
     *
     * @param model the class
     * @param superclass the class it extends
     * @return the kind
     */
    private static TypeKind kindOf(ClassModel model, String superclass) {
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
        if (RECORD.equals(superclass)) {
            return TypeKind.RECORD;
        }
        return model.flags().has(AccessFlag.ABSTRACT) ? TypeKind.ABSTRACT_CLASS : TypeKind.CLASS;
    }

    /**
     * The type of a field, with its type arguments if the class file has them.
     *
     * @param field the field
     * @return the type
     */
    private static Signature typeOf(FieldModel field) {
        return field.findAttribute(Attributes.signature())
                .map(attribute -> attribute.asTypeSignature())
                .orElseGet(() -> Signature.of(field.fieldTypeSymbol()));
    }

    /**
     * Collects each type that a type names.
     *
     * @param type the type, for example {@code Map<String, List<Order>>}
     * @param names gets the names
     */
    private static void collect(Signature type, Set<String> names) {
        switch (type) {
            case Signature.ArrayTypeSig array -> collect(array.componentSignature(), names);
            case Signature.ClassTypeSig named -> {
                names.add(nameOf(named.classDesc()));
                for (Signature.TypeArg argument : named.typeArgs()) {
                    if (argument instanceof Signature.TypeArg.Bounded bounded) {
                        collect(bounded.boundType(), names);
                    }
                }
            }
            case Signature.BaseTypeSig _, Signature.TypeVarSig _ -> {
                // A number or a type variable is not a type of the project.
            }
        }
    }

    /**
     * The name of a class.
     *
     * @param entry the class
     * @return the name, with its package
     */
    private static String nameOf(ClassEntry entry) {
        return nameOf(entry.asSymbol());
    }

    /**
     * The name of a class. A nested class gives the name of the class around it.
     *
     * @param type the class
     * @return the name, with its package
     */
    private static String nameOf(ClassDesc type) {
        String descriptor = type.descriptorString();
        String name = descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
        int nested = name.indexOf('$', name.lastIndexOf('.') + 2);
        return nested < 0 ? name : name.substring(0, nested);
    }
}
