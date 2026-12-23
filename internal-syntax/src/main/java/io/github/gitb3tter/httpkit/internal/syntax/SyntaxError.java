package io.github.gitb3tter.httpkit.internal.syntax;

public sealed interface SyntaxError permits
        SyntaxError.Null,
        SyntaxError.Empty,
        SyntaxError.TooShort,
        SyntaxError.TooLong,
        SyntaxError.InvalidFirstChar,
        SyntaxError.InvalidChar {

    record Null() implements SyntaxError {
        public static final Null INSTANCE = new Null();
    }

    record Empty() implements SyntaxError {
        public static final Empty INSTANCE = new Empty();
    }

    record TooShort(int limit, int actual) implements SyntaxError {
    }

    record TooLong(int limit, int actual) implements SyntaxError {
    }

    record InvalidFirstChar(char actual) implements SyntaxError {
    }

    record InvalidChar(char actual, int index) implements SyntaxError {
    }
}
