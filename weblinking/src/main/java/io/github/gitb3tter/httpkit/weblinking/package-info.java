/**
 * RFC 8288 web links ({@code Link} header), RFC 8187 {@code title*} encoding, and
 * RFC 9264 linksets ({@code application/linkset}, {@code application/linkset+json}).
 * <p>
 * Core types ({@link io.github.gitb3tter.httpkit.weblinking.Link},
 * {@link io.github.gitb3tter.httpkit.weblinking.Links}, and
 * {@link io.github.gitb3tter.httpkit.weblinking.Linkset}) are immutable and serialize
 * URIs via {@link java.net.URI#toASCIIString()}.
 */
package io.github.gitb3tter.httpkit.weblinking;
