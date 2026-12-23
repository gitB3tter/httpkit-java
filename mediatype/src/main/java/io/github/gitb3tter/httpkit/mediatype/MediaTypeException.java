package io.github.gitb3tter.httpkit.mediatype;

public final class MediaTypeException extends IllegalArgumentException {

    private final MediaType.Part part;
    private final MediaTypeError error;
    private final String input;

    public MediaTypeException(MediaType.Part part, MediaTypeError error, String input) {
        super(part + ": " + error + (input != null ? ": \"" + input + "\"" : ""));
        this.part = part;
        this.error = error;
        this.input = input;
    }

    public MediaType.Part part() {
        return part;
    }

    public MediaTypeError error() {
        return error;
    }

    public String input() {
        return input;
    }
}
