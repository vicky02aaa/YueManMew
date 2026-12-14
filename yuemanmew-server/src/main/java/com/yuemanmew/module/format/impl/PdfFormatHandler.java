package com.yuemanmew.module.format.impl;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.format.FormatContext;
import com.yuemanmew.module.format.FormatHandler;
import com.yuemanmew.module.format.FormatResult;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * PDF format handler: counts pages by scanning for {@code /Type /Page} objects
 * ({@code /Type /Pages} excluded) in a streaming single pass — no PDFBox by design
 * (Docs/08 §8-3, page_count 仅作前端参考). Reading is block-buffered (≥1MB chunks,
 * Docs/09 DEF-1: per-byte reads made a 60MB upload stall for ~21 minutes) and the
 * scan stops after {@value #MAX_SCAN_BYTES} bytes, falling back to a null
 * page count beyond the cap. When no page object is found (e.g. PDF 1.5+ object
 * streams), pageCount stays null as the documented fallback.
 */
@Slf4j
@Component
public class PdfFormatHandler implements FormatHandler {

    private static final byte[] PATTERN_WITH_SPACE = "/Type /Page".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PATTERN_COMPACT = "/Type/Page".getBytes(StandardCharsets.US_ASCII);
    private static final int WINDOW_SIZE = 32;
    /** 单次块读取大小：消除逐字节 JNI 读调用（Docs/09 DEF-1 修复）。 */
    private static final int SCAN_CHUNK_SIZE = 1024 * 1024;
    /** 扫描字节上限：超过后停止读取，page_count 兜底 null（仅作参考字段）。 */
    private static final long MAX_SCAN_BYTES = 32L * 1024 * 1024;

    @Override
    public BookFormat format() {
        return BookFormat.PDF;
    }

    @Override
    public FormatResult handle(FormatContext context) {
        try (InputStream in = context.getContent()) {
            return FormatResult.empty().withPageCount(countPages(in));
        } catch (IOException exception) {
            throw new BizException(ResultCode.INTERNAL_ERROR, "PDF 页数统计读取失败");
        }
    }

    /**
     * Block-buffered page counter (Docs/09 DEF-1): reads {@link #SCAN_CHUNK_SIZE} chunks
     * instead of per-byte {@code read()}, matches {@code /Type /Page} or {@code /Type/Page}
     * across chunk boundaries and delays counting by one byte so a trailing {@code s}
     * ({@code /Type /Pages}) is never counted. Stops reading once the scan cap is reached.
     *
     * @param in pdf content stream (consumed)
     * @return page count, or null when no page object matched or the scan cap was exceeded
     * @throws IOException on read failure
     */
    private Integer countPages(InputStream in) throws IOException {
        byte[] chunk = new byte[SCAN_CHUNK_SIZE];
        PatternScanner scanner = new PatternScanner();
        int pages = 0;
        long scanned = 0;
        int read;
        while ((read = in.read(chunk)) != -1) {
            scanned += read;
            if (scanned > MAX_SCAN_BYTES) {
                log.info("PDF page scan exceeded {} bytes cap, falling back to null page count", MAX_SCAN_BYTES);
                return null;
            }
            pages += scanner.feed(chunk, read);
        }
        if (scanner.consumePendingAtEof()) {
            pages++;
        }
        return pages > 0 ? pages : null;
    }

    /**
     * Streaming pattern matcher over a fixed-size ring window with a one-byte-delayed
     * match flag, carrying match state across chunk boundaries.
     */
    private static final class PatternScanner {

        private final byte[] ring = new byte[WINDOW_SIZE];
        private int head;
        private long filled;
        private boolean pendingMatch;

        /**
         * Feeds one chunk into the window and returns matches completed inside it.
         *
         * @param chunk  raw bytes read from the stream
         * @param length valid byte count in the chunk
         * @return number of page-object matches completed by this chunk
         */
        private int feed(byte[] chunk, int length) {
            int matches = 0;
            for (int index = 0; index < length; index++) {
                byte value = chunk[index];
                if (pendingMatch) {
                    pendingMatch = false;
                    if (value != 's') {
                        matches++;
                    }
                }
                ring[head] = value;
                head = (head + 1) % ring.length;
                filled++;
                if (endsWith(PATTERN_WITH_SPACE) || endsWith(PATTERN_COMPACT)) {
                    pendingMatch = true;
                }
            }
            return matches;
        }

        private boolean endsWith(byte[] pattern) {
            if (filled < pattern.length) {
                return false;
            }
            for (int index = 0; index < pattern.length; index++) {
                int position = (head - pattern.length + index + ring.length) % ring.length;
                if (ring[position] != pattern[index]) {
                    return false;
                }
            }
            return true;
        }

        private boolean consumePendingAtEof() {
            if (!pendingMatch) {
                return false;
            }
            pendingMatch = false;
            return true;
        }
    }
}
