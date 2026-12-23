package io.github.gitb3tter.httpkit.weblinking;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinksTest {

    private static final Link SELF = Link.of(Link.Relation.SELF, URI.create("https://example.org/items"));
    private static final Link NEXT = Link.of(Link.Relation.NEXT, URI.create("https://example.org/items?page=2"));
    private static final Link ITEM_1 = Link.of(Link.Relation.ITEM, URI.create("https://example.org/items/1"));
    private static final Link CREATE_FORM = Link.of(Link.Relation.CREATE_FORM, URI.create("https://example.org/items/new"));

    @Test
    void plusSingleAppendsWithoutMutatingOriginal() {
        var original = Links.of(SELF);
        var updated = original.plus(NEXT);

        assertEquals(List.of(SELF), original.values());
        assertEquals(List.of(SELF, NEXT), updated.values());
        assertThrows(NullPointerException.class, () -> original.plus((Link) null));
    }

    @Test
    void plusVarargsAppendsInOrderAndHandlesEmptyAndNull() {
        var original = Links.of(SELF);

        assertSame(original, original.plus());
        assertEquals(List.of(SELF, ITEM_1, CREATE_FORM), original.plus(ITEM_1, CREATE_FORM).values());
        assertEquals(List.of(SELF), original.values());

        assertThrows(NullPointerException.class, () -> original.plus((Link[]) null));
        assertThrows(NullPointerException.class, () -> original.plus(NEXT, null));
    }

    @Test
    void concatPreservesOrderAndHandlesEmptyAndNull() {
        var left = Links.of(SELF, NEXT);
        var right = Links.of(ITEM_1, CREATE_FORM);

        assertEquals(List.of(SELF, NEXT, ITEM_1, CREATE_FORM), left.concat(right).values());
        assertEquals(List.of(SELF, NEXT), left.values());
        assertEquals(List.of(ITEM_1, CREATE_FORM), right.values());

        assertSame(right, Links.empty().concat(right));
        assertSame(left, left.concat(Links.empty()));
        assertThrows(NullPointerException.class, () -> left.concat(null));
    }

    @Test
    void toLinksCollectsEmptyAndNonEmptyStreamsImmutably() {
        var empty = Stream.<Link>empty().collect(Links.toLinks());
        assertTrue(empty.isEmpty());

        var collected = Stream.of(SELF, NEXT).collect(Links.toLinks());
        assertEquals(List.of(SELF, NEXT), collected.values());
        assertThrows(UnsupportedOperationException.class, () -> collected.values().add(ITEM_1));
        assertThrows(NullPointerException.class, () -> Stream.of(SELF, null).collect(Links.toLinks()));
    }

    @Test
    void headerValuesReturnsUnmodifiableFormattedValues() {
        assertEquals(List.of(), Links.empty().headerValues());

        var values = Links.of(SELF, NEXT).headerValues();
        assertEquals(List.of(SELF.toString(), NEXT.toString()), values);
        assertThrows(UnsupportedOperationException.class, () -> values.add("x"));
    }

    @Test
    void ancestorsChainsContextsAndPreservesFinalContext() {
        assertTrue(Links.ancestors().isEmpty());

        var root = Link.of(Link.Relation.UP, URI.create("https://example.org/"));
        var section = Link.of(Link.Relation.UP, URI.create("https://example.org/books"));
        var parentCtx = URI.create("https://example.org/books/current");
        var parent = Link.of(Link.Relation.UP, URI.create("https://example.org/books/1")).withContext(parentCtx);

        assertEquals(List.of(root), Links.ancestors(root).values());

        var chained = Links.ancestors(root, section, parent).values();
        assertEquals(3, chained.size());
        assertEquals(section.target(), chained.get(0).context());
        assertEquals(parent.target(), chained.get(1).context());
        assertEquals(parentCtx, chained.get(2).context());

        assertThrows(NullPointerException.class, () -> Links.ancestors((Link[]) null));
        assertThrows(NullPointerException.class, () -> Links.ancestors(root, null));
    }

    @Test
    void filterExcludeAndFirst() {
        var links = Links.of(SELF, ITEM_1, CREATE_FORM);

        assertEquals(List.of(ITEM_1), links.filter(Link.Relation.ITEM).values());
        assertEquals(List.of(SELF), links.exclude(Link.Relation.ITEM, Link.Relation.CREATE_FORM).values());
        assertEquals(CREATE_FORM, links.first(Link.Relation.CREATE_FORM).orElseThrow());
        assertTrue(links.first(Link.Relation.NEXT).isEmpty());

        assertThrows(NullPointerException.class, () -> links.filter((Link.Relation[]) null));
        assertThrows(NullPointerException.class, () -> links.exclude((Link.Relation[]) null));
    }

    @Test
    void linksetFormatsLinksWithNewlineSeparators() {
        var expected = "<https://example.org/items>;\nrel=\"self\",\n<https://example.org/items?page=2>;\nrel=\"next\"";
        assertEquals(expected, Links.of(SELF, NEXT).linkset());
        assertEquals("", Links.empty().linkset());
    }

    @Test
    void headerUpToEnforcesUtf8ByteBudget() {
        var empty = Links.empty().headerUpTo(100);
        assertEquals("", empty.value());
        assertFalse(empty.truncated());

        var zeroBudget = Links.of(SELF).headerUpTo(0);
        assertEquals("", zeroBudget.value());
        assertTrue(zeroBudget.truncated());

        var unicode = Link.of(Link.Relation.SELF, URI.create("https://example.org/doc"))
            .withTitle(new Link.Title("Bücher", Locale.GERMAN));
        var unicodeBytes = unicode.toString().getBytes(StandardCharsets.UTF_8).length;

        var exact = Links.of(unicode).headerUpTo(unicodeBytes);
        assertEquals(unicode.toString(), exact.value());
        assertFalse(exact.truncated());

        var tooSmall = Links.of(unicode).headerUpTo(unicodeBytes - 1);
        assertEquals("", tooSmall.value());
        assertTrue(tooSmall.truncated());

        var links = Links.of(SELF, NEXT, ITEM_1);
        var full = links.headerUpTo(Links.DEFAULT_MAX_HEADER_BYTES);
        assertEquals(links.toString(), full.value());
        assertFalse(full.truncated());

        var oneFits = links.headerUpTo(SELF.toString().length());
        assertEquals(SELF.toString(), oneFits.value());
        assertTrue(oneFits.truncated());
    }

    @Test
    void headerUpToWithFallbackIncludesFallbackWhenTruncated() {
        var fallback = Link.of(Link.Relation.LINKSET, URI.create("https://example.org/links"));
        var links = Links.of(SELF, NEXT, ITEM_1);

        var fitsAll = links.headerUpTo(Links.DEFAULT_MAX_HEADER_BYTES, fallback);
        assertEquals(links.toString(), fitsAll.value());
        assertFalse(fitsAll.truncated());

        var nullFallback = links.headerUpTo(SELF.toString().length(), null);
        assertEquals(SELF.toString(), nullFallback.value());
        assertTrue(nullFallback.truncated());

        var fallbackOnlyBudget = fallback.toString().length();
        var fallbackOnly = links.headerUpTo(fallbackOnlyBudget, fallback);
        assertEquals(fallback.toString(), fallbackOnly.value());
        assertTrue(fallbackOnly.truncated());

        var tooSmallForFallback = links.headerUpTo(fallbackOnlyBudget - 1, fallback);
        assertEquals("", tooSmallForFallback.value());
        assertTrue(tooSmallForFallback.truncated());

        var prefixPlusFallback = SELF.toString() + ", " + fallback.toString();
        var withPrefix = links.headerUpTo(prefixPlusFallback.length(), fallback);
        assertEquals(prefixPlusFallback, withPrefix.value());
        assertTrue(withPrefix.truncated());
    }
}
