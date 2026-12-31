package shop;

import bank.Money;
import java.util.List;

public record Order(List<Item> items, Money total) {

    public static Order empty() {
        return new Order(List.of(), new Money(0));
    }
}
