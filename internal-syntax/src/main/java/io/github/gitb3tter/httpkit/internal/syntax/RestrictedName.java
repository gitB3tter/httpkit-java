package io.github.gitb3tter.httpkit.internal.syntax;

import java.util.Objects;

/**
 * RFC 6838 §4.2:
 * restricted-name = restricted-name-first *126restricted-name-chars
 */
public record RestrictedName(String value) {
    public RestrictedName {
        Objects.requireNonNull(value, "value");
        var error = validate(value);
        if (error != null) {
            throw new SyntaxException(SyntaxException.Kind.RESTRICTED_NAME, error, value);
        }
    }

    public static SyntaxResult<RestrictedName> tryParse(String value) {
        var error = validate(value);
        if (error != null) {
            return new SyntaxResult.Err<>(SyntaxException.Kind.RESTRICTED_NAME, error, value);
        }
        return new SyntaxResult.Ok<>(new RestrictedName(value));
    }

    private static SyntaxError validate(String value) {
        if (value == null) return SyntaxError.Null.INSTANCE;
        int len = value.length();
        if (len == 0) return SyntaxError.Empty.INSTANCE;
        if (len > 127) return new SyntaxError.TooLong(127, len);
        char first = value.charAt(0);
        if (!HttpSyntax.isAlphaNumeric(first)) return new SyntaxError.InvalidFirstChar(first);
        for (int i = 1; i < len; i++) {
            char c = value.charAt(i);
            if (!(HttpSyntax.isAlphaNumeric(c) || "!#$&-^_.+".indexOf(c) > -1)) {
                return new SyntaxError.InvalidChar(c, i);
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return value;
    }
}
