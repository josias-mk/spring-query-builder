package io.github.mkjosias.querybuilder.jpa.audit;

public record Money(long cents) implements Comparable<Money> {

    @Override
    public int compareTo(Money other) {
        return Long.compare(cents, other.cents);
    }

    @Override
    public String toString() {
        return Long.toString(cents);
    }
}
