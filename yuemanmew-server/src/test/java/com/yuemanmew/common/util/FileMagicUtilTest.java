package com.yuemanmew.common.util;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.support.BookFixtures;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
    void detectUtf8TextWhenHeadEndsInsideMultibyteCharacter() {
        // DEF-2 对照实验（QA 复现样例）：第 8192 字节恰为汉字首字节 → 修复前被误拒 1002
        byte[] tail = "中文正文内容，用于探测头截断边界验证。".getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[8191 + tail.length];
        java.util.Arrays.fill(body, 0, 8191, (byte) 'a');
        System.arraycopy(tail, 0, body, 8191, tail.length);
        assertEquals(BookFormat.TXT,
                FileMagicUtil.detect(new ByteArrayInputStream(body), "zh-boundary.txt"));
    }

    @Test
    void detectGbkTextWhenHeadEndsInsideDoubleByteCharacter() {
        // DEF-2 同型样例：GB18030 双字节字符在 8KB 截断窗口内被切断 → 同样不得误拒
        byte[] tail;
        try {
            tail = "中文正文内容，用于 GBK 截断边界验证。".getBytes("GB18030");
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("GB18030 charset missing", exception);
        }
        byte[] body = new byte[8191 + tail.length];
        java.util.Arrays.fill(body, 0, 8191, (byte) 'a');
        System.arraycopy(tail, 0, body, 8191, tail.length);
        assertEquals(BookFormat.TXT,
                FileMagicUtil.detect(new ByteArrayInputStream(body), "gbk-boundary.txt"));
    }

    @Test
    void rejectCorruptionBeforeTailWindow() {
        // 尾部容忍窗口外的真损坏仍必须拒绝：位置 0 的孤立 UTF-8 续字节
        byte[] body = new byte[9000];
        java.util.Arrays.fill(body, (byte) 'a');
        body[0] = (byte) 0x80;
        BizException exception = assertThrows(BizException.class,
                () -> FileMagicUtil.detect(new ByteArrayInputStream(body), "corrupt.txt"));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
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
