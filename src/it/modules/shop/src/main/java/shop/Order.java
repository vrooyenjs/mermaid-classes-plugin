package shop;

import java.util.List;

/** An order of items. */
public record Order(List<Item> items) {}
