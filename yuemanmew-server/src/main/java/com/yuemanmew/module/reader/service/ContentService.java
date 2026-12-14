package com.yuemanmew.module.reader.service;

/**
 * Content distribution service: resolves a book uuid to storage content metadata
 * and opens byte-range streams (Docs/08 B32/B33 — crosses modules via BookService
 * and delegates persistence-level streams to FileStorage).
 */
public interface ContentService {

    /**
     * Opens book metadata for content serving.
     *
     * @param uuid business uuid
     * @return content type decision and total stored byte size
     * @throws com.yuemanmew.common.exception.BizException BOOK_NOT_FOUND when the uuid is unknown
     */
    ContentMeta open(String uuid);

    /**
     * Opens a byte-range stream over the stored (possibly transcoded) content.
     *
     * @param uuid  business uuid (equal to the storage key)
     * @param start zero-based start offset (inclusive)
     * @param end   end offset (inclusive; negative means to end of file)
     * @return bounded content stream; caller must close
     */
    java.io.InputStream openStream(String uuid, long start, long end);
}
