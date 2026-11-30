package io.github.mkjosias.querybuilder.error;

public final class InvalidFilterValueException extends UrlQueryException {

    private static final long serialVersionUID = 1L;

    public InvalidFilterValueException(String filter, String reason) {
        super(422, "filter." + filter, reason);
    }
}
