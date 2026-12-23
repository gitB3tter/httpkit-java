package io.github.gitb3tter.httpkit.mediatype;

public sealed interface MediaTypeError permits
    MediaTypeError.Required,
    MediaTypeError.NotBlank,
    MediaTypeError.MinLength,
    MediaTypeError.MaxLength,
    MediaTypeError.InvalidChar,
    MediaTypeError.Conflict,
    MediaTypeError.Format {

    record Required() implements MediaTypeError {
        public static final Required INSTANCE = new Required();
    }

    record NotBlank() implements MediaTypeError {
        public static final NotBlank INSTANCE = new NotBlank();
    }

    record MinLength(int limit, int actual) implements MediaTypeError {
    }

    record MaxLength(int limit, int actual) implements MediaTypeError {
    }

    record InvalidChar(char actual, int index) implements MediaTypeError {
    }

    record Conflict(String detail) implements MediaTypeError {
    }

    record Format(String format) implements MediaTypeError {
        public static final Format MEDIA_TYPE = new MediaTypeError.Format("media-type");
    }
}
