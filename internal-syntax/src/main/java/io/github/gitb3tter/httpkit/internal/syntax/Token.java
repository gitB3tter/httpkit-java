package io.github.gitb3tter.httpkit.internal.syntax;

import java.util.Objects;

/**
 * RFC 9110 §5.6.2:
 * token = 1*tchar
 */
public record Token(String value) implements Comparable<Token> {
    public Token {
        Objects.requireNonNull(value, "value");
        var error = validate(value);
        if (error != null) {
            throw new SyntaxException(SyntaxException.Kind.TOKEN, error, value);
        }
    }

    public static SyntaxResult<Token> tryParse(String value) {
        var error = validate(value);
        if (error != null) {
            return new SyntaxResult.Err<>(SyntaxException.Kind.TOKEN, error, value);
        }
        return new SyntaxResult.Ok<>(new Token(value));
    }

    private static SyntaxError validate(String value) {
        if (value == null) return SyntaxError.Null.INSTANCE;
        if (value.isEmpty()) return SyntaxError.Empty.INSTANCE;
        int invalidIndex = HttpSyntax.firstInvalidTchar(value);
        if (invalidIndex != -1) {
            return new SyntaxError.InvalidChar(value.charAt(invalidIndex), invalidIndex);
        }
        return null;
    }

    @Override
    public int compareTo(Token other) {
        return this.value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
