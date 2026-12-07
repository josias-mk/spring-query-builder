package io.github.josiasmk.querybuilder.condition;

public enum Quantifier {
    SOME("some"),
    NONE("none"),
    EVERY("every");

    private final String code;

    Quantifier(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Quantifier of(String code) {
        for (Quantifier quantifier : values()) {
            if (quantifier.code.equals(code)) {
                return quantifier;
            }
        }
        return null;
    }
}
