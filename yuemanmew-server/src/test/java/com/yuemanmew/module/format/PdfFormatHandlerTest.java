package com.yuemanmew.module.format;

import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.format.FormatContext;
import com.yuemanmew.module.format.FormatResult;
import com.yuemanmew.module.format.impl.PdfFormatHandler;
import com.yuemanmew.support.BookFixtures;
import java.io.ByteArrayInputStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
}
