package io.github.gitb3tter.httpkit.weblinking;

import java.util.List;

public sealed interface LinkError permits
    LinkError.Required,
    LinkError.NotBlank,
    LinkError.Pattern,
    LinkError.Format,
    LinkError.OneOf {

    record Required() implements LinkError {
        public static final Required INSTANCE = new Required();
    }

    record NotBlank() implements LinkError {
        public static final NotBlank INSTANCE = new NotBlank();
    }

    record Pattern(String pattern) implements LinkError {
    }

    record Format(String format) implements LinkError {
        public static final Format INVALID_LANGUAGE = new LinkError.Format("bcp47-language-tag");
    }

    record OneOf(List<LinkError> errors) implements LinkError {
    }
}
