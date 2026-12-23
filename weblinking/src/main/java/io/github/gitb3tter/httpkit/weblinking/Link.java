package io.github.gitb3tter.httpkit.weblinking;

import io.github.gitb3tter.httpkit.internal.syntax.HttpSyntax;
import io.github.gitb3tter.httpkit.mediatype.MediaType;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable RFC 8288 web link.
 * <p>
 * {@code rel} and {@code target} are required; {@code context} (RFC 8288 {@code anchor}),
 * {@code type}, {@code language} ({@code hreflang}), and {@code title} may be {@code null}.
 */
public record Link(Relation rel, URI target, URI context, MediaType type, Locale language, Title title) {

    public enum Part {
        REL, TARGET, CONTEXT, TYPE, TITLE, LANGUAGE, TITLE_LANGUAGE
    }
    public Link {
        Objects.requireNonNull(rel, "rel");
        Objects.requireNonNull(target, "target");
        if (language != null && language.getLanguage().isEmpty()) {
            throw new LinkException(Part.LANGUAGE, LinkError.Format.INVALID_LANGUAGE, null);
        }
    }

    public static Link of(Relation rel, URI target) {
        return new Link(rel, target, null, null, null, null);
    }

    /** RFC 8288 §2.1 link relation: either a registered token or an absolute extension URI. */
    public sealed interface Relation permits Relation.Registered, Relation.Extension {

        // Navigation & Pagination (RFC 8288 / RFC 5005)
        Registered SELF = new Registered("self");
        Registered FIRST = new Registered("first");
        Registered PREV = new Registered("prev");
        Registered NEXT = new Registered("next");
        Registered LAST = new Registered("last");
        Registered UP = new Registered("up");
        Registered START = new Registered("start");
        Registered INDEX = new Registered("index");
        Registered CANONICAL = new Registered("canonical");
        Registered ALTERNATE = new Registered("alternate");

        // Resource / Metadata / Description
        Registered ABOUT = new Registered("about");
        Registered ITEM = new Registered("item");
        Registered COLLECTION = new Registered("collection");
        Registered DESCRIBEDBY = new Registered("describedby");
        Registered DESCRIBES = new Registered("describes");
        Registered AUTHOR = new Registered("author");
        Registered LICENSE = new Registered("license");
        Registered RELATED = new Registered("related");
        Registered TYPE = new Registered("type");
        Registered PROFILE = new Registered("profile");
        Registered VERSION_HISTORY = new Registered("version-history");
        Registered LATEST_VERSION = new Registered("latest-version");

        // Editing / Forms / Search
        Registered EDIT = new Registered("edit");
        Registered EDIT_FORM = new Registered("edit-form");
        Registered EDIT_MEDIA = new Registered("edit-media");
        Registered CREATE_FORM = new Registered("create-form");
        Registered SEARCH = new Registered("search");

        // Linkset (RFC 9264) & Web APIs
        Registered LINKSET = new Registered("linkset");
        Registered SERVICE_DESC = new Registered("service-desc");
        Registered SERVICE_DOC = new Registered("service-doc");
        Registered SERVICE_META = new Registered("service-meta");
        Registered STATUS = new Registered("status");
        Registered CITE_AS = new Registered("cite-as");
        Registered ARCHIVES = new Registered("archives");
        Registered WORKING_COPY = new Registered("working-copy");

        String value();

        /** Parses a registered relation token or absolute extension URI. */
        static Relation parse(String raw) {
            return tryParse(raw).orElseThrow();
        }

        /** Non-throwing variant of {@link #parse(String)}. */
        static LinkResult<Relation> tryParse(String raw) {
            if (raw == null) {
                return new LinkResult.Err<>(Part.REL, LinkError.Required.INSTANCE, null);
            }
            if (raw.isEmpty()) {
                return new LinkResult.Err<>(Part.REL, LinkError.NotBlank.INSTANCE, raw);
            }
            if (Registered.isValid(raw)) {
                return new LinkResult.Ok<>(new Registered(raw));
            }
            try {
                var uri = URI.create(raw);
                if (uri.isAbsolute()) {
                    return new LinkResult.Ok<>(new Extension(uri));
                }
            } catch (IllegalArgumentException ignored) {
                // fall through to invalid format error
            }
            return new LinkResult.Err<>(
                Part.REL,
                new LinkError.OneOf(List.of(
                    new LinkError.Pattern("[a-z][a-z0-9.-]*"),
                    new LinkError.Format("uri")
                )),
                raw
            );
        }

        record Registered(String value) implements Relation {
            private static final Pattern REG_REL = Pattern.compile("[a-z][a-z0-9.-]*");

            public Registered {
                Objects.requireNonNull(value, "value");
                var error = validate(value);
                if (error != null) {
                    throw new LinkException(Part.REL, error, value);
                }
            }

            public static LinkResult<Registered> tryParse(String value) {
                var error = validate(value);
                if (error != null) {
                    return new LinkResult.Err<>(Part.REL, error, value);
                }
                return new LinkResult.Ok<>(new Registered(value));
            }

            private static LinkError validate(String value) {
                if (value == null) return LinkError.Required.INSTANCE;
                if (value.isEmpty()) return LinkError.NotBlank.INSTANCE;
                if (!isValid(value)) {
                    return new LinkError.Pattern("[a-z][a-z0-9.-]*");
                }
                return null;
            }

