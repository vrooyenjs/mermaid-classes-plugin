package io.github.vrooyenjs.diagram.read;

import java.lang.classfile.Annotation;
import java.lang.classfile.AttributedElement;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassSignature;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodSignature;
import java.lang.classfile.Signature;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MethodTypeEntry;
import java.lang.classfile.constantpool.NameAndTypeEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.constant.ClassDesc;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the types that one compiled class names, also in the code of its methods. */
final class TypeNames {

    /** A class in a descriptor, such as {@code (Lshop/Order;I)V}. */
    private static final Pattern IN_DESCRIPTOR = Pattern.compile("L[^;]+;");

    /** The names found so far. */
    private final Set<String> found = new HashSet<>();

    /** Makes an empty set of names. */
    private TypeNames() {}

    /**
     * Finds the types.
     *
     * @param model the class
     * @return the full names, also its own; a nested type gives the type around it
     */
    static Set<String> of(ClassModel model) {
        TypeNames names = new TypeNames();
        for (PoolEntry entry : model.constantPool()) {
            switch (entry) {
                case ClassEntry type -> names.addDescriptor(type.asSymbol().descriptorString());
                case NameAndTypeEntry member -> names.addDescriptor(member.type().stringValue());
                case MethodTypeEntry type -> names.addDescriptor(type.descriptor().stringValue());
                default -> {
                    // A text or a number names no type.
                }
            }
        }
        model.findAttribute(Attributes.signature())
                .ifPresent(attribute -> names.addClass(attribute.asClassSignature()));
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
        }
        return Set.copyOf(names.found);
    }

    /**
     * The name of a class. A nested class gives the name of the class around it.
     *
     * @param type the class
     * @return the name, with its package
     */
    static String nameOf(ClassDesc type) {
        String name = binaryNameOf(type);
        int nested = name.indexOf('$', name.lastIndexOf('.') + 2);
        return nested < 0 ? name : name.substring(0, nested);
    }

    /**
     * The name of a class as the class loader knows it.
     *
     * @param type the class
     * @return for example {@code java.util.Map$Entry}
     */
    static String binaryNameOf(ClassDesc type) {
        String descriptor = type.descriptorString();
        return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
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
                found.add(nameOf(named.classDesc()));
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
            found.add(nameOf(ClassDesc.ofDescriptor(matcher.group())));
        }
    }
}
