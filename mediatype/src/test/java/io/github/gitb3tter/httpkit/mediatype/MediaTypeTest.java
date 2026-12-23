package io.github.gitb3tter.httpkit.mediatype;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MediaTypeTest {

    @Test
    void constantsFormatWithoutNullPointer() {
        assertEquals("text/html; charset=UTF-8", MediaType.HTML.toString());
        assertEquals("text/html", MediaType.HTML.essence());
        assertEquals("text/plain; charset=UTF-8", MediaType.TEXT_PLAIN.toString());
        assertEquals("application/json", MediaType.JSON.toString());
        assertEquals("application/linkset", MediaType.LINKSET.toString());
        assertEquals("application/linkset+json", MediaType.LINKSET_JSON.toString());
        assertEquals("application/problem+json", MediaType.PROBLEM_JSON.toString());
        assertEquals("multipart/form-data", MediaType.MULTIPART_FORM.toString());
        assertEquals("image/svg+xml", MediaType.SVG.toString());
        assertEquals("application/yaml", MediaType.YAML.toString());
    }

    @Test
    void parseNormalizesCaseAndSortsParameters() {
        var mt = MediaType.parse("Text/HTML; b=2; Charset=utf-8");
        assertEquals("text/html", mt.essence());
        assertEquals("text/html; b=2; charset=UTF-8", mt.toString());
    }

    @Test
    void tryParseReturnsStructuredErrors() {
        var nullErr = assertInstanceOf(MediaTypeResult.Err.class, MediaType.tryParse(null));
        assertEquals(MediaType.Part.MEDIA_TYPE, nullErr.part());
        assertInstanceOf(MediaTypeError.Required.class, nullErr.error());

        var formatErr = assertInstanceOf(MediaTypeResult.Err.class, MediaType.tryParse("not-a-media-type"));
        assertEquals(MediaType.Part.MEDIA_TYPE, formatErr.part());
        assertInstanceOf(MediaTypeError.Format.class, formatErr.error());

        var dupErr = assertInstanceOf(MediaTypeResult.Err.class, MediaType.tryParse("text/plain; a=1; A=2"));
        assertEquals(MediaType.Part.PARAMETER_NAME, dupErr.part());
        assertInstanceOf(MediaTypeError.Conflict.class, dupErr.error());

        assertThrows(MediaTypeException.class, () -> MediaType.parse("invalid"));
    }

    @Test
    void parameterValueSeparatesWireParsingFromLogicalConstruction() {
        // Wire parsing: tokens and valid quoted-strings (unquoted)
        assertEquals("utf-8", MediaType.ParameterValue.tryParse("utf-8").orElseThrow().value());
        assertEquals("hello world", MediaType.ParameterValue.tryParse("\"hello world\"").orElseThrow().value());
        assertEquals("a\"b\\c", MediaType.ParameterValue.tryParse("\"a\\\"b\\\\c\"").orElseThrow().value());

        // Wire parsing rejects unquoted non-tokens, malformed quoted strings, and empty values
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryParse("hello world"));
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryParse("a=b"));
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryParse("\"unterminated"));
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryParse("\"\""));
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryParse(""));
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryParse(null));

        // Logical construction accepts quotable unquoted strings
        assertEquals("hello world", MediaType.ParameterValue.tryOf("hello world").orElseThrow().value());
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryOf("bad\nvalue"));
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryOf(""));
        assertInstanceOf(MediaTypeResult.Err.class, MediaType.ParameterValue.tryOf(null));
    }

    @Test
    void parseAndFormatHandleQuotedParametersAndOwsBeforeSemicolon() {
        var quotedCharset = MediaType.parse("text/plain; charset=\"utf-8\"");
        assertEquals(MediaType.TEXT_PLAIN, quotedCharset);
        assertEquals("text/plain; charset=UTF-8", quotedCharset.toString());

        var owsBeforeSemi = MediaType.parse("text/html ; charset=utf-8");
        assertEquals(MediaType.HTML, owsBeforeSemi);

        var escaped = MediaType.parse("text/plain; foo=\"a\\\"b\\\\c\"");
        assertEquals("a\"b\\c", escaped.parameters().get(new MediaType.ParameterName("foo")).orElseThrow().value());
        assertEquals("text/plain; foo=\"a\\\"b\\\\c\"", escaped.toString());

        var formatted = MediaType.of("text", "plain").withParameter("foo", "hello world");
        assertEquals("text/plain; foo=\"hello world\"", formatted.toString());

        assertInstanceOf(MediaTypeResult.Err.class, MediaType.tryParse("text/plain; foo=hello world"));
    }

    @Test
    void nonThrowingFactoriesWorkForParsedParts() {
        var type = MediaType.Type.tryParse("application").orElseThrow();
        var subtype = MediaType.Subtype.tryParse("json").orElseThrow();
        var name = MediaType.ParameterName.tryParse("charset").orElseThrow();
        var value = MediaType.ParameterValue.tryParse("utf-8").orElseThrow();
        var params = MediaType.Parameters.of(Map.of(name, value));
        var mt = MediaType.of(type, subtype, params);

        assertEquals("application/json; charset=UTF-8", mt.toString());
        assertEquals("application/json", MediaType.of(type, subtype).toString());
        assertThrows(NullPointerException.class, () -> MediaType.of(null, subtype));
        assertThrows(NullPointerException.class, () -> MediaType.of(null, subtype, params));
        assertThrows(NullPointerException.class, () -> MediaType.Parameters.of(null));
    }

    @Test
    void ofFactoriesAndWithParameterAreImmutableAndNormalize() {
        var base = MediaType.of("Text", "Plain");
        assertEquals("text/plain", base.toString());

        var fromRecords = MediaType.of(MediaType.Type.APPLICATION, MediaType.Subtype.JSON);
        assertEquals(MediaType.JSON, fromRecords);

        var params = MediaType.Parameters.of(Map.of(
            MediaType.ParameterName.CHARSET, new MediaType.ParameterValue("utf-8")
        ));
        var withParams = MediaType.of(MediaType.Type.TEXT, MediaType.Subtype.HTML, params);
        assertEquals(MediaType.HTML, withParams);

        var updated = base
            .withParameter("B", "2")
            .withParameter("Charset", "utf-8");
        assertEquals("text/plain", base.toString());
        assertEquals("text/plain; b=2; charset=UTF-8", updated.toString());

        var replaced = updated.withParameter("b", "3");
        assertEquals("text/plain; b=2; charset=UTF-8", updated.toString());
        assertEquals("text/plain; b=3; charset=UTF-8", replaced.toString());

        assertThrows(
            NullPointerException.class,
            () -> base.withParameter(null, MediaType.ParameterValue.UTF_8)
        );
        assertThrows(
            NullPointerException.class,
            () -> base.withParameter(MediaType.ParameterName.CHARSET, null)
        );
    }
}
