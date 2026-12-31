package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.Signature;
import java.lang.reflect.AccessFlag;
import java.util.List;

/** Reads the fields of one compiled class. */
final class FieldReader {

    /** Not used: this class has only static methods. */
    private FieldReader() {}

    /**
     * Reads the fields. It leaves out those that only the compiler knows.
     *
     * @param model the class
     * @param homes the types that a diagram shows
     * @return the fields, in the order of the class file, which is that of the source code
     */
    static List<JavaField> read(ClassModel model, TypeHomes homes) {
        TypeWriter names = new TypeWriter(homes);
        return model.fields().stream()
                .filter(field -> !field.flags().has(AccessFlag.SYNTHETIC))
                .map(field ->
                        new JavaField(
                                field.fieldName().stringValue(),
                                Visibility.of(field.flags()),
                                field.flags().has(AccessFlag.STATIC),
                                field.flags().has(AccessFlag.ENUM),
                                names.partsOf(typeOf(field))))
                .toList();
    }

    /**
     * The type of a field, with its type arguments.
     *
     * @param field the field
     * @return the type
     */
    static Signature typeOf(FieldModel field) {
        return field.findAttribute(Attributes.signature())
                .map(attribute -> attribute.asTypeSignature())
                .orElseGet(() -> Signature.of(field.fieldTypeSymbol()));
    }
}
