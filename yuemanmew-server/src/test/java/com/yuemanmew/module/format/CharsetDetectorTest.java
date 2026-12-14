package com.yuemanmew.module.format;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.format.detect.CharsetDetector;
import com.yuemanmew.module.format.detect.DetectedCharset;
import com.yuemanmew.support.BookFixtures;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Charset detection contract: UTF-8(±BOM)/GBK/Big5 detected, binary/low-confidence rejected. */
class CharsetDetectorTest {

    private final CharsetDetector detector = new CharsetDetector();

    @Test
    void utf8WithoutBomIsDetected() {
        DetectedCharset result = detector.detect(BookFixtures.utf8Text());
        assertEquals(StandardCharsets.UTF_8, result.charset());
        assertEquals("UTF-8", result.encoding());
        assertTrue(!result.bom());
    }

    @Test
    void utf8WithBomIsDetectedAndFlagged() {
        DetectedCharset result = detector.detect(BookFixtures.utf8BomText());
        assertEquals(StandardCharsets.UTF_8, result.charset());
        assertEquals("UTF-8-BOM", result.encoding());
        assertTrue(result.bom());
    }

    @Test
    void gbkIsDetected() {
        DetectedCharset result = detector.detect(BookFixtures.gbkChapterText());
        assertEquals("GB18030", result.encoding());
        assertEquals(java.nio.charset.Charset.forName("GB18030"), result.charset());
    }

    @Test
    void big5IsDetected() {
        DetectedCharset result = detector.detect(BookFixtures.big5Text());
        assertEquals("Big5", result.encoding());
    }

    @Test
    void plainAsciiIsDetectedAsUtf8() {
        byte[] ascii = "plain english ascii book content, no high bytes at all\n".getBytes(StandardCharsets.US_ASCII);
        DetectedCharset result = detector.detect(ascii);
        assertEquals("UTF-8", result.encoding());
    }

    @Test
    void binaryBlobIsRejected() {
        BizException exception = assertThrows(BizException.class,
                () -> detector.detect(BookFixtures.binaryBlob()));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void emptyHeadIsRejected() {
        assertThrows(BizException.class, () -> detector.detect(new byte[0]));
        assertThrows(BizException.class, () -> detector.detect(null));
    }
}
