package io.github.gitb3tter.httpkit.internal.syntax;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class HttpSyntax {

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private HttpSyntax() {
    }


    public static SyntaxResult<List<String>> splitList(String field, char separator) {
        var out = new ArrayList<String>();
        int start = 0;
        boolean inQuote = false;
        int openQuoteIndex = -1;
        boolean escaped = false;

        for (int i = 0; i < field.length(); i++) {
            char ch = field.charAt(i);

            if (inQuote) {
                if (escaped) {
                    escaped = false;
                    continue;
                }
                if (ch == '\\') {
                    escaped = true;
                    continue;
                }
                if (ch == '"') {
                    inQuote = false;
                }
                continue;
            }

            if (ch == '"') {
                inQuote = true;
                openQuoteIndex = i;
                continue;
            }

            if (ch == separator) {
                String segment = trimOWS(field, start, i);
                if (!segment.isEmpty()) {
                    out.add(segment);
                }
                start = i + 1;
            }
        }

        if (inQuote) {
            return new SyntaxResult.Err<>(
                SyntaxException.Kind.FIELD_LIST,
                new SyntaxError.InvalidChar('"', openQuoteIndex),
                field
            );
        }

        String segment = trimOWS(field, start, field.length());
        if (!segment.isEmpty()) {
            out.add(segment);
        }


        return new SyntaxResult.Ok<>(Collections.unmodifiableList(out));
    }

    public static String trimOWS(String s) {
        return trimOWS(s, 0, s.length());
    }

    private static String trimOWS(String s, int from, int to) {
        while (from < to && isOWS(s.charAt(from))) {
            from++;
        }
        while (to > from && isOWS(s.charAt(to - 1))) {
            to--;
        }
        return s.substring(from, to);
    }

    private static boolean isOWS(char ch) {
        return ch == ' ' || ch == '\t';
    }

    /**
     * ALPHA / DIGIT
     */
    public static boolean isAlphaNumeric(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
    }

    /**
     * RFC 9110 §5.6.2: tchar
     */
    public static boolean isTchar(char c) {
        return isAlphaNumeric(c) || "!#$&-^_.+%'*`|~".indexOf(c) > -1;
    }

    /**
     * Returns index of the first non-tchar character in {@code value},
     * or {@code -1} if all characters are valid tchars.
     */
    public static int firstInvalidTchar(String value) {
        for (int i = 0, len = value.length(); i < len; i++) {
            if (!isTchar(value.charAt(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * RFC 9110 §5.6.4: qdtext
     */
    public static boolean isQdtext(char c) {
        return c == '\t'
            || c == ' ' // 0x20 (SP)
            || c == 0x21
            // excludes 0x22 "
            || (c >= 0x23 && c <= 0x5B)
            //excludes 0x5C \
            || (c >= 0x5D && c <= 0x7E)
            || isObsText(c);
    }

    /**
     * obs-text
     */
    public static boolean isObsText(char c) {
        return c >= 0x80 && c <= 0xFF;

    }

    /**
     * RFC 9110 §5.6.4: quoted-pair allowed second char (superset of qdtext)
     */
    public static boolean isQuotedPairChar(char c) {
        return c == '\t' || c == ' '
            || (c >= 0x21 && c <= 0x7E)
            || isObsText(c);
    }

    /**
     * RFC 8187 §3.2.1: attr-char
     */
    public static boolean isAttrChar(byte c) {
        return (c >= 'a' && c <= 'z')
            || (c >= 'A' && c <= 'Z')
            || (c >= '0' && c <= '9')
            || "!#$&+-.^_`|~".indexOf(c) > -1;
    }

    /**
     * Returns {@code true} if all characters in {@code value} are representable in an HTTP
     * quoted-string (RFC 9110 §5.6.4: HTAB / SP / VCHAR / obs-text).
     */
    public static boolean isQuotable(String value) {
        for (int i = 0, len = value.length(); i < len; i++) {
            if (!isQuotedPairChar(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * True if value can be (quote-escaped) emitted as an ASCII HTTP quoted-string
     * RFC 9110 §5.6.4
     * excluding obs-text
     * including ' ' (0x20, SP), \t (0x09, HTAB), " (0x22), \ (0x5C)
     */
    public static boolean isAsciiQuotable(String value) {
        for (int i = 0, len = value.length(); i < len; i++) {
            char c = value.charAt(i);
            if (c >= 0x80 || !isQuotedPairChar(c)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Escapes '"' and '\\' in an ASCII quoted-string value.
     */
    public static String quoteEscape(String value) {
        var b = new StringBuilder(value.length());
        for (int i = 0, len = value.length(); i < len; i++) {
            var c = value.charAt(i);
            if (c == '"' || c == '\\') {
                b.append('\\');
            }
            b.append(c);
        }
        return b.toString();
    }

    /**
     * Encodes UTF-8 {@code value} per RFC 8187 §3.2.1 / RFC 3986 §2.1
     * (e.g. for the {@code title*} parameter of a Link header, RFC 8288 §3.4.1).
     */
    public static String percentEncode(String value) {
        var bytes = value.getBytes(StandardCharsets.UTF_8);
        var b = new StringBuilder(bytes.length);
        for (var c : bytes) {
            if (isAttrChar(c)) {
                b.append((char) c);
            } else {
                var u = c & 0xFF;
                b.append('%');
                b.append(HEX[u >>> 4]);
                b.append(HEX[u & 0x0F]);
            }
        }
        return b.toString();
    }
}