            private static boolean isValid(String value) {
                return REG_REL.matcher(value).matches();
            }

            @Override
            public String toString() {
                return value;
            }
        }

        /** Absolute extension relation URI (RFC 8288 §2.1.2). Equality is case-insensitive on ASCII form. */
        record Extension(URI uri) implements Relation {
            public Extension {
                Objects.requireNonNull(uri, "uri");
                var error = validate(uri);
                if (error != null) {
                    throw new LinkException(Part.REL, error, uri.toString());
                }
            }

            public static LinkResult<Extension> tryOf(URI uri) {
                var error = validate(uri);
                if (error != null) {
                    return new LinkResult.Err<>(Part.REL, error, uri == null ? null : uri.toString());
                }
                return new LinkResult.Ok<>(new Extension(uri));
            }

            private static LinkError validate(URI uri) {
                if (uri == null) return LinkError.Required.INSTANCE;
                if (!uri.isAbsolute()) {
                    return new LinkError.Format("uri");
                }
                return null;
            }

            @Override
            public String value() {
                return uri.toASCIIString();
            }

            @Override
            public boolean equals(Object other) {
                return other instanceof Extension(URI otherUri)
                    && uri.toASCIIString().toLowerCase(Locale.ROOT)
                    .equals(otherUri.toASCIIString().toLowerCase(Locale.ROOT));
            }

            @Override
            public int hashCode() {
                return uri.toASCIIString().toLowerCase(Locale.ROOT).hashCode();
            }

            @Override
            public String toString() {
                return uri.toASCIIString();
            }
        }
    }

    /**
     * Link title. {@code language} may be {@code null} (rejects {@link Locale#ROOT}).
     * Emitted as ASCII {@code title="..."} when unlocalized and quotable, or RFC 8187 {@code title*=UTF-8'...'} otherwise.
     */
    public record Title(String value, Locale language) {
        public Title {
            Objects.requireNonNull(value, "value");
            if (value.isEmpty()) {
                throw new LinkException(Part.TITLE, LinkError.NotBlank.INSTANCE, value);
            }
            if (language != null && language.getLanguage().isEmpty()) {
                throw new LinkException(Part.TITLE_LANGUAGE, LinkError.Format.INVALID_LANGUAGE, null);
            }
        }

        public static Title of(String value) {
            return new Title(value, null);
        }

        public static LinkResult<Title> tryOf(String value) {
            return tryOf(value, null);
        }

        public static LinkResult<Title> tryOf(String value, Locale language) {
            if (value == null) {
                return new LinkResult.Err<>(Part.TITLE, LinkError.Required.INSTANCE, null);
            }
            if (value.isEmpty()) {
                return new LinkResult.Err<>(Part.TITLE, LinkError.NotBlank.INSTANCE, value);
            }
            if (language != null && language.getLanguage().isEmpty()) {
                return new LinkResult.Err<>(Part.TITLE_LANGUAGE, LinkError.Format.INVALID_LANGUAGE, null);
            }
            return new LinkResult.Ok<>(new Title(value, language));
        }
    }

    public Link withContext(URI context) {
        Objects.requireNonNull(context, "context");
        return new Link(rel, target, context, type, language, title);
    }

    public Link withType(MediaType type) {
        Objects.requireNonNull(type, "type");
        return new Link(rel, target, context, type, language, title);
    }

    public Link withLanguage(Locale language) {
        Objects.requireNonNull(language, "language");
        return new Link(rel, target, context, type, language, title);
    }

    public Link withTitle(Title title) {
        Objects.requireNonNull(title, "title");
        return new Link(rel, target, context, type, language, title);
    }

    /** Convenience overload for {@link #withTitle(Title)} with no language tag. */
    public Link withTitle(String value) {
        return withTitle(Title.of(value));
    }

    /** Convenience overload for {@link #withTitle(Title)}; {@code language} may be {@code null}. */
    public Link withTitle(String value, Locale language) {
        return withTitle(new Title(value, language));
    }

    @Override
    public String toString() {
        return toStringWithSeparator("; ");
    }

    String toStringWithSeparator(String sep) {
        var b = new StringBuilder();
        b.append('<').append(target.toASCIIString()).append('>');
        if (context != null) {
            var ctx = context.toASCIIString();
            if (!ctx.isEmpty()) {
                b.append(sep).append("anchor=\"").append(ctx).append('"');
            }
        }
        b.append(sep).append("rel=\"").append(rel.value()).append('"');
        if (type != null) {
            b.append(sep).append("type=\"").append(type.essence()).append('"');
        }
        if (language != null) {
            b.append(sep).append("hreflang=\"").append(language.toLanguageTag()).append('"');
        }
        if (title != null) {
            b.append(sep);
            if (HttpSyntax.isAsciiQuotable(title.value()) && title.language() == null) {
                b.append("title=\"").append(HttpSyntax.quoteEscape(title.value())).append('"');
            } else {
                b.append("title*=").append(StandardCharsets.UTF_8.name()).append('\'');
                if (title.language() != null) {
                    b.append(title.language().toLanguageTag());
                }
                b.append('\'').append(HttpSyntax.percentEncode(title.value()));
            }
        }
        return b.toString();
    }
}
