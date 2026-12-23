package io.github.gitb3tter.httpkit.internal.syntax;

import java.util.Objects;

/**
 * RFC 9110 §5.6.4:
 * quoted-string = DQUOTE *( qdtext / quoted-pair ) DQUOTE
 */
public record QuotedString(String value) {
    public QuotedString {
        Objects.requireNonNull(value, "value");
        var error = validate(value);
        if (error != null) {
            throw new SyntaxException(SyntaxException.Kind.QUOTED_STRING, error, value);
        }
    }

    public static SyntaxResult<QuotedString> tryParse(String value) {
        var error = validate(value);
        if (error != null) {
            return new SyntaxResult.Err<>(SyntaxException.Kind.QUOTED_STRING, error, value);
        }
        return new SyntaxResult.Ok<>(new QuotedString(value));
    }

    private static SyntaxError validate(String value) {
        if (value == null) return SyntaxError.Null.INSTANCE;
        int len = value.length();
        if (len == 0) return SyntaxError.Empty.INSTANCE;
        if (value.charAt(0) != '"') return new SyntaxError.InvalidFirstChar(value.charAt(0));
        if (len == 1) return new SyntaxError.TooShort(2, 1);
        if (value.charAt(len - 1) != '"') {
            return new SyntaxError.InvalidChar(value.charAt(len - 1), len - 1);
        }

        for (int i = 1; i < len - 1; i++) {
            char c = value.charAt(i);
            if (c == '\\') {
                if (i + 1 >= len - 1) {
                    return new SyntaxError.InvalidChar(c, i);
                }
                char escaped = value.charAt(++i);
                if (!HttpSyntax.isQuotedPairChar(escaped)) {
                    return new SyntaxError.InvalidChar(escaped, i);
                }
            } else if (!HttpSyntax.isQdtext(c)) {
                return new SyntaxError.InvalidChar(c, i);
            }
        }
        return null;
    }

    public String unquote() {
        var inner = value.substring(1, value.length() - 1);
        if (inner.indexOf('\\') == -1) {
            return inner;
        }
        var out = new StringBuilder(inner.length());
        for (int i = 0, len = inner.length(); i < len; i++) {
            char c = inner.charAt(i);
            if (c == '\\') {
                out.append(inner.charAt(++i));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    @Override
    public String toString() {
        return value;
    }
}
