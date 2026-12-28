package shop;

import bank.Money;

/** An item with a price from the other module. */
public record Item(Money price) {}
