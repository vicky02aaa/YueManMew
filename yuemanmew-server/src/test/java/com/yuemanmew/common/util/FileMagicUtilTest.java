package com.yuemanmew.common.util;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.support.BookFixtures;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Magic-bytes recognition contract: EPUB/PDF/TXT accepted, impersonated payloads rejected. */
class FileMagicUtilTest {

    @Test
    void detectEpubByMimetypeFirstEntry() {
        assertEquals(BookFormat.EPUB,
                FileMagicUtil.detect(new ByteArrayInputStream(BookFixtures.validEpub()), "valid.epub"));
    }

    @Test
    void detectPdfWithLeadingWhitespace() throws IOException {
        byte[] padded = "\n\r\n  ".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        byte[] pdf = new byte[padded.length + BookFixtures.pdfBytes(3).length];
        System.arraycopy(padded, 0, pdf, 0, padded.length);
        System.arraycopy(BookFixtures.pdfBytes(3), 0, pdf, padded.length, BookFixtures.pdfBytes(3).length);
        assertEquals(BookFormat.PDF, FileMagicUtil.detect(new ByteArrayInputStream(pdf), "sample.pdf"));
    }

    @Test
    void detectPlainUtf8Text() {
        assertEquals(BookFormat.TXT,
                FileMagicUtil.detect(new ByteArrayInputStream(BookFixtures.utf8Text()), "utf8.txt"));
    }

    @Test
    void detectGbkText() {
        assertEquals(BookFormat.TXT,
                FileMagicUtil.detect(new ByteArrayInputStream(BookFixtures.gbkText()), "gbk.txt"));
    }

    @Test
    void detectUtf8BomText() {
        assertEquals(BookFormat.TXT,
                FileMagicUtil.detect(new ByteArrayInputStream(BookFixtures.utf8BomText()), "utf8-bom.txt"));
    }

    @Test
    void rejectExeRenamedEpub() {
        BizException exception = assertThrows(BizException.class,
                () -> FileMagicUtil.detect(new ByteArrayInputStream(BookFixtures.fakeEpub()), "fake.epub"));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectBinaryBlobWithoutMagic() {
        BizException exception = assertThrows(BizException.class,
                () -> FileMagicUtil.detect(new ByteArrayInputStream(BookFixtures.binaryBlob()), "blob.txt"));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectZipWithoutEpubMimetypeFirstEntry() {
        byte[] zip = BookFixtures.zipOf(java.util.Map.of("chapter.txt", "plain zip".getBytes()));
        BizException exception = assertThrows(BizException.class,
                () -> FileMagicUtil.detect(new ByteArrayInputStream(zip), "plain.epub"));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectEmptyStream() {
        BizException exception = assertThrows(BizException.class,
                () -> FileMagicUtil.detect(InputStream.nullInputStream(), "empty.txt"));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void isEpubAndIsPdfHelpers() throws IOException {
        byte[] epub = BookFixtures.validEpub();
        try (InputStream in = new ByteArrayInputStream(epub)) {
            assertEquals(true, FileMagicUtil.isEpub(in));
        }
        try (InputStream in = new ByteArrayInputStream(BookFixtures.pdfBytes(1))) {
            assertEquals(true, FileMagicUtil.isPdf(in));
        }
        try (InputStream in = new ByteArrayInputStream(BookFixtures.utf8Text())) {
            assertEquals(false, FileMagicUtil.isEpub(in));
            assertEquals(false, FileMagicUtil.isPdf(in));
        }
    }
}
