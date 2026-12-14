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
 * (Docs/08 §8-3, page_count 仅作前端参考). When no page object is found (e.g. PDF 1.5+
 * object streams), pageCount stays null as the documented fallback.
 */
@Slf4j
@Component
public class PdfFormatHandler implements FormatHandler {

    private static final byte[] PATTERN_WITH_SPACE = "/Type /Page".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PATTERN_COMPACT = "/Type/Page".getBytes(StandardCharsets.US_ASCII);
    private static final int WINDOW_SIZE = 32;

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
     * Streaming page counter: keeps a sliding window of the last bytes, matches
     * {@code /Type /Page} or {@code /Type/Page} and delays counting by one byte so a
     * trailing {@code s} ({@code /Type /Pages}) is never counted.
     *
     * @param in pdf content stream (consumed)
     * @return page count, or null when no page object matched
     * @throws IOException on read failure
     */
    private Integer countPages(InputStream in) throws IOException {
        SlidingWindow window = new SlidingWindow(WINDOW_SIZE);
        int pages = 0;
        int value;
        while ((value = in.read()) != -1) {
            if (window.takePendingMatch(value)) {
                pages++;
            }
            window.push((byte) value);
            if (window.endsWith(PATTERN_WITH_SPACE) || window.endsWith(PATTERN_COMPACT)) {
                window.markPending();
            }
        }
        if (window.consumePendingAtEof()) {
            pages++;
        }
        return pages > 0 ? pages : null;
    }

    /** Fixed-size byte window with a one-byte-delayed match flag. */
    private static final class SlidingWindow {

        private final byte[] buffer;
        private int length;
        private boolean pendingMatch;

        private SlidingWindow(int size) {
            this.buffer = new byte[size];
            this.length = 0;
        }

        private void push(byte value) {
            if (length < buffer.length) {
                buffer[length++] = value;
            } else {
                System.arraycopy(buffer, 1, buffer, 0, length - 1);
                buffer[length - 1] = value;
            }
        }

        private boolean endsWith(byte[] pattern) {
            if (length < pattern.length) {
                return false;
            }
            for (int index = 0; index < pattern.length; index++) {
                if (buffer[length - pattern.length + index] != pattern[index]) {
                    return false;
                }
            }
            return true;
        }

        private void markPending() {
            pendingMatch = true;
        }

        private boolean takePendingMatch(int nextValue) {
            if (!pendingMatch) {
                return false;
            }
            pendingMatch = false;
            return nextValue != 's';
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
