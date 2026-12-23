package io.github.gitb3tter.httpkit.mediatype;

import io.github.gitb3tter.httpkit.internal.syntax.HttpSyntax;
import io.github.gitb3tter.httpkit.internal.syntax.QuotedString;
import io.github.gitb3tter.httpkit.internal.syntax.RestrictedName;
import io.github.gitb3tter.httpkit.internal.syntax.SyntaxError;
import io.github.gitb3tter.httpkit.internal.syntax.SyntaxResult;
import io.github.gitb3tter.httpkit.internal.syntax.Token;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Immutable RFC 9110 §8.3.1 media type with canonical (lowercased, sorted) parameters.
 * <p>
 * Use {@link #parse(String)} / {@link #tryParse(String)} for wire strings (which trim
 * OWS before {@code ;} and unquote {@code quoted-string} values), and {@code of(...)}
 * / {@link #withParameter(String, String)} for logical in-memory values.
 */
public record MediaType(Type type, Subtype subtype, Parameters parameters) {

    public enum Part {
        MEDIA_TYPE, TYPE, SUBTYPE, PARAMETERS, PARAMETER, PARAMETER_NAME, PARAMETER_VALUE
    }

    // JSON & Web APIs
    public static final MediaType JSON = of(Type.APPLICATION, Subtype.JSON);
    public static final MediaType PROBLEM_JSON = of(Type.APPLICATION, new Subtype("problem+json"));
    public static final MediaType JSON_PATCH = of(Type.APPLICATION, new Subtype("json-patch+json"));
    public static final MediaType MERGE_PATCH_JSON = of(Type.APPLICATION, new Subtype("merge-patch+json"));
    public static final MediaType SCHEMA_JSON = of(Type.APPLICATION, new Subtype("schema+json"));
    public static final MediaType OPENAPI_JSON = of(Type.APPLICATION, new Subtype("vnd.oai.openapi+json"));

    // Linksets (RFC 9264)
    public static final MediaType LINKSET = of(Type.APPLICATION, Subtype.LINKSET);
    public static final MediaType LINKSET_JSON = of(Type.APPLICATION, Subtype.LINKSET_JSON);

    // Forms / Binary / Docs
    public static final MediaType OCTET_STREAM = of(Type.APPLICATION, new Subtype("octet-stream"));
    public static final MediaType URL_ENCODED = of(Type.APPLICATION, new Subtype("x-www-form-urlencoded"));
    public static final MediaType MULTIPART_FORM = of(Type.MULTIPART, new Subtype("form-data"));
    public static final MediaType XML = of(Type.APPLICATION, new Subtype("xml"));
    public static final MediaType YAML = of(Type.APPLICATION, new Subtype("yaml"));
    public static final MediaType PDF = of(Type.APPLICATION, new Subtype("pdf"));

    // Text
    public static final MediaType HTML = of(Type.TEXT, Subtype.HTML)
        .withParameter(ParameterName.CHARSET, ParameterValue.UTF_8);
    public static final MediaType TEXT_PLAIN = of(Type.TEXT, new Subtype("plain"))
        .withParameter(ParameterName.CHARSET, ParameterValue.UTF_8);
    public static final MediaType TEXT_EVENT_STREAM = of(Type.TEXT, new Subtype("event-stream"));
    public static final MediaType MARKDOWN = of(Type.TEXT, new Subtype("markdown"));
    public static final MediaType CSS = of(Type.TEXT, new Subtype("css"));
    public static final MediaType CSV = of(Type.TEXT, new Subtype("csv"));
    public static final MediaType JAVASCRIPT = of(Type.TEXT, new Subtype("javascript"));

    // Images
    public static final MediaType JPEG = of(Type.IMAGE, new Subtype("jpeg"));
    public static final MediaType PNG = of(Type.IMAGE, new Subtype("png"));
    public static final MediaType SVG = of(Type.IMAGE, new Subtype("svg+xml"));
    public static final MediaType WEBP = of(Type.IMAGE, new Subtype("webp"));

    public MediaType {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(subtype, "subtype");
        if (parameters == null) {
            parameters = Parameters.EMPTY;
        }
    }

    public static MediaType of(Type type, Subtype subtype) {
        return new MediaType(type, subtype, Parameters.EMPTY);
    }

    public static MediaType of(Type type, Subtype subtype, Parameters parameters) {
        return new MediaType(type, subtype, parameters);
    }

    public static MediaType of(String type, String subtype) {
        return new MediaType(new Type(type), new Subtype(subtype), Parameters.EMPTY);
    }

    /** Parses a wire-format RFC 9110 §8.3.1 media type, trimming OWS before {@code ;} and unquoting quoted parameters. */
    public static MediaType parse(String wire) {
        return tryParse(wire).orElseThrow();
    }

    /** Non-throwing variant of {@link #parse(String)}. */
    public static MediaTypeResult<MediaType> tryParse(String wire) {
        if (wire == null) {
            return new MediaTypeResult.Err<>(Part.MEDIA_TYPE, MediaTypeError.Required.INSTANCE, null);
        }
        var typeEnd = wire.indexOf('/');
        if (typeEnd == -1) {
            return new MediaTypeResult.Err<>(Part.MEDIA_TYPE, MediaTypeError.Format.MEDIA_TYPE, wire);
        }
        var semi = wire.indexOf(';');
        var subtypeEnd = semi == -1 ? wire.length() : semi;
        if (subtypeEnd < typeEnd) {
            return new MediaTypeResult.Err<>(Part.MEDIA_TYPE, MediaTypeError.Format.MEDIA_TYPE, wire);
        }
        var typeRaw = wire.substring(0, typeEnd);
        var subtypeRaw = HttpSyntax.trimOWS(wire.substring(typeEnd + 1, subtypeEnd));
        var parametersRaw = wire.substring(subtypeEnd);
        return Type.tryParse(typeRaw)
            .flatMap(type -> Subtype.tryParse(subtypeRaw)
                .flatMap(subtype -> Parameters.tryParse(parametersRaw)
                    .map(params -> new MediaType(type, subtype, params))));
    }

    /**
     * RFC 6838 §4.2:
     * type-name = restricted-name
     */
    public record Type(String value) {

        public static final Type TEXT = new Type("text");
        public static final Type APPLICATION = new Type("application");
        public static final Type IMAGE = new Type("image");
        public static final Type MULTIPART = new Type("multipart");

        public Type {
            Objects.requireNonNull(value, "value");
            value = switch (RestrictedName.tryParse(value)) {
                case SyntaxResult.Ok<RestrictedName>(var name) -> name.value().toLowerCase(Locale.ROOT);
                case SyntaxResult.Err<RestrictedName>(var kind, var error, var input) ->
                    throw new MediaTypeException(Part.TYPE, mapError(error), input);
            };
        }

        public static MediaTypeResult<Type> tryParse(String value) {
            return switch (RestrictedName.tryParse(value)) {
                case SyntaxResult.Ok<RestrictedName>(var name) ->
                    new MediaTypeResult.Ok<>(new Type(name.value()));
                case SyntaxResult.Err<RestrictedName>(var kind, var error, var input) ->
                    new MediaTypeResult.Err<>(Part.TYPE, mapError(error), input);
            };
        }

        @Override
        public String toString() {
            return value;
        }
    }

    /**
     * RFC 6838 §4.2:
     * subtype-name = restricted-name
     */
    public record Subtype(String value) {
        public static final Subtype HTML = new Subtype("html");
        public static final Subtype JSON = new Subtype("json");
        public static final Subtype LINKSET = new Subtype("linkset");
        public static final Subtype LINKSET_JSON = new Subtype("linkset+json");

        public Subtype {
            Objects.requireNonNull(value, "value");
            value = switch (RestrictedName.tryParse(value)) {
                case SyntaxResult.Ok<RestrictedName>(var name) -> name.value().toLowerCase(Locale.ROOT);
                case SyntaxResult.Err<RestrictedName>(var kind, var error, var input) ->
                    throw new MediaTypeException(Part.SUBTYPE, mapError(error), input);
            };
        }

        public static MediaTypeResult<Subtype> tryParse(String value) {
            return switch (RestrictedName.tryParse(value)) {
                case SyntaxResult.Ok<RestrictedName>(var name) ->
                    new MediaTypeResult.Ok<>(new Subtype(name.value()));
                case SyntaxResult.Err<RestrictedName>(var kind, var error, var input) ->
                    new MediaTypeResult.Err<>(Part.SUBTYPE, mapError(error), input);
            };
        }

        @Override
        public String toString() {
            return value;
        }
    }

    public record Parameters(Map<ParameterName, ParameterValue> value) {

        public static final Parameters EMPTY = new Parameters(Map.of());

        public Parameters {
            Objects.requireNonNull(value, "value");
            var sorted = new TreeMap<ParameterName, ParameterValue>();
            for (var entry : value.entrySet()) {
                var key = Objects.requireNonNull(entry.getKey(), "name");
                var val = Objects.requireNonNull(entry.getValue(), "value");
                if (ParameterName.CHARSET.equals(key)) {
                    val = new ParameterValue(val.value.toUpperCase(Locale.ROOT));
                }
                sorted.put(key, val);
            }
            value = Collections.unmodifiableMap(sorted);
        }

        public static Parameters of(Map<ParameterName, ParameterValue> value) {
            return new Parameters(value);
        }

        public static Parameters parse(String wire) {
            return tryParse(wire).orElseThrow();
        }

        public static MediaTypeResult<Parameters> tryParse(String wire) {
            if (wire == null) {
                return new MediaTypeResult.Err<>(Part.PARAMETERS, MediaTypeError.Required.INSTANCE, null);
            }
            return switch (HttpSyntax.splitList(wire, ';')) {
                case SyntaxResult.Err(var kind, var error, var input) ->
                    new MediaTypeResult.Err<>(Part.PARAMETERS, mapError(error), input);
                case SyntaxResult.Ok(var segments) -> parseAll(segments);
            };
        }

        /** Returns a copy with {@code name} set to {@code value}, replacing any existing entry with the same name. */
        public Parameters with(ParameterName name, ParameterValue value) {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(value, "value");
            var copy = new TreeMap<>(this.value);
            copy.put(name, value);
            return new Parameters(copy);
        }

        public Parameters with(String name, String value) {
            return with(new ParameterName(name), new ParameterValue(value));
        }

        public Optional<ParameterValue> get(ParameterName name) {
            return Optional.ofNullable(value.get(name));
        }

        public boolean isEmpty() {
            return value.isEmpty();
        }

        /** Formats parameters per RFC 9110 §5.6.6, quoting and escaping non-token values. */
        @Override
        public String toString() {
            if (value.isEmpty()) return "";
            var out = new StringBuilder();
            for (var entry : value.entrySet()) {
                out.append(entry.getKey()).append('=').append(entry.getValue().format()).append("; ");
            }
            out.setLength(out.length() - 2);
            return out.toString();
        }

        private static MediaTypeResult<Parameters> parseAll(List<String> segments) {
            var map = new TreeMap<ParameterName, ParameterValue>();
            for (String segment : segments) {
                switch (parseEntry(segment)) {
                    case MediaTypeResult.Err(var part, var err, var input) -> {
                        return new MediaTypeResult.Err<>(part, err, input);
                    }
                    case MediaTypeResult.Ok(var entry) -> {
                        var name = entry.getKey();
                        if (map.putIfAbsent(name, entry.getValue()) != null) {
                            return new MediaTypeResult.Err<>(
                                Part.PARAMETER_NAME,
                                new MediaTypeError.Conflict("duplicate parameter: " + name.value()),
                                name.value()
                            );
                        }
                    }
                }
            }
            return new MediaTypeResult.Ok<>(new Parameters(map));
        }

        private static MediaTypeResult<Map.Entry<ParameterName, ParameterValue>> parseEntry(String segment) {
            int eq = segment.indexOf('=');
            if (eq == -1) {
                return new MediaTypeResult.Err<>(Part.PARAMETER, new MediaTypeError.Format("parameter"), segment);
            }
            return ParameterName.tryParse(segment.substring(0, eq))
                .flatMap(name -> ParameterValue.tryParse(segment.substring(eq + 1))
                    .map(val -> Map.entry(name, val)));
        }
    }

    /**
     * RFC 9110 §5.6.6:
     * parameter-name = token
     */
    public record ParameterName(String value) implements Comparable<ParameterName> {

        public static final ParameterName CHARSET = new ParameterName("charset");

        public ParameterName {
            Objects.requireNonNull(value, "value");
            value = switch (Token.tryParse(value)) {
                case SyntaxResult.Ok<Token>(var token) -> token.value().toLowerCase(Locale.ROOT);
                case SyntaxResult.Err<Token>(var kind, var error, var input) ->
                    throw new MediaTypeException(Part.PARAMETER_NAME, mapError(error), input);
            };
        }

        public static MediaTypeResult<ParameterName> tryParse(String value) {
            return switch (Token.tryParse(value)) {
                case SyntaxResult.Ok<Token>(var token) ->
                    new MediaTypeResult.Ok<>(new ParameterName(token.value()));
                case SyntaxResult.Err<Token>(var kind, var error, var input) ->
                    new MediaTypeResult.Err<>(Part.PARAMETER_NAME, mapError(error), input);
            };
        }

        @Override
        public int compareTo(ParameterName other) {
            return this.value.compareTo(other.value);
        }

        @Override
        public String toString() {
            return value;
        }
    }

    /**
     * RFC 9110 §5.6.6:
     * parameter-value = ( token / quoted-string )
     */
    public record ParameterValue(String value) {

        public static final ParameterValue UTF_8 = new ParameterValue(StandardCharsets.UTF_8.name());

        static final MediaTypeError ERROR = new MediaTypeError.Format("parameter-value");

        public ParameterValue {
            Objects.requireNonNull(value, "value");
            var err = validateLogical(value);
            if (err != null) {
                throw new MediaTypeException(Part.PARAMETER_VALUE, err, value);
            }
        }

        /** Validates an unquoted, unescaped logical value (RFC 9110 §5.6.4 quotable chars; non-empty). */
        public static MediaTypeResult<ParameterValue> tryOf(String value) {
            var err = validateLogical(value);
            if (err != null) {
                return new MediaTypeResult.Err<>(Part.PARAMETER_VALUE, err, value);
            }
            return new MediaTypeResult.Ok<>(new ParameterValue(value));
        }

        /** Parses a wire-format RFC 9110 §5.6.6 parameter value ({@code token / quoted-string}), unquoting if quoted. */
        public static MediaTypeResult<ParameterValue> tryParse(String wire) {
            if (wire == null) {
                return new MediaTypeResult.Err<>(Part.PARAMETER_VALUE, MediaTypeError.Required.INSTANCE, null);
            }
            if (wire.isEmpty()) {
                return new MediaTypeResult.Err<>(Part.PARAMETER_VALUE, MediaTypeError.NotBlank.INSTANCE, wire);
            }
            if (Token.tryParse(wire) instanceof SyntaxResult.Ok<Token>) {
                return new MediaTypeResult.Ok<>(new ParameterValue(wire));
            }
            if (wire.charAt(0) == '"') {
                return switch (QuotedString.tryParse(wire)) {
                    case SyntaxResult.Err<QuotedString>(var kind, var error, var input) ->
                        new MediaTypeResult.Err<>(Part.PARAMETER_VALUE, mapError(error), input);
                    case SyntaxResult.Ok<QuotedString>(var qs) -> tryOf(qs.unquote());
                };
            }
            return new MediaTypeResult.Err<>(Part.PARAMETER_VALUE, ERROR, wire);
        }

        private static MediaTypeError validateLogical(String value) {
            if (value == null) return MediaTypeError.Required.INSTANCE;
            if (value.isEmpty()) return MediaTypeError.NotBlank.INSTANCE;
            if (!HttpSyntax.isQuotable(value)) {
                return ERROR;
            }
            return null;
        }

        String format() {
            if (Token.tryParse(value) instanceof SyntaxResult.Ok<Token>) {
                return value;
            }
            return '"' + HttpSyntax.quoteEscape(value) + '"';
        }

        /** Returns the raw unquoted, unescaped logical value (see {@link Parameters#toString()} for wire formatting). */
        @Override
        public String toString() {
            return value;
        }
    }

    public MediaType withParameter(ParameterName name, ParameterValue value) {
        return new MediaType(type, subtype, parameters.with(name, value));
    }

    public MediaType withParameter(String name, String value) {
        return withParameter(new ParameterName(name), new ParameterValue(value));
    }

    /** Returns {@code type/subtype} without parameters. */
    public String essence() {
        return type.toString() + "/" + subtype.toString();
    }

    @Override
    public String toString() {
        var out = essence();
        if (!parameters.isEmpty()) {
            out += "; " + parameters;
        }
        return out;
    }

    private static MediaTypeError mapError(SyntaxError error) {
        return switch (error) {
            case SyntaxError.Null() -> MediaTypeError.Required.INSTANCE;
            case SyntaxError.Empty() -> MediaTypeError.NotBlank.INSTANCE;
            case SyntaxError.TooShort(var limit, var actual) -> new MediaTypeError.MinLength(limit, actual);
            case SyntaxError.TooLong(var limit, var actual) -> new MediaTypeError.MaxLength(limit, actual);
            case SyntaxError.InvalidFirstChar(var actual) -> new MediaTypeError.InvalidChar(actual, 0);
            case SyntaxError.InvalidChar(var actual, var index) -> new MediaTypeError.InvalidChar(actual, index);
        };
    }
}
