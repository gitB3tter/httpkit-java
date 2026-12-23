package io.github.gitb3tter.httpkit.internal.syntax;

public final class SyntaxException extends IllegalArgumentException {


    public enum Kind {
        RESTRICTED_NAME,
        TOKEN,
        QUOTED_STRING,
        FIELD_LIST
    }

    private final Kind kind;
    private final SyntaxError error;
    private final String input;

    public SyntaxException(Kind kind, SyntaxError error, String input) {
        super(kind + ": " + error + (input != null ? ": \"" + input + "\"" : ""));
        this.kind = kind;
        this.error = error;
        this.input = input;
    }

    public Kind kind() {
        return kind;
    }

    public SyntaxError error() {
        return error;
    }

    public String input() {
        return input;
    }
}
