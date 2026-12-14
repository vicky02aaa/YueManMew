package com.yuemanmew.module.format.detect;

import java.nio.charset.Charset;

/**
 * Result of charset detection.
 *
 * @param charset  JDK charset used for strict decoding (ICU names map onto JDK charsets)
 * @param encoding recorded encoding name (UTF-8 / UTF-8-BOM / GB18030 / Big5)
 * @param bom      whether the content starts with a UTF-8 BOM
 */
public record DetectedCharset(Charset charset, String encoding, boolean bom) {
}
