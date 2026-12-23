/**
 * Internal syntax helpers shared by httpkit modules. <strong>Not public API</strong>:
 * exported only to httpkit modules; may change or disappear in any release.
 */
module io.github.gitb3tter.httpkit.internal.syntax {
    exports io.github.gitb3tter.httpkit.internal.syntax
            to io.github.gitb3tter.httpkit.mediatype,
               io.github.gitb3tter.httpkit.weblinking;
}
