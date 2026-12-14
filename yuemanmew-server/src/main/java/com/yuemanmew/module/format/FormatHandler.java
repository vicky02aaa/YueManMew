package com.yuemanmew.module.format;

import com.yuemanmew.module.book.enums.BookFormat;

/**
 * Format-handler SPI (strategy extension point). Each implementation handles one
 * {@link BookFormat}; registering a new format only requires adding an implementation
 * class annotated with {@code @Component} — the registry and services stay untouched.
 */
public interface FormatHandler {

    /**
     * The unique book format this handler processes.
     *
     * @return handled format
     */
    BookFormat format();

    /**
     * Ordering hint for same-format candidates (lower runs first).
     *
     * @return order value, default 0
     */
    default int order() {
        return 0;
    }

    /**
     * Processes the book content: extracts metadata, encoding, page counts and
     * optionally produces a transcoded stream.
     *
     * @param context processing context
     * @return processing result
     */
    FormatResult handle(FormatContext context);
}
