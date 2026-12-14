package com.yuemanmew.module.metadata;

/**
 * Metadata extraction extension point (strategy). Implementations parse the raw
 * book content and report metadata for the shelf and reader; phase 1 ships the
 * EPUB extractor, later formats plug in without touching the service layer.
 */
public interface MetadataExtractor {

    /**
     * The book format this extractor supports.
     *
     * @return supported format
     */
    com.yuemanmew.module.book.enums.BookFormat format();

    /**
     * Extracts metadata from the raw content.
     *
     * @param content fresh content stream (consumed by the implementation)
     * @return extracted metadata
     * @throws com.yuemanmew.common.exception.BizException FILE_TYPE_INVALID on structural failure
     */
    com.yuemanmew.module.metadata.entity.BookMetadata extract(java.io.InputStream content);
}
