package shop;

public sealed interface Item permits Book, Item.Pen {

    record Pen() implements Item {}
}
