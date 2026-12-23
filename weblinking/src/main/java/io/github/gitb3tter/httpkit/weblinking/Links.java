package io.github.gitb3tter.httpkit.weblinking;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Immutable ordered collection of {@link Link} values serializable as an RFC 8288
 * {@code Link} header or an RFC 9264 linkset.
 */
public record Links(List<Link> values) implements Iterable<Link> {
    /** Conservative 2 KiB {@code Link} header budget (headroom for 4 KiB proxy buffers and HPACK tables). */
    public static final int DEFAULT_MAX_HEADER_BYTES = 2 << 10;

    private static final String LINK_SEPARATOR = ", ";
    private static final int LINK_SEPARATOR_BYTES = utf8Length(LINK_SEPARATOR);

    public record HeaderResult(String value, boolean truncated) {
    }

    public Links {
        values = List.copyOf(values);
    }

    public static Links empty() {
        return new Links(List.of());
    }

    public static Links of(Link... links) {
        return new Links(List.of(links));
    }

    public static Links of(List<Link> links) {
        return new Links(links);
    }

    /**
     * Chains an ordered sequence of ancestor links ({@code root -> ... -> parent})
     * by setting each non-final link's {@code context} (RFC 8288 {@code anchor}) to
     * the next link's {@code target}. The final link keeps its existing {@code context}.
     */
    public static Links ancestors(Link... links) {
        Objects.requireNonNull(links, "links");
        if (links.length == 0) {
            return empty();
        }
        var out = new ArrayList<Link>(links.length);
        for (var i = 0; i < links.length; i++) {
            var link = Objects.requireNonNull(links[i], "link");
            if (i < links.length - 1) {
                var next = Objects.requireNonNull(links[i + 1], "link");
                link = link.withContext(next.target());
            }
            out.add(link);
        }
        return new Links(out);
    }

    /**
     * Returns a {@link Collector} that accumulates links into an immutable {@link Links}.
     */
    public static Collector<Link, ?, Links> toLinks() {
        return Collectors.collectingAndThen(Collectors.toList(), Links::new);
    }

    /**
     * Returns a new {@link Links} containing all links in this collection followed by {@code link}.
     */
    public Links plus(Link link) {
        Objects.requireNonNull(link, "link");
        var out = new ArrayList<Link>(values.size() + 1);
        out.addAll(values);
        out.add(link);
        return new Links(out);
    }

    /**
     * Returns a new {@link Links} containing all links in this collection followed by {@code links}.
     */
    public Links plus(Link... links) {
        Objects.requireNonNull(links, "links");
        if (links.length == 0) {
            return this;
        }
        var out = new ArrayList<Link>(values.size() + links.length);
        out.addAll(values);
        for (var link : links) {
            out.add(Objects.requireNonNull(link, "link"));
        }
        return new Links(out);
    }

    /**
     * Returns a new {@link Links} containing all links in this collection followed by all links in {@code other}.
     */
    public Links concat(Links other) {
        Objects.requireNonNull(other, "other");
        if (values.isEmpty()) {
            return other;
        }
        if (other.values.isEmpty()) {
            return this;
        }
        var out = new ArrayList<Link>(values.size() + other.values.size());
        out.addAll(values);
        out.addAll(other.values);
        return new Links(out);
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public int size() {
        return values.size();
    }

    public Stream<Link> stream() {
        return values.stream();
    }

    @Override
    public Iterator<Link> iterator() {
        return values.iterator();
    }

    public Links filter(Link.Relation... rels) {
        Objects.requireNonNull(rels, "rels");
        var set = new HashSet<>(Arrays.asList(rels));
        return new Links(values.stream().filter(l -> set.contains(l.rel())).toList());
    }

    public Links exclude(Link.Relation... rels) {
        Objects.requireNonNull(rels, "rels");
        var set = new HashSet<>(Arrays.asList(rels));
        return new Links(values.stream().filter(l -> !set.contains(l.rel())).toList());
    }

    public Optional<Link> first(Link.Relation rel) {
        return values.stream().filter(l -> l.rel().equals(rel)).findFirst();
    }

    @Override
    public String toString() {
        return values.stream()
            .map(Link::toString)
            .collect(Collectors.joining(LINK_SEPARATOR));
    }

    /**
     * Formats each link as an individual RFC 8288 {@code Link} header field value,
     * suitable for emitting multiple {@code Link} header lines.
     */
    public List<String> headerValues() {
        return values.stream().map(Link::toString).toList();
    }

    /** Formats links as an RFC 9264 {@code application/linkset} document. */
    public String linkset() {
        return values.stream()
            .map(l -> l.toStringWithSeparator(";\n"))
            .collect(Collectors.joining(",\n"));
    }

    public Linkset toLinkset() {
        return Linkset.from(this);
    }

    /** Formats links as an RFC 9264 {@code application/linkset+json} document. */
    public String linksetJson() {
        return Linkset.from(this).toJson();
    }

    /**
     * Formats leading links as a comma-separated {@code Link} header without exceeding {@code maxBytes}
     * (UTF-8), stopping at the first link that would overflow.
     */
    public HeaderResult headerUpTo(int maxBytes) {
        if (values.isEmpty()) {
            return new HeaderResult("", false);
        }
        if (maxBytes <= 0) {
            return new HeaderResult("", true);
        }
        var b = new StringBuilder(Math.min(maxBytes, values.size() * 64));
        var usedBytes = 0;
        for (var i = 0; i < values.size(); i++) {
            var s = values.get(i).toString();
            var sepLen = i > 0 ? LINK_SEPARATOR_BYTES : 0;
            var sBytes = utf8Length(s);
            if (usedBytes + sepLen + sBytes > maxBytes) {
                return new HeaderResult(b.toString(), true);
            }
            if (i > 0) {
                b.append(LINK_SEPARATOR);
            }
            b.append(s);
            usedBytes += sepLen + sBytes;
        }
        return new HeaderResult(b.toString(), false);
    }

    /**
     * Like {@link #headerUpTo(int)}, but if truncated and {@code fallback} is non-null, appends
     * {@code fallback} (e.g. a {@code rel="linkset"} link) within {@code maxBytes}.
     */
    public HeaderResult headerUpTo(int maxBytes, Link fallback) {
        var full = headerUpTo(maxBytes);
        if (!full.truncated() || fallback == null) {
            return full;
        }
        var fb = fallback.toString();
        var fbBytes = utf8Length(fb);
        if (fbBytes > maxBytes) {
            return new HeaderResult("", true);
        }
        var budget = maxBytes - LINK_SEPARATOR_BYTES - fbBytes;
        if (budget <= 0) {
            return new HeaderResult(fb, true);
        }
        var prefix = headerUpTo(budget);
        if (prefix.value().isEmpty()) {
            return new HeaderResult(fb, true);
        }
        return new HeaderResult(prefix.value() + LINK_SEPARATOR + fb, true);
    }

    private static int utf8Length(String s) {
        return s.getBytes(StandardCharsets.UTF_8).length;
    }
}
