package io.github.gitb3tter.httpkit.mediatype;

import java.util.function.Function;

public sealed interface MediaTypeResult<T> permits MediaTypeResult.Ok, MediaTypeResult.Err {
    record Ok<T>(T value) implements MediaTypeResult<T> {
    }

    record Err<T>(MediaType.Part part, MediaTypeError error, String input) implements MediaTypeResult<T> {
    }

    default <U> MediaTypeResult<U> flatMap(Function<T, MediaTypeResult<U>> fn) {
        return switch (this) {
            case Ok<T>(var val) -> fn.apply(val);
            case Err<T>(var part, var err, var input) -> new Err<>(part, err, input);
        };
    }

    default <U> MediaTypeResult<U> map(Function<T, U> fn) {
        return switch (this) {
            case Ok<T>(var val) -> new Ok<>(fn.apply(val));
            case Err<T>(var part, var err, var input) -> new Err<>(part, err, input);
        };
    }

    default T orElseThrow() {
        return switch (this) {
            case Ok<T>(var val) -> val;
            case Err<T>(var part, var err, var input) -> throw new MediaTypeException(part, err, input);
        };
    }
}
