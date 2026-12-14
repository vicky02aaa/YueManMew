package com.yuemanmew.module.reader.service;

/**
 * Metadata of an opened book content: HTTP Content-Type and stored byte size.
 *
 * @param contentType HTTP Content-Type value (TXT already UTF-8)
 * @param totalSize   stored (post-transcode) file byte size
 */
public record ContentMeta(String contentType, long totalSize) {
}
