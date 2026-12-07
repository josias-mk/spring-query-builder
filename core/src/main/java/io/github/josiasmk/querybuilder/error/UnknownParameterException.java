package io.github.josiasmk.querybuilder.error;

import java.util.Collection;
import java.util.TreeSet;

public final class UnknownParameterException extends QueryException {

    private static final long serialVersionUID = 1L;

    public UnknownParameterException(String parameter, Collection<String> allowed) {
        super(400, parameter, "undeclared parameter: " + parameter + "; allowed: " + list(allowed));
    }

    private static String list(Collection<String> allowed) {
        return allowed.isEmpty() ? "none" : String.join(", ", new TreeSet<>(allowed));
    }
}
