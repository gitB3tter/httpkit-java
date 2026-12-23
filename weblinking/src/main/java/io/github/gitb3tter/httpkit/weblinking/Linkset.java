package io.github.gitb3tter.httpkit.weblinking;

import io.github.gitb3tter.httpkit.mediatype.MediaType;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Immutable RFC 9264 linkset representation ({@code application/linkset+json}).
 */
public final class Linkset {
    private static final Linkset EMPTY = new Linkset(List.of());

    private final List<ContextObject> linkset;

    private Linkset(List<ContextObject> linkset) {
        this.linkset = linkset;
    }

    public List<ContextObject> linkset() {
        return linkset;
    }

    public record ContextObject(URI anchor, Map<Link.Relation, List<TargetObject>> rels) {
        public ContextObject {
            var copy = new LinkedHashMap<Link.Relation, List<TargetObject>>(rels.size());
            for (var entry : rels.entrySet()) {
                copy.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
            rels = Collections.unmodifiableMap(copy);
        }
    }

    public record TargetObject(
        URI href,
        MediaType type,
        List<String> hreflang,
        String title,
        List<TitleExtended> titleExtended
    ) {
        public TargetObject {
            hreflang = List.copyOf(hreflang);
            titleExtended = List.copyOf(titleExtended);
        }
    }

    public record TitleExtended(String value, String language) {
    }

    /**
     * Builds a linkset grouped by ASCII {@code anchor} in lexicographical order, merging compatible
     * target attributes (RFC 9264 §4.2.4) and keeping separate entries on conflicting titles.
     */
    public static Linkset from(Links links) {
        Objects.requireNonNull(links, "links");
        if (links.isEmpty()) {
            return EMPTY;
        }

        var byContext = new TreeMap<String, MutableContext>();
        for (var link : links) {
            var ctx = link.context();
            var normalizedCtx = (ctx == null || ctx.toASCIIString().isEmpty()) ? null : ctx;
            var key = normalizedCtx == null ? "" : normalizedCtx.toASCIIString();
            var ctxObj = byContext.computeIfAbsent(key, k -> new MutableContext(normalizedCtx));
            var targets = ctxObj.rels.computeIfAbsent(link.rel(), r -> new ArrayList<>());
            appendOrMerge(targets, toMutableTarget(link));
        }

        var contexts = new ArrayList<ContextObject>(byContext.size());
        for (var ctxObj : byContext.values()) {
            var rels = new LinkedHashMap<Link.Relation, List<TargetObject>>(ctxObj.rels.size());
            for (var entry : ctxObj.rels.entrySet()) {
                var immutableTargets = new ArrayList<TargetObject>(entry.getValue().size());
                for (var t : entry.getValue()) {
                    immutableTargets.add(t.toImmutable());
                }
                rels.put(entry.getKey(), immutableTargets);
            }
            contexts.add(new ContextObject(ctxObj.anchor, rels));
        }

        return new Linkset(List.copyOf(contexts));
    }

    /** Serializes this linkset as RFC 9264 {@code application/linkset+json}. */
    public String toJson() {
        var b = new StringBuilder();
        b.append("{\"linkset\":[");
        for (var i = 0; i < linkset.size(); i++) {
            if (i > 0) {
                b.append(',');
            }
            writeContextObject(b, linkset.get(i));
        }
        b.append("]}");
        return b.toString();
    }

    private static void writeContextObject(StringBuilder b, ContextObject ctx) {
        b.append('{');
        var first = true;
        if (ctx.anchor() != null) {
            appendString(b, "anchor");
            b.append(':');
            appendString(b, ctx.anchor().toASCIIString());
            first = false;
        }
        for (var entry : ctx.rels().entrySet()) {
            if (!first) {
                b.append(',');
            }
            first = false;
            appendString(b, entry.getKey().value());
            b.append(":[");
            var targets = entry.getValue();
            for (var i = 0; i < targets.size(); i++) {
                if (i > 0) {
                    b.append(',');
                }
                writeTargetObject(b, targets.get(i));
            }
            b.append(']');
        }
        b.append('}');
    }

