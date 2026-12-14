package com.yuemanmew.module.format;

import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.format.FormatContext;
import com.yuemanmew.module.format.FormatResult;
import com.yuemanmew.module.format.impl.PdfFormatHandler;
import com.yuemanmew.support.BookFixtures;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PDF page counting contract (no PDFBox): /Type /Page scan, /Pages must not be counted. */
class PdfFormatHandlerTest {

    private final PdfFormatHandler handler = new PdfFormatHandler();

    @Test
    void countsPagesOfSamplePdf() {
        FormatResult result = handler.handle(new FormatContext(
                new ByteArrayInputStream(BookFixtures.pdfBytes(3)), BookFormat.PDF, "sample.pdf", 1024));
        assertEquals(BookFormat.PDF, handler.format());
        assertEquals(3, result.getPageCount());
        assertNull(result.getTitle());
        assertNull(result.getTranscodedContent(), "PDF 不转码，原样落盘");
    }

    @Test
    void singlePagePdfCountsOne() {
        FormatResult result = handler.handle(new FormatContext(
                new ByteArrayInputStream(BookFixtures.pdfBytes(1)), BookFormat.PDF, "one.pdf", 512));
        assertEquals(1, result.getPageCount());
    }

    @Test
    void pdfWithoutPageObjectsYieldsNullPageCount() {
        byte[] catalogOnly = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF\n"
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        FormatResult result = handler.handle(new FormatContext(
                new ByteArrayInputStream(catalogOnly), BookFormat.PDF, "empty.pdf", 128));
        assertNull(result.getPageCount(), "计数不可行时兜底为 null（Docs/08 §8-3）");
    }

    @Test
    void largeScanUsesBulkChunkReadsAndCountsAcrossChunkBoundaries() {
        // DEF-1 复现（缩放样本）：> 2MB 样本禁止逐字节 read()，必须块式读取且跨块边界计数正确
        byte[] pages = BookFixtures.pdfBytes(64);
        byte[] filler = new byte[2 * 1024 * 1024];
        Arrays.fill(filler, (byte) 'x');
        byte[] combined = new byte[filler.length + pages.length];
        System.arraycopy(filler, 0, combined, 0, filler.length);
        System.arraycopy(pages, 0, combined, filler.length, pages.length);

        CountingStream stream = new CountingStream(combined);
        FormatResult result = handler.handle(new FormatContext(
                stream, BookFormat.PDF, "big.pdf", combined.length));
        assertEquals(64, result.getPageCount(), "跨块边界的页对象必须全部计数");
        assertEquals(0, stream.singleByteReads(), "禁止逐字节 read()（DEF-1 根因）");
        assertTrue(stream.bulkReadCalls() >= 2, "样本超过单块容量，必须发生多次块读取");
    }

    @Test
    void scanBeyondCapStopsReadingEarlyAndFallsBackToNull() {
        // DEF-1 上限兜底：> 32MB 样本在达到扫描上限后必须停止读取并返回 null
        byte[] pages = BookFixtures.pdfBytes(3);
        byte[] filler = new byte[40 * 1024 * 1024];
        Arrays.fill(filler, (byte) 'x');
        byte[] combined = new byte[pages.length + filler.length];
        System.arraycopy(pages, 0, combined, 0, pages.length);
        System.arraycopy(filler, 0, combined, pages.length, filler.length);

        CountingStream stream = new CountingStream(combined);
        FormatResult result = handler.handle(new FormatContext(
                stream, BookFormat.PDF, "huge.pdf", combined.length));
        assertNull(result.getPageCount(), "超过扫描上限时 page_count 兜底为 null");
        assertTrue(stream.bytesServed() < combined.length, "达到上限后必须停止读取，不得扫完全量");
        assertTrue(stream.bytesServed() <= 34L * 1024 * 1024,
                "停止点应贴近 32MB 上限（上限 + 单块余量），实际读入 " + stream.bytesServed());
    }

    /** 记录读取方式的包装流：区分逐字节 read() 与块式 read(byte[],off,len)。 */
    private static final class CountingStream extends InputStream {

        private final byte[] data;
        private int position;
        private int singleByteReads;
        private int bulkReadCalls;
        private long bytesServed;

        private CountingStream(byte[] data) {
            this.data = data;
        }

        private int singleByteReads() {
            return singleByteReads;
        }

        private int bulkReadCalls() {
            return bulkReadCalls;
        }

        private long bytesServed() {
            return bytesServed;
        }

        @Override
        public int read() {
            singleByteReads++;
            if (position >= data.length) {
                return -1;
            }
            bytesServed++;
            return data[position++] & 0xFF;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            bulkReadCalls++;
            if (position >= data.length) {
                return -1;
            }
            int count = Math.min(length, data.length - position);
            System.arraycopy(data, position, buffer, offset, count);
            position += count;
            bytesServed += count;
            return count;
        }
    }
}
