package bank.card;

import bank.Money;

/** A card with a limit. */
public record Card(Money limit) {}
