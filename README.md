# httpkit-java

[![CI](https://github.com/gitB3tter/httpkit-java/actions/workflows/ci.yml/badge.svg)](https://github.com/gitB3tter/httpkit-java/actions/workflows/ci.yml)
[![Java](https://img.shields.io/badge/Java-21+-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

RFC-aligned HTTP semantics helpers for Java. (Go version: [`github.com/gitB3tter/httpkit`](https://github.com/gitB3tter/httpkit))

> **v0.1 — Early Release:** Not yet published; breaking changes possible before `v1.0`.

## Modules

| Artifact                  | Scope                          | Summary                                                                                                                                           |
|---------------------------|--------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------|
| `httpkit-weblinking`      | RFC 8288, RFC 8187, RFC 9264   | Typed, immutable `Link` values; `Link` header (with byte budget and fallback), `application/linkset` and `application/linkset+json` serialization |
| `httpkit-mediatype`       | RFC 9110 §8.3.1, RFC 6838 §4.2 | Validated media type value objects with canonical (lowercased, sorted) parameters                                                                 |
| `httpkit-internal-syntax` | RFC 9110 §5.6, RFC 8187 §3.2.1 | Shared syntax helpers. **Internal, not public API** (see below)                                                                                   |

## Design

- **Immutable value types:** records and sealed interfaces; validation happens at construction.
- **RFC-alignment:** parsing and formatting follow the relevant RFC ABNF rules.
- **Zero runtime dependencies:** JDK only.
- **JPMS modules:** every artifact ships a `module-info.java`.
- **Java 21+.**

## Install

Group ID `io.github.gitb3tter`, version `0.1.0-SNAPSHOT` (build locally with `./mvnw install` for now).

```xml
<dependency>
    <groupId>io.github.gitb3tter</groupId>
    <artifactId>httpkit-weblinking</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

`httpkit-mediatype` comes along transitively.

## Example

```java
import io.github.gitb3tter.httpkit.mediatype.MediaType;
import io.github.gitb3tter.httpkit.weblinking.Link;
import io.github.gitb3tter.httpkit.weblinking.Links;

import java.net.URI;
import java.util.Locale;

var links = Links.of(
    Link.of(Link.Relation.SELF, URI.create("https://example.org/books?page=2")),
    Link.of(Link.Relation.NEXT, URI.create("https://example.org/books?page=3")),
    Link.of(Link.Relation.DESCRIBEDBY, URI.create("https://example.org/books.schema.json"))
        .withType(MediaType.JSON)
        .withTitle("Bücher-Schema", Locale.GERMAN)
);

// RFC 8288 Link header value, capped at DEFAULT_MAX_HEADER_BYTES (2 KiB)
String header = links.headerUpTo(Links.DEFAULT_MAX_HEADER_BYTES).value();

// RFC 9264 application/linkset+json
String json = links.linksetJson();
```

`header` (line breaks added for readability):

```http
<https://example.org/books?page=2>; rel="self",
<https://example.org/books?page=3>; rel="next",
<https://example.org/books.schema.json>; rel="describedby"; type="application/json"; title*=UTF-8'de'B%C3%BCcher-Schema
```

`json`:

```json
{
    "linkset": [
        {
            "self": [
                {
                    "href": "https://example.org/books?page=2"
                }
            ],
            "next": [
                {
                    "href": "https://example.org/books?page=3"
                }
            ],
            "describedby": [
                {
                    "href": "https://example.org/books.schema.json",
                    "type": "application/json",
                    "title*": [
                        {
                            "value": "Bücher-Schema",
                            "language": "de"
                        }
                    ]
                }
            ]
        }
    ]
}
```

## Internal module

`httpkit-internal-syntax` exports its package **only** to the httpkit modules (`exports … to …` in its
`module-info.java`), so modular applications cannot use it. On the classpath, as in most Spring Boot applications, the
module system doesn't enforce this. Don't depend on `io.github.gitb3tter.httpkit.internal.syntax`: it may change or
disappear in any release.

## Build

Requires a JDK 21+ (a JRE alone is not enough):

```bash
./mvnw verify
```

## License

[MIT](LICENSE)
