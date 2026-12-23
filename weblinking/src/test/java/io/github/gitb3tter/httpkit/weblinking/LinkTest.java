package io.github.gitb3tter.httpkit.weblinking;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LinkTest {

    @Test
    void relationParseAndTryParse() {
        assertEquals(Link.Relation.SELF, Link.Relation.parse("self"));
        assertInstanceOf(Link.Relation.Extension.class, Link.Relation.parse("https://example.org/rel/custom"));

        var err = assertInstanceOf(LinkResult.Err.class, Link.Relation.tryParse("BadRel"));
        assertEquals(Link.Part.REL, err.part());
        assertInstanceOf(LinkError.OneOf.class, err.error());
        assertThrows(LinkException.class, () -> Link.Relation.parse("BadRel"));
    }

    @Test
    void registeredAndExtensionNonThrowingFactories() {
        assertInstanceOf(LinkResult.Ok.class, Link.Relation.Registered.tryParse("next"));
        assertInstanceOf(LinkResult.Err.class, Link.Relation.Registered.tryParse("INVALID"));

        assertInstanceOf(LinkResult.Ok.class, Link.Relation.Extension.tryOf(URI.create("https://example.org/rel")));
        assertInstanceOf(LinkResult.Err.class, Link.Relation.Extension.tryOf(URI.create("/relative")));
        assertInstanceOf(LinkResult.Err.class, Link.Relation.Extension.tryOf(null));

        var iri = new Link.Relation.Extension(URI.create("https://example.org/bücher"));
        var ascii = new Link.Relation.Extension(URI.create("https://example.org/b%C3%BCcher"));
        assertEquals(iri, ascii);
        assertEquals(iri.hashCode(), ascii.hashCode());
        assertEquals("https://example.org/b%C3%BCcher", iri.value());
        assertEquals(iri.value(), ascii.value());
    }

    @Test
    void titleTryOf() {
        var title = Link.Title.tryOf("Docs", Locale.ENGLISH).orElseThrow();
        var link = Link.of(Link.Relation.SELF, URI.create("https://example.org/")).withTitle(title);

        assertEquals("<https://example.org/>; rel=\"self\"; title*=UTF-8'en'Docs", link.toString());

        var badTitle = assertInstanceOf(LinkResult.Err.class, Link.Title.tryOf(""));
        assertEquals(Link.Part.TITLE, badTitle.part());
        assertInstanceOf(LinkError.NotBlank.class, badTitle.error());

        var badLang = assertInstanceOf(LinkResult.Err.class, Link.Title.tryOf("Docs", Locale.ROOT));
        assertEquals(Link.Part.TITLE_LANGUAGE, badLang.part());
        assertInstanceOf(LinkError.Format.class, badLang.error());
    }

    @Test
    void withTitleConvenienceOverloads() {
        var base = Link.of(Link.Relation.SELF, URI.create("https://example.org/"));

        assertEquals(
            "<https://example.org/>; rel=\"self\"; title=\"Docs\"",
            base.withTitle("Docs").toString()
        );
        assertEquals(
            "<https://example.org/>; rel=\"self\"; title=\"Docs\"",
            base.withTitle("Docs", null).toString()
        );
        assertEquals(
            "<https://example.org/>; rel=\"self\"; title*=UTF-8'de'B%C3%BCcher",
            base.withTitle("Bücher", Locale.GERMAN).toString()
        );

        assertThrows(NullPointerException.class, () -> base.withTitle((String) null));
        assertThrows(NullPointerException.class, () -> Link.of(null, URI.create("https://example.org/")));
        assertThrows(NullPointerException.class, () -> base.withContext(null));

        var emptyTitle = assertThrows(LinkException.class, () -> base.withTitle(""));
        assertEquals(Link.Part.TITLE, emptyTitle.part());
        assertInstanceOf(LinkError.NotBlank.class, emptyTitle.error());

        var rootLang = assertThrows(LinkException.class, () -> base.withTitle("Docs", Locale.ROOT));
        assertEquals(Link.Part.TITLE_LANGUAGE, rootLang.part());
        assertInstanceOf(LinkError.Format.class, rootLang.error());
    }
}
