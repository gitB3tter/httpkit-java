package io.github.gitb3tter.httpkit.internal.syntax;

import java.util.function.Function;

public sealed interface SyntaxResult<T> permits SyntaxResult.Ok, SyntaxResult.Err {
    record Ok<T>(T value) implements SyntaxResult<T> {
    }

    record Err<T>(SyntaxException.Kind kind, SyntaxError error, String input) implements SyntaxResult<T> {
    }

    default <U> SyntaxResult<U> flatMap(Function<T, SyntaxResult<U>> fn) {
        return switch (this) {
            case Ok<T>(var val) -> fn.apply(val);
            case Err<T>(var kind, var err, var input) -> new Err<>(kind, err, input);
        };
    }

    default <U> SyntaxResult<U> map(Function<T, U> fn) {
        return switch (this) {
            case Ok<T>(var val) -> new Ok<>(fn.apply(val));
            case Err<T>(var kind, var err, var input) -> new Err<>(kind, err, input);
        };
    }

    default T orElseThrow() {
        return switch (this) {
            case Ok<T>(var val) -> val;
            case Err<T>(var kind, var err, var input) -> throw new SyntaxException(kind, err, input);
        };
    }
}
