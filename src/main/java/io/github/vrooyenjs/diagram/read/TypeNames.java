package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Annotation;
import java.lang.classfile.AttributedElement;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassSignature;
import java.lang.classfile.CodeElement;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodSignature;
import java.lang.classfile.Signature;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.MethodTypeEntry;
import java.lang.classfile.constantpool.NameAndTypeEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.ExceptionCatch;
import java.lang.classfile.instruction.NewReferenceArrayInstruction;
import java.lang.classfile.instruction.TypeCheckInstruction;
import java.lang.constant.ClassDesc;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Finds the types that one compiled class names, also in the code of its methods. */
final class TypeNames {

    /** A class in a descriptor, such as {@code (Lshop/Order;I)V}. */
    private static final Pattern IN_DESCRIPTOR = Pattern.compile("L[^;]+;");

    /** The classes found so far. */
    private final Set<ClassDesc> found = new HashSet<>();

    /** Makes an empty set of names. */
    private TypeNames() {}

    /**
     * Finds the types.
     *
     * @param model the class
     * @return the classes; can also have the class itself
     */
    static Set<ClassDesc> of(ClassModel model) {
        TypeNames names = new TypeNames();
        Set<ClassEntry> listed = listedClasses(model);
        for (PoolEntry entry : model.constantPool()) {
            switch (entry) {
                case ClassEntry type -> {
                    if (!listed.contains(type) && !isTogether(type, model)) {
                        names.addType(type.asSymbol());
                    }
                }
                case MemberRefEntry member -> names.addType(member.owner().asSymbol());
                case NameAndTypeEntry member -> names.addDescriptor(member.type().stringValue());
                case MethodTypeEntry type -> names.addDescriptor(type.descriptor().stringValue());
                default -> {
                    // A text or a number names no type.
                }
            }
        }
        model.findAttribute(Attributes.signature())
                .ifPresent(attribute -> names.addClass(attribute.asClassSignature()));
        model.superclass().ifPresent(type -> names.addType(type.asSymbol()));
        model.interfaces().forEach(type -> names.addType(type.asSymbol()));
        names.addAnnotations(model);
        for (FieldModel field : model.fields()) {
            names.addDescriptor(field.fieldType().stringValue());
            field.findAttribute(Attributes.signature())
                    .ifPresent(attribute -> names.add(attribute.asTypeSignature()));
            names.addAnnotations(field);
        }
        for (MethodModel method : model.methods()) {
            names.addDescriptor(method.methodType().stringValue());
            method.findAttribute(Attributes.signature())
                    .ifPresent(attribute -> names.addMethod(attribute.asMethodSignature()));
            names.addAnnotations(method);
            method.findAttribute(Attributes.exceptions())
                    .ifPresent(attribute ->
                            attribute.exceptions().forEach(type -> names.addType(type.asSymbol())));
            method.code().ifPresent(code -> code.forEach(names::addCode));
        }
        return Set.copyOf(names.found);
    }

    /**
     * Finds the classes that a class file lists only because a class inside them is used.
     *
     * @param model the class
     * @return the classes around each nested class; the code can still use one itself
     */
    private static Set<ClassEntry> listedClasses(ClassModel model) {
        return model.findAttribute(Attributes.innerClasses()).stream()
                .flatMap(attribute -> attribute.classes().stream())
                .flatMap(info -> info.outerClass().stream())
                .collect(Collectors.toSet());
    }

    /**
     * Whether a class is in the same top-level class. A class file lists those also without a use.
     *
     * @param type the class, or an array
     * @param model the class that names it
     * @return false also for an array
     */
    private static boolean isTogether(ClassEntry type, ClassModel model) {
        ClassDesc named = type.asSymbol();
        return !named.isArray() && TypeHomes.areTogether(named, model.thisClass().asSymbol());
    }

    /**
     * Adds a type that a line of code names itself, for example in a cast.
     *
     * @param element the line of code
     */
    private void addCode(CodeElement element) {
        switch (element) {
            case TypeCheckInstruction check -> addType(check.type().asSymbol());
            case NewReferenceArrayInstruction array -> addType(array.componentType().asSymbol());
            case ExceptionCatch handler ->
                    handler.catchType().ifPresent(type -> addType(type.asSymbol()));
            case ConstantInstruction constant
                    when constant.constantValue() instanceof ClassDesc type ->
                    addType(type);
            default -> {
                // Any other code names its types in the constants of the class.
            }
        }
    }

    /**
     * Adds a type.
     *
     * @param type a class, an array or a number
     */
    private void addType(ClassDesc type) {
        addDescriptor(type.descriptorString());
    }

    /**
     * Adds the parents and the type variables of a class.
     *
     * @param signature the class
     */
    private void addClass(ClassSignature signature) {
        signature.typeParameters().forEach(this::addVariable);
        add(signature.superclassSignature());
        signature.superinterfaceSignatures().forEach(this::add);
    }

    /**
     * Adds the types of a method.
     *
     * @param signature the method
     */
    private void addMethod(MethodSignature signature) {
        signature.typeParameters().forEach(this::addVariable);
        signature.arguments().forEach(this::add);
        add(signature.result());
        signature.throwableSignatures().forEach(this::add);
    }

    /**
     * Adds the limits of a type variable, such as {@code T extends Order}.
     *
     * @param variable the type variable
     */
    private void addVariable(Signature.TypeParam variable) {
        variable.classBound().ifPresent(this::add);
        variable.interfaceBounds().forEach(this::add);
    }

    /**
     * Adds a type and its type arguments.
     *
     * @param type the type
     */
    private void add(Signature type) {
        switch (type) {
            case Signature.ArrayTypeSig array -> add(array.componentSignature());
            case Signature.ClassTypeSig named -> {
                found.add(named.classDesc());
                for (Signature.TypeArg argument : named.typeArgs()) {
                    if (argument instanceof Signature.TypeArg.Bounded bounded) {
                        add(bounded.boundType());
                    }
                }
            }
            case Signature.BaseTypeSig _, Signature.TypeVarSig _ -> {
                // A number or a type variable is not a type of the project.
            }
        }
    }

    /**
     * Adds the annotations of a class, a field or a method.
     *
     * @param element the class, the field or the method
     */
    private void addAnnotations(AttributedElement element) {
        element.findAttribute(Attributes.runtimeVisibleAnnotations())
                .ifPresent(attribute -> addAnnotations(attribute.annotations()));
        element.findAttribute(Attributes.runtimeInvisibleAnnotations())
                .ifPresent(attribute -> addAnnotations(attribute.annotations()));
    }

    /**
     * Adds annotations.
     *
     * @param annotations the annotations
     */
    private void addAnnotations(List<Annotation> annotations) {
        for (Annotation annotation : annotations) {
            addDescriptor(annotation.className().stringValue());
        }
    }

    /**
     * Adds each class in a descriptor.
     *
     * @param text such as {@code (Lshop/Order;I)V}
     */
    private void addDescriptor(String text) {
        Matcher matcher = IN_DESCRIPTOR.matcher(text);
        while (matcher.find()) {
            found.add(ClassDesc.ofDescriptor(matcher.group()));
        }
    }
}
