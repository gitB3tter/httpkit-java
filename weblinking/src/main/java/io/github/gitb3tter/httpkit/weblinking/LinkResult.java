package io.github.gitb3tter.httpkit.weblinking;

import java.util.function.Function;

public sealed interface LinkResult<T> permits LinkResult.Ok, LinkResult.Err {
    record Ok<T>(T value) implements LinkResult<T> {
    }

    record Err<T>(Link.Part part, LinkError error, String input) implements LinkResult<T> {
    }

    default <U> LinkResult<U> flatMap(Function<T, LinkResult<U>> fn) {
        return switch (this) {
            case Ok<T>(var val) -> fn.apply(val);
            case Err<T>(var part, var err, var input) -> new Err<>(part, err, input);
        };
    }

    default <U> LinkResult<U> map(Function<T, U> fn) {
        return switch (this) {
            case Ok<T>(var val) -> new Ok<>(fn.apply(val));
            case Err<T>(var part, var err, var input) -> new Err<>(part, err, input);
        };
    }

    default T orElseThrow() {
        return switch (this) {
            case Ok<T>(var val) -> val;
            case Err<T>(var part, var err, var input) -> throw new LinkException(part, err, input);
        };
    }
}
