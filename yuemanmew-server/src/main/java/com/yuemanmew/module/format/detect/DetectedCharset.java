package com.yuemanmew.module.format.detect;

import java.nio.charset.Charset;

/**
 * Result of charset detection.
 *
 * @param charset  JDK charset used for strict decoding (ICU names map onto JDK charsets)
 * @param encoding recorded encoding name. Registered ICU/JDK name mapping onto the
 *                 Docs/08 §7-8 whitelist literals (Docs/09 B-5): {@code UTF-8 → UTF-8},
 *                 {@code UTF-8-BOM → UTF-8}（BOM 变体后缀）,
 *                 {@code GB18030 → GBK}（GB18030 为 GBK 系列的超集实现）,
 *                 {@code Big5 → BIG5}（仅大小写差异）。前端不得对 encoding 做字面相等匹配，
 *                 展示层对命名差异保持大小写不敏感。
 * @param bom      whether the content starts with a UTF-8 BOM
 */
public record DetectedCharset(Charset charset, String encoding, boolean bom) {
}
