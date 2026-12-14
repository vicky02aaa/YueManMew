package com.yuemanmew.module.reader.service;

/**
 * Parsed single-segment byte range (closed interval, already clamped to file size).
 *
 * @param start zero-based start offset (inclusive)
 * @param end   end offset (inclusive, clamped to totalSize-1)
 */
public record RangeSpec(long start, long end) {

    /** @return number of bytes this range spans */
    public long length() {
        return end - start + 1;
    }
}
