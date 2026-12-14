package com.yuemanmew.module.format;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.format.impl.TxtFormatHandler;
import com.yuemanmew.support.BookFixtures;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TXT handler contract: detect encoding → strict transcode to UTF-8 → chapters/pageCount. */
class TxtFormatHandlerTest {

    private final TxtFormatHandler handler = new TxtFormatHandler();

    private FormatResult handle(byte[] content, String fileName) {
        return handler.handle(new FormatContext(
                new ByteArrayInputStream(content), BookFormat.TXT, fileName, content.length));
    }

    @Test
    void gbkTranscodesToUtf8CharacterByCharacter() throws IOException {
        FormatResult result = handle(BookFixtures.gbkChapterText(), "gbk.txt");
        assertEquals("GB18030", result.getEncoding());
        assertEquals(3, result.getPageCount(), "第X章 x3 应识别为 3 章");
        byte[] transcoded = result.getTranscodedContent().readAllBytes();
        assertEquals(BookFixtures.gbkChapterString(), new String(transcoded, StandardCharsets.UTF_8),
                "转码结果必须与原始内容逐字符一致");
        assertEquals(transcoded.length, result.getTranscodedSize());
    }

    @Test
    void utf8WithoutBomKeepsBytesAndRecordsEncoding() throws IOException {
        FormatResult result = handle(BookFixtures.utf8Text(), "utf8.txt");
        assertEquals("UTF-8", result.getEncoding());
        assertNull(result.getPageCount(), "无第X章标记时章节数为 null（Docs/08 §8-3）");
        byte[] transcoded = result.getTranscodedContent().readAllBytes();
        assertEquals(new String(BookFixtures.utf8Text(), StandardCharsets.UTF_8),
                new String(transcoded, StandardCharsets.UTF_8));
    }

    @Test
    void utf8BomIsStrippedAndRecorded() throws IOException {
        FormatResult result = handle(BookFixtures.utf8BomText(), "utf8-bom.txt");
        assertEquals("UTF-8-BOM", result.getEncoding());
        byte[] transcoded = result.getTranscodedContent().readAllBytes();
        assertTrue(!(transcoded[0] == (byte) 0xEF && transcoded[1] == (byte) 0xBB && transcoded[2] == (byte) 0xBF),
                "落盘转码内容不得残留 BOM");
        assertEquals(new String(BookFixtures.utf8Text(), StandardCharsets.UTF_8),
                new String(transcoded, StandardCharsets.UTF_8));
    }

    @Test
    void big5TranscodesToUtf8() throws IOException {
        FormatResult result = handle(BookFixtures.big5Text(), "big5.txt");
        assertEquals("Big5", result.getEncoding());
        byte[] transcoded = result.getTranscodedContent().readAllBytes();
        String expected = new String(BookFixtures.big5Text(), "Big5");
        assertEquals(expected, new String(transcoded, StandardCharsets.UTF_8));
    }

    @Test
    void binaryBlobIsRejectedAsFileTypeInvalid() {
        BizException exception = assertThrows(BizException.class,
                () -> handle(BookFixtures.binaryBlob(), "blob.txt"));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void brokenByteSequenceIsRejectedAsFileTypeInvalid() {
        // Valid GBK lead byte followed by an unmappable trail: strict decode must fail → 1002.
        byte[] broken = {(byte) 0xD5, (byte) 0xFF, (byte) 0x41, (byte) 0x42};
        assertThrows(BizException.class, () -> handle(broken, "broken.txt"));
    }

    @Test
    void formatIsTxt() {
        assertEquals(BookFormat.TXT, handler.format());
    }
}
