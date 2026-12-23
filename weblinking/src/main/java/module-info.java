/**
 * RFC 8288 web links ({@code Link} header), RFC 8187 {@code title*} encoding and
 * RFC 9264 linksets ({@code application/linkset}, {@code application/linkset+json}).
 */
module io.github.gitb3tter.httpkit.weblinking {
    // Link#type() exposes MediaType, so consumers need to read the mediatype module too
    requires transitive io.github.gitb3tter.httpkit.mediatype;
    requires io.github.gitb3tter.httpkit.internal.syntax;

    exports io.github.gitb3tter.httpkit.weblinking;
}
