package io.github.gitb3tter.httpkit.internal.syntax;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SyntaxTypesTest {

    @Test
    void tokenValidAndInvalid() {
        var ok = assertInstanceOf(SyntaxResult.Ok.class, Token.tryParse("charset"));
        assertEquals("charset", ((Token) ok.value()).value());
        assertEquals("charset", ok.orElseThrow().toString());

        var err = assertInstanceOf(SyntaxResult.Err.class, Token.tryParse("bad value"));
        assertEquals(SyntaxException.Kind.TOKEN, err.kind());
        assertInstanceOf(SyntaxError.InvalidChar.class, err.error());
        assertThrows(SyntaxException.class, err::orElseThrow);
        assertThrows(NullPointerException.class, () -> new Token(null));
    }

    @Test
    void restrictedNameValidAndInvalid() {
        var ok = assertInstanceOf(SyntaxResult.Ok.class, RestrictedName.tryParse("linkset+json"));
        assertEquals("linkset+json", ((RestrictedName) ok.value()).value());

        var err = assertInstanceOf(SyntaxResult.Err.class, RestrictedName.tryParse(""));
        assertEquals(SyntaxException.Kind.RESTRICTED_NAME, err.kind());
        assertInstanceOf(SyntaxError.Empty.class, err.error());
        assertThrows(SyntaxException.class, () -> new RestrictedName("1" + "a".repeat(127)));
    }

    @Test
    void quotedStringValidAndInvalid() {
        var ok = assertInstanceOf(SyntaxResult.Ok.class, QuotedString.tryParse("\"a\\\"b\""));
        assertEquals("\"a\\\"b\"", ((QuotedString) ok.value()).value());
        assertEquals("a\"b", ((QuotedString) ok.value()).unquote());
        assertEquals("plain", new QuotedString("\"plain\"").unquote());
        assertEquals("a\\b\"c", new QuotedString("\"a\\\\b\\\"c\"").unquote());

        var err = assertInstanceOf(SyntaxResult.Err.class, QuotedString.tryParse("\"unterminated"));
        assertEquals(SyntaxException.Kind.QUOTED_STRING, err.kind());
        assertThrows(SyntaxException.class, () -> new QuotedString("unquoted"));
    }

    @Test
    void splitListHandlesQuotesAndUnterminatedQuote() {
        var ok = assertInstanceOf(SyntaxResult.Ok.class, HttpSyntax.splitList("a=\"1;2\"; b=3", ';'));
        assertEquals(java.util.List.of("a=\"1;2\"", "b=3"), ok.value());

        var err = assertInstanceOf(SyntaxResult.Err.class, HttpSyntax.splitList("a=\"oops", ';'));
        assertEquals(SyntaxException.Kind.FIELD_LIST, err.kind());
        assertThrows(SyntaxException.class, err::orElseThrow);
    }
}
