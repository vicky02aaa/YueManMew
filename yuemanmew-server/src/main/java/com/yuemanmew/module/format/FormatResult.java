package com.yuemanmew.module.format;

import java.io.InputStream;

/**
 * Result of a format handler run. In phase 1 (U1) no handlers are registered, so the
 * service uses {@link #empty()}; phase 2 fills the fields per format.
 */
public class FormatResult {

    private String title;
    private String author;
    private String encoding;
    private Integer pageCount;
    private InputStream transcodedContent;
    private long transcodedSize;

    /**
     * Creates an empty result (no metadata, original content stored as-is).
     *
     * @return empty result
     */
    public static FormatResult empty() {
        return new FormatResult();
    }

    /** @return extracted title or null */
    public String getTitle() {
        return title;
    }

    /**
     * Sets the extracted title.
     *
     * @param title extracted title
     * @return this
     */
    public FormatResult withTitle(String title) {
        this.title = title;
        return this;
    }

    /** @return extracted author or null */
    public String getAuthor() {
        return author;
    }

    /**
     * Sets the extracted author.
     *
     * @param author extracted author
     * @return this
     */
    public FormatResult withAuthor(String author) {
        this.author = author;
        return this;
    }

    /** @return detected original encoding (TXT) or null */
    public String getEncoding() {
        return encoding;
    }

    /**
     * Sets the detected original encoding.
     *
     * @param encoding encoding name
     * @return this
     */
    public FormatResult withEncoding(String encoding) {
        this.encoding = encoding;
        return this;
    }

    /** @return page count (PDF) / chapter count (EPUB/TXT) or null */
    public Integer getPageCount() {
        return pageCount;
    }

    /**
     * Sets the page/chapter count.
     *
     * @param pageCount count
     * @return this
     */
    public FormatResult withPageCount(Integer pageCount) {
        this.pageCount = pageCount;
        return this;
    }

    /** @return transcoded replacement stream or null when the original content is kept */
    public InputStream getTranscodedContent() {
        return transcodedContent;
    }

    /** @return byte size of the transcoded content (meaningful only when transcoded) */
    public long getTranscodedSize() {
        return transcodedSize;
    }

    /**
     * Attaches a transcoded replacement stream.
     *
     * @param transcodedContent replacement stream
     * @param transcodedSize    replacement byte size
     * @return this
     */
    public FormatResult withTranscodedContent(InputStream transcodedContent, long transcodedSize) {
        this.transcodedContent = transcodedContent;
        this.transcodedSize = transcodedSize;
        return this;
    }
}
