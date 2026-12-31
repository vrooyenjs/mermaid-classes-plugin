package shop;

public sealed interface Item {

    String name();

    record Pen(String name) implements Item {}

    record Café_$1(String name) implements Item {}
}
