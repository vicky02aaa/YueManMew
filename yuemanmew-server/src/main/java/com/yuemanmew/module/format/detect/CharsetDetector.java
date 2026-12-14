package com.yuemanmew.module.format.detect;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * ICU4J-backed charset detection with an explicit whitelist and confidence floor
 * (Docs/08 B38). Only the phase 1 supported encodings are accepted (UTF-8 ± BOM,
 * GBK-family GB18030, Big5); binary payloads and low-confidence matches are rejected
 * as FILE_TYPE_INVALID (1002) so disguised binaries never reach transcoding.
 */
public class CharsetDetector {

    /** Minimum ICU confidence required to accept a match. */
    public static final int MIN_CONFIDENCE = 50;

    private static final Set<String> SUPPORTED = Set.of("UTF-8", "US-ASCII", "GB18030", "Big5");

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    /**
     * Detects the charset of the given head bytes.
     *
     * @param head first bytes of the content (16KB recommended)
     * @return detection result with JDK charset, recorded encoding name and BOM flag
     * @throws BizException FILE_TYPE_INVALID for empty/binary input, unsupported or
     *                      low-confidence matches
     */
    public DetectedCharset detect(byte[] head) {
        if (head == null || head.length == 0) {
            throw fileTypeInvalid();
        }
        for (byte value : head) {
            if (value == 0) {
                throw fileTypeInvalid();
            }
        }
        // Pure ASCII is a strict subset of UTF-8: short ASCII snippets are ambiguous for
        // ICU (ISO-8859-1 with sub-threshold confidence), so resolve them deterministically.
        if (isPureAscii(head)) {
            boolean bom = startsWithUtf8Bom(head);
            return new DetectedCharset(StandardCharsets.UTF_8, bom ? "UTF-8-BOM" : "UTF-8", bom);
        }
        com.ibm.icu.text.CharsetDetector icuDetector = new com.ibm.icu.text.CharsetDetector();
        icuDetector.setText(head);
        com.ibm.icu.text.CharsetMatch match = icuDetector.detect();
        if (match == null) {
            throw fileTypeInvalid();
        }
        String name = match.getName();
        if (match.getConfidence() < MIN_CONFIDENCE || !SUPPORTED.contains(name)) {
            throw fileTypeInvalid();
        }
        boolean bom = startsWithUtf8Bom(head);
        if ("US-ASCII".equals(name)) {
            return new DetectedCharset(StandardCharsets.UTF_8, "UTF-8", bom);
        }
        if (bom && "UTF-8".equals(name)) {
            return new DetectedCharset(StandardCharsets.UTF_8, "UTF-8-BOM", true);
        }
        return new DetectedCharset(java.nio.charset.Charset.forName(name), name, bom);
    }

    private boolean isPureAscii(byte[] head) {
        for (byte value : head) {
            if (value < 0) {
                return false;
            }
        }
        return true;
    }

    private boolean startsWithUtf8Bom(byte[] head) {
        return head.length >= UTF8_BOM.length
                && head[0] == UTF8_BOM[0]
                && head[1] == UTF8_BOM[1]
                && head[2] == UTF8_BOM[2];
    }

    private BizException fileTypeInvalid() {
        return new BizException(ResultCode.FILE_TYPE_INVALID);
    }
}
