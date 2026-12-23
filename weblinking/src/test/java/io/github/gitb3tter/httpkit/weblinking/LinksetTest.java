package io.github.gitb3tter.httpkit.weblinking;

import io.github.gitb3tter.httpkit.mediatype.MediaType;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LinksetTest {

    @Test
    void emptyLinks() {
        assertEquals("{\"linkset\":[]}", Links.empty().linksetJson());
    }

    @Test
    void rejectsNullLinks() {
        assertThrows(NullPointerException.class, () -> Linkset.from(null));
    }

    @Test
    void groupsByAnchorInLexicographicalOrder() {
        var links = Links.of(
                Link.of(Link.Relation.NEXT, URI.create("https://example.org/b/2"))
                        .withContext(URI.create("https://example.org/b")),
                Link.of(Link.Relation.SELF, URI.create("https://example.org/")),
                Link.of(Link.Relation.NEXT, URI.create("https://example.org/a/2"))
                        .withContext(URI.create("https://example.org/a"))
        );

        var expected = "{\"linkset\":["
                + "{\"self\":[{\"href\":\"https://example.org/\"}]},"
                + "{\"anchor\":\"https://example.org/a\",\"next\":[{\"href\":\"https://example.org/a/2\"}]},"
                + "{\"anchor\":\"https://example.org/b\",\"next\":[{\"href\":\"https://example.org/b/2\"}]}"
                + "]}";

        assertEquals(expected, links.linksetJson());
    }

    @Test
    void mergesCompatibleTargetAttributes() {
        var target = URI.create("https://example.org/doc");
        var links = Links.of(
                Link.of(Link.Relation.ALTERNATE, target)
                        .withType(MediaType.JSON)
                        .withLanguage(Locale.ENGLISH)
                        .withTitle(new Link.Title("Rates", Locale.ENGLISH)),
                Link.of(Link.Relation.ALTERNATE, target)
                        .withType(MediaType.JSON)
                        .withLanguage(Locale.GERMAN)
                        .withTitle(new Link.Title("Preise", Locale.GERMAN)),
                // Duplicate hreflang should be deduplicated
                Link.of(Link.Relation.ALTERNATE, target)
                        .withType(MediaType.JSON)
                        .withLanguage(Locale.ENGLISH)
        );

        var expected = "{\"linkset\":[{\"alternate\":[{"
                + "\"href\":\"https://example.org/doc\","
                + "\"type\":\"application/json\","
                + "\"hreflang\":[\"en\",\"de\"],"
                + "\"title*\":[{\"value\":\"Rates\",\"language\":\"en\"},{\"value\":\"Preise\",\"language\":\"de\"}]"
                + "}]}]}";

        assertEquals(expected, links.linksetJson());
    }

    @Test
    void keepsSeparateTargetsOnConflictingSameLanguageTitle() {
        var target = URI.create("https://example.org/doc");
        var links = Links.of(
                Link.of(Link.Relation.DESCRIBEDBY, target)
                        .withTitle(new Link.Title("First", Locale.ENGLISH)),
                Link.of(Link.Relation.DESCRIBEDBY, target)
                        .withTitle(new Link.Title("Second", Locale.ENGLISH))
        );

        var expected = "{\"linkset\":[{\"describedby\":["
                + "{\"href\":\"https://example.org/doc\",\"title*\":[{\"value\":\"First\",\"language\":\"en\"}]},"
                + "{\"href\":\"https://example.org/doc\",\"title*\":[{\"value\":\"Second\",\"language\":\"en\"}]}"
                + "]}]}";

        assertEquals(expected, links.linksetJson());
    }

    @Test
    void escapesJsonStrings() {
        var links = Links.of(
                Link.of(Link.Relation.ABOUT, URI.create("https://example.org/doc"))
                        .withTitle(new Link.Title("£ \"rates\"\n\\line\t\u0001", Locale.ENGLISH))
        );

        var expected = "{\"linkset\":[{\"about\":[{"
                + "\"href\":\"https://example.org/doc\","
                + "\"title*\":[{\"value\":\"£ \\\"rates\\\"\\n\\\\line\\t\\u0001\",\"language\":\"en\"}]"
                + "}]}]}";

        assertEquals(expected, links.linksetJson());
    }

    @Test
    void serializesAnchorAndHrefAsAsciiUris() {
        var links = Links.of(
                Link.of(Link.Relation.SELF, URI.create("https://example.org/bücher"))
                        .withContext(URI.create("https://example.org/übersicht"))
        );

        var expected = "{\"linkset\":[{"
                + "\"anchor\":\"https://example.org/%C3%BCbersicht\","
                + "\"self\":[{\"href\":\"https://example.org/b%C3%BCcher\"}]"
                + "}]}";

        assertEquals(expected, links.linksetJson());
    }

    @Test
    void mergesEquivalentAsciiAndIriTargetHrefs() {
        var links = Links.of(
                Link.of(Link.Relation.ALTERNATE, URI.create("https://example.org/bücher"))
                        .withLanguage(Locale.GERMAN),
                Link.of(Link.Relation.ALTERNATE, URI.create("https://example.org/b%C3%BCcher"))
                        .withLanguage(Locale.ENGLISH)
        );

        var expected = "{\"linkset\":[{\"alternate\":[{"
                + "\"href\":\"https://example.org/b%C3%BCcher\","
                + "\"hreflang\":[\"de\",\"en\"]"
                + "}]}]}";

        assertEquals(expected, links.linksetJson());
    }
}
