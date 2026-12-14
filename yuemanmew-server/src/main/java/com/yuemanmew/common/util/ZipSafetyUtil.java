package com.yuemanmew.common.util;

import com.yuemanmew.common.config.StorageProperties;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Zip bomb protection for zip-based containers (EPUB/CBZ), enforcing the five rules of
 * Docs/01 §9.5 with thresholds coming from {@link StorageProperties} (so tests can scale
 * them down without materializing 500MB payloads):
 *
 * <ol>
 *   <li>entry count upper bound;</li>
 *   <li>total uncompressed size upper bound (streaming counted, never trusting declared sizes);</li>
 *   <li>per-entry compression ratio above threshold and beyond the suspicious size floor;</li>
 *   <li>absolute / drive-letter / {@code ..} traversal entry names rejected;</li>
 *   <li>nesting depth of zip-in-zip limited to two layers.</li>
 * </ol>
 *
 * <p>Declared sizes are never trusted: entries are streamed and counted, and any
 * structural mismatch (e.g. forged small sizes) surfaces as a zip error and is rejected.</p>
 */
public final class ZipSafetyUtil {

    private static final int MAX_NESTING_DEPTH = 2;
    private static final long NESTED_BUFFER_CAP = 64L * 1024L * 1024L;
    private static final int COPY_BUFFER_SIZE = 8192;
    private static final byte[] ZIP_HEADER = {'P', 'K', 0x03, 0x04};

    private ZipSafetyUtil() {
    }

    /**
     * Validates the given zip stream.
     *
     * @param in    zip content stream (will be consumed)
     * @param props thresholds (total uncompressed limit comes from {@code maxUncompressedMb})
     * @throws BizException FILE_UNSAFE when any protection rule is violated
     */
    public static void validate(InputStream in, StorageProperties props) {
        validate(in, props, 1);
    }

    private static void validate(InputStream in, StorageProperties props, int depth) {
        long maxTotalBytes = props.getMaxUncompressedMb() * 1024L * 1024L;
        int maxEntries = props.getZipMaxEntries();
        int ratioThreshold = props.getZipRatioThreshold();
        long suspiciousMinBytes = props.getZipSuspiciousMinBytes();
        CountingInputStream counting = new CountingInputStream(in);
        long totalUncompressed = 0;
        try (ZipInputStream zipStream = new ZipInputStream(counting, StandardCharsets.UTF_8)) {
            int entries = 0;
            ZipEntry entry;
            while ((entry = zipStream.getNextEntry()) != null) {
                entries++;
                if (entries > maxEntries) {
                    throw unsafe("ZIP 条目数超过上限");
                }
                checkEntryName(entry.getName());
                long compressedBefore = counting.count();
                long uncompressed = readEntry(zipStream, entry, props, depth);
                totalUncompressed += uncompressed;
                if (totalUncompressed > maxTotalBytes) {
                    throw unsafe("ZIP 解压总量超过上限");
                }
                // closeEntry flushes the data descriptor so the real compressed size becomes available
                zipStream.closeEntry();
                long compressedBytes = entry.getCompressedSize() >= 0
                        ? entry.getCompressedSize()
                        : counting.count() - compressedBefore;
                if (uncompressed > suspiciousMinBytes && ratioOf(uncompressed, compressedBytes) > ratioThreshold) {
                    throw unsafe("ZIP 条目压缩比异常");
                }
            }
            if (entries == 0) {
                throw unsafe("非 ZIP 内容");
            }
        } catch (IOException | IllegalArgumentException exception) {
            throw unsafe("ZIP 结构非法或已损坏");
        }
    }

    /**
     * Reads one entry fully, counting its uncompressed size. Nested zip entries are
     * buffered (bounded) and recursively validated.
     */
    private static long readEntry(ZipInputStream zipStream, ZipEntry entry, StorageProperties props, int depth)
            throws IOException {
        String name = entry.getName();
        if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            return readNestedEntry(zipStream, props, depth);
        }
        return copyCounting(zipStream, props.getMaxUncompressedMb() * 1024L * 1024L);
    }

    private static long readNestedEntry(ZipInputStream zipStream, StorageProperties props, int depth)
            throws IOException {
        int cap = (int) Math.min(NESTED_BUFFER_CAP + 1, Integer.MAX_VALUE);
        byte[] nested = zipStream.readNBytes(cap);
        if (nested.length > NESTED_BUFFER_CAP) {
            throw unsafe("嵌套 ZIP 超过缓冲上限");
        }
        if (depth + 1 > MAX_NESTING_DEPTH && startsWithZipHeader(nested)) {
            throw unsafe("ZIP 嵌套深度超过限制");
        }
        if (startsWithZipHeader(nested)) {
            validate(new ByteArrayInputStream(nested), props, depth + 1);
        }
        return nested.length;
    }

    private static long copyCounting(InputStream in, long cap) throws IOException {
        byte[] buffer = new byte[COPY_BUFFER_SIZE];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > cap) {
                throw unsafe("ZIP 解压总量超过上限");
            }
        }
        return total;
    }

    private static double ratioOf(long uncompressed, long compressed) {
        if (compressed <= 0) {
            return Double.POSITIVE_INFINITY;
        }
        return (double) uncompressed / compressed;
    }

    private static void checkEntryName(String name) {
        if (name == null || name.isBlank()) {
            throw unsafe("ZIP 条目名为空");
        }
        String normalized = name.replace('\\', '/');
        if (normalized.startsWith("/") || normalized.matches("(?i)^[a-z]:.*")) {
            throw unsafe("ZIP 条目为绝对路径");
        }
        for (String segment : normalized.split("/")) {
            if ("..".equals(segment)) {
                throw unsafe("ZIP 条目包含路径穿越");
            }
        }
    }

    private static boolean startsWithZipHeader(byte[] data) {
        return data.length >= ZIP_HEADER.length
                && data[0] == ZIP_HEADER[0]
                && data[1] == ZIP_HEADER[1]
                && data[2] == ZIP_HEADER[2]
                && data[3] == ZIP_HEADER[3];
    }

    private static BizException unsafe(String detail) {
        return new BizException(ResultCode.FILE_UNSAFE, detail);
    }

    /** Wraps an input stream and counts every byte handed out to consumers. */
    private static final class CountingInputStream extends java.io.FilterInputStream {

        private long count;

        private CountingInputStream(InputStream delegate) {
            super(delegate);
        }

        private long count() {
            return count;
        }

        @Override
        public int read() throws IOException {
            int value = super.read();
            if (value != -1) {
                count++;
            }
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int read = super.read(buffer, offset, length);
            if (read != -1) {
                count += read;
            }
            return read;
        }
    }
}
