package io.github.mkjosias.querybuilder.error;

public final class UnknownParameterException extends UrlQueryException {

    private static final long serialVersionUID = 1L;

    public UnknownParameterException(String parameter) {
        super(400, parameter, "undeclared parameter: " + parameter);
    }
}
