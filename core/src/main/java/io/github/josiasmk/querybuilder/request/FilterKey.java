package io.github.josiasmk.querybuilder.request;

public record FilterKey(String name, String quantifier, String operator) {

    public FilterKey(String name, String operator) {
        this(name, "", operator);
    }

    public String parameter() {
        String quantified = quantifier.isEmpty() ? "" : "[" + quantifier + "]";
        return "filter[" + name + "]" + quantified + (operator.isEmpty() ? "" : "[" + operator + "]");
    }
}
