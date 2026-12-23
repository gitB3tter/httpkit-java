/**
 * Validated RFC 9110 §8.3.1 / §5.6.6 and RFC 6838 §4.2 media type value objects.
 * <p>
 * Use {@code parse(String)} / {@code tryParse(String)} for untrusted wire strings
 * (trims OWS before {@code ;}, unquotes RFC 9110 {@code quoted-string} values), and
 * {@code of(...)} for structured or logical in-memory values. Type, subtype, and
 * parameter names are lowercased; parameters are sorted by name; {@code charset}
 * values are uppercased.
 */
package io.github.gitb3tter.httpkit.mediatype;
