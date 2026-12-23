/**
 * <strong>Internal &mdash; not public API.</strong>
 * <p>
 * Syntax helpers (RFC 9110 token / quoted-string, RFC 6838 restricted-name,
 * RFC 8187 percent-encoding) shared by the httpkit modules.
 * <p>
 * The JPMS module descriptor exports this package only to httpkit modules, so
 * modular consumers cannot access it. On the classpath (e.g. typical Spring Boot
 * applications) the module system does not enforce this; the package may still
 * change or disappear without notice in any release.
 */
package io.github.gitb3tter.httpkit.internal.syntax;
