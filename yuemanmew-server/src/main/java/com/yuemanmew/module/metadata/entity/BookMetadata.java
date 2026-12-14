package com.yuemanmew.module.metadata.entity;

import lombok.Data;

/**
 * Metadata extracted from raw book content. {@code spineCount} (EPUB) and
 * {@code chapterCount} (EPUB NCX / TXT regex) may be null when the source does
 * not carry the information.
 */
@Data
public class BookMetadata {

    /** Extracted title or null. */
    private String title;

    /** Extracted author or null. */
    private String author;

    /** EPUB spine itemref count or null. */
    private Integer spineCount;

    /** Chapter count (EPUB NCX navPoints / TXT 第X章 regex) or null. */
    private Integer chapterCount;

    /**
     * Creates an empty metadata holder.
     *
     * @return empty metadata
     */
    public static BookMetadata empty() {
        return new BookMetadata();
    }
}
