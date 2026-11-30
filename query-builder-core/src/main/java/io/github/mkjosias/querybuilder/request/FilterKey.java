package io.github.mkjosias.querybuilder.request;

public record FilterKey(String name, String operator) {

    public String parameter() {
        return operator.isEmpty() ? "filter[" + name + "]" : "filter[" + name + "][" + operator + "]";
    }
}
