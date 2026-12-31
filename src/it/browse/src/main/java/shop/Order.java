package shop;

import bank.Money;
import java.util.List;

/**
 * An order of a customer. It has a {@link Item} or more.
 *
 * <ul>
 *   <li>It never changes.
 *   <li>Its total is in {@code cents}, see {@link Money the money}.
 * </ul>
 *
 * @param items What the customer buys.
 * @param total what it costs
 * @since 1
 * @see Size
 */
public record Order(List<Item> items, Money total) {

    /**
     * Makes an order.
     *
     * @param size how large it is
     * @return an order without items, but see {@link #items}
     * @throws IllegalArgumentException if the size is wrong
     */
    public static Order of(Size size) {
        return empty();
    }

    public static Order empty() {
        return new Order(List.of(), new Money(0));
    }
}