    private static void writeTargetObject(StringBuilder b, TargetObject t) {
        b.append('{');
        appendString(b, "href");
        b.append(':');
        appendString(b, t.href().toASCIIString());
        if (t.type() != null) {
            b.append(',');
            appendString(b, "type");
            b.append(':');
            appendString(b, t.type().essence());
        }
        if (!t.hreflang().isEmpty()) {
            b.append(',');
            appendString(b, "hreflang");
            b.append(":[");
            for (var i = 0; i < t.hreflang().size(); i++) {
                if (i > 0) {
                    b.append(',');
                }
                appendString(b, t.hreflang().get(i));
            }
            b.append(']');
        }
        if (t.title() != null) {
            b.append(',');
            appendString(b, "title");
            b.append(':');
            appendString(b, t.title());
        }
        if (!t.titleExtended().isEmpty()) {
            b.append(',');
            appendString(b, "title*");
            b.append(":[");
            for (var i = 0; i < t.titleExtended().size(); i++) {
                if (i > 0) {
                    b.append(',');
                }
                var te = t.titleExtended().get(i);
                b.append('{');
                appendString(b, "value");
                b.append(':');
                appendString(b, te.value());
                b.append(',');
                appendString(b, "language");
                b.append(':');
                appendString(b, te.language());
                b.append('}');
            }
            b.append(']');
        }
        b.append('}');
    }

    private static void appendString(StringBuilder b, String s) {
        b.append('"');
        for (var i = 0; i < s.length(); i++) {
            var c = s.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\b' -> b.append("\\b");
                case '\f' -> b.append("\\f");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) {
                        b.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
                }
            }
        }
        b.append('"');
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Linkset other && linkset.equals(other.linkset);
    }

    @Override
    public int hashCode() {
        return linkset.hashCode();
    }

    @Override
    public String toString() {
        return "Linkset[linkset=" + linkset + "]";
    }

    private static MutableTarget toMutableTarget(Link link) {
        var hreflang = new ArrayList<String>();
        if (link.language() != null) {
            hreflang.add(link.language().toLanguageTag());
        }
        String plainTitle = null;
        var titleExtended = new ArrayList<TitleExtended>();
        if (link.title() != null) {
            var lang = link.title().language();
            if (lang != null) {
                titleExtended.add(new TitleExtended(link.title().value(), lang.toLanguageTag()));
            } else {
                plainTitle = link.title().value();
            }
        }
        return new MutableTarget(link.target(), link.type(), hreflang, plainTitle, titleExtended);
    }

    private static void appendOrMerge(List<MutableTarget> targets, MutableTarget candidate) {
        for (var existing : targets) {
            if (existing.mergeable(candidate)) {
                existing.merge(candidate);
                return;
            }
        }
        targets.add(candidate);
    }

    private static final class MutableContext {
        final URI anchor;
        final Map<Link.Relation, List<MutableTarget>> rels = new LinkedHashMap<>();

        MutableContext(URI anchor) {
            this.anchor = anchor;
        }
    }

    private static final class MutableTarget {
        final URI href;
        final MediaType type;
        final List<String> hreflang;
        String title;
        final List<TitleExtended> titleExtended;

        MutableTarget(URI href, MediaType type, List<String> hreflang, String title, List<TitleExtended> titleExtended) {
            this.href = href;
            this.type = type;
            this.hreflang = hreflang;
            this.title = title;
            this.titleExtended = titleExtended;
        }

        boolean mergeable(MutableTarget other) {
            if (!href.toASCIIString().equals(other.href.toASCIIString())) {
                return false;
            }
            if (!Objects.equals(essenceOf(type), essenceOf(other.type))) {
                return false;
            }
            if (title != null && !title.isEmpty()
                && other.title != null && !other.title.isEmpty()
                && !title.equals(other.title)) {
                return false;
            }
            for (var a : other.titleExtended) {
                for (var b : titleExtended) {
                    if (a.language().equals(b.language()) && !a.value().equals(b.value())) {
                        return false;
                    }
                }
            }
            return true;
        }

        void merge(MutableTarget other) {
            if (title == null || title.isEmpty()) {
                title = other.title;
            }
            for (var lang : other.hreflang) {
                if (!hreflang.contains(lang)) {
                    hreflang.add(lang);
                }
            }
            for (var te : other.titleExtended) {
                if (!titleExtended.contains(te)) {
                    titleExtended.add(te);
                }
            }
        }

        private static String essenceOf(MediaType type) {
            return type == null ? null : type.essence();
        }

        TargetObject toImmutable() {
            return new TargetObject(href, type, hreflang, title, titleExtended);
        }
    }
}
