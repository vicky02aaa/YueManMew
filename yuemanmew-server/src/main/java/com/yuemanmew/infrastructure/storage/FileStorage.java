package com.yuemanmew.infrastructure.storage;

import java.io.InputStream;

/**
 * Storage abstraction for book content files. The phase 1 implementation is
 * {@code LocalDiskStorage}; phase 5+ may swap in S3/OSS without touching callers.
 *
 * <p>Contract (Docs/08 §7-2): file names are server-generated UUIDs unrelated to the
 * original name; {@code openStream(uuid, start, end)} uses closed-interval semantics
 * where {@code end < 0} means "to end of file", consistent with {@code Content-Range}.</p>
 */
public interface FileStorage {

    /**
     * Persists the given content under a fresh UUID file name.
     *
     * @param content        content stream (consumed by the implementation)
     * @param originalFileName original name, kept out of the file system for privacy
     * @return stored reference with uuid and byte size
     */
    StoredFile save(InputStream content, String originalFileName);

    /**
     * Opens a bounded byte-range stream over the stored content.
     *
     * @param uuid  stored file uuid
     * @param start zero-based start offset (inclusive)
     * @param end   end offset (inclusive); negative means "to end of file";
     *              values beyond file size are clamped to size-1
     * @return stream of exactly {@code end - start + 1} bytes; caller must close
     */
    InputStream openStream(String uuid, long start, long end);

    /**
     * Deletes the stored content. Missing files are tolerated (idempotent).
     *
     * @param uuid stored file uuid
     */
    void delete(String uuid);

    /**
     * Checks whether the stored content exists.
     *
     * @param uuid stored file uuid
     * @return true when present on the storage backend
     */
    boolean exists(String uuid);
}
