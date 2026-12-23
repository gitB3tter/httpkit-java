package io.github.gitb3tter.httpkit.weblinking;

public final class LinkException extends IllegalArgumentException {

    private final Link.Part part;
    private final LinkError error;
    private final String input;

    public LinkException(Link.Part part, LinkError error, String input) {
        super(part + ": " + error + (input != null ? ": \"" + input + "\"" : ""));
        this.part = part;
        this.error = error;
        this.input = input;
    }

    public Link.Part part() {
        return part;
    }

    public LinkError error() {
        return error;
    }

    public String input() {
        return input;
    }
}
