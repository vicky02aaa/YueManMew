package com.yuemanmew.common.util;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.book.enums.BookFormat;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Magic-bytes based file type recognition for EPUB/PDF/TXT (Docs/01 §9.5).
 * Suffixes and Content-Type headers are never trusted.
 *
 * <p>Note: detection consumes the given stream; callers must open a fresh stream
 * (e.g. {@code MultipartFile.getInputStream()}) for each subsequent stage.</p>
 */
public final class FileMagicUtil {

    /** OCF mandatory value carried by the first EPUB zip entry. */
    public static final String EPUB_MIMETYPE = "application/epub+zip";

    private static final int HEAD_LIMIT = 8192;
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final int PDF_SCAN_LIMIT = 1024;
    /** 单个字符序列的最大字节数（UTF-8 与 GB18030 均为 4）：探测头尾部截断容忍窗口。 */
    private static final int MAX_SEQUENCE_BYTES = 4;
    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private FileMagicUtil() {
    }

    /**
     * Detects the book format from raw bytes.
     *
     * @param in       content stream (will be consumed)
     * @param fileName original file name, only used for diagnostics
     * @return detected format
     * @throws BizException FILE_TYPE_INVALID when no known signature matches
     */
    public static BookFormat detect(InputStream in, String fileName) {
        BufferedInputStream buffered = new BufferedInputStream(in, BUFFER_SIZE);
        try {
            buffered.mark(HEAD_LIMIT + 1);
            byte[] head = buffered.readNBytes(HEAD_LIMIT);
            buffered.reset();
            if (startsWithZipHeader(head)) {
                if (hasEpubMimetype(buffered)) {
                    return BookFormat.EPUB;
                }
                throw fileTypeInvalid();
            }
            if (isPdfHead(head)) {
                return BookFormat.PDF;
            }
            return detectText(head);
        } catch (IOException exception) {
            throw fileTypeInvalid();
        }
    }

    /**
     * Checks whether the stream is a structurally valid EPUB (zip with first
     * {@code mimetype} entry carrying {@code application/epub+zip}).
     *
     * @param in content stream (will be consumed)
     * @return true when the stream looks like an EPUB container
     */
    public static boolean isEpub(InputStream in) {
        BufferedInputStream buffered = new BufferedInputStream(in, BUFFER_SIZE);
        try {
            buffered.mark(5);
            byte[] head = buffered.readNBytes(4);
            buffered.reset();
            return startsWithZipHeader(head) && hasEpubMimetype(buffered);
        } catch (IOException exception) {
            return false;
        }
    }

    /**
     * Checks whether the stream starts with the PDF signature, tolerating a small
     * amount of leading whitespace.
     *
     * @param in content stream (will be consumed)
     * @return true when the stream starts with {@code %PDF-}
     */
    public static boolean isPdf(InputStream in) {
        BufferedInputStream buffered = new BufferedInputStream(in, BUFFER_SIZE);
        try {
            buffered.mark(PDF_SCAN_LIMIT + 1);
            byte[] head = buffered.readNBytes(PDF_SCAN_LIMIT);
            buffered.reset();
            return isPdfHead(head);
        } catch (IOException exception) {
            return false;
        }
    }

    private static boolean startsWithZipHeader(byte[] head) {
        return head.length >= 4
                && head[0] == 'P'
                && head[1] == 'K'
                && head[2] == 0x03
                && head[3] == 0x04;
    }

    private static boolean hasEpubMimetype(InputStream in) throws IOException {
        try (ZipInputStream zipStream = new ZipInputStream(in, StandardCharsets.UTF_8)) {
            ZipEntry first = zipStream.getNextEntry();
            if (first == null || !"mimetype".equals(first.getName())) {
                return false;
            }
            byte[] content = zipStream.readNBytes(EPUB_MIMETYPE.length() + 16);
            return EPUB_MIMETYPE.equals(new String(content, StandardCharsets.ISO_8859_1).trim());
        }
    }

    private static boolean isPdfHead(byte[] head) {
        int offset = 0;
        while (offset < head.length && isWhitespace(head[offset]) && offset < PDF_SCAN_LIMIT) {
            offset++;
        }
        if (head.length - offset < PDF_MAGIC.length) {
            return false;
        }
        for (int index = 0; index < PDF_MAGIC.length; index++) {
            if (head[offset + index] != PDF_MAGIC[index]) {
                return false;
            }
        }
        return true;
    }

    /**
     * TXT has no magic number: it is accepted by exclusion (no zip/PDF signature, no
     * NUL byte) plus a strict decode attempt as UTF-8, then GB18030 — tolerating a
     * multibyte character cut in half by the {@value #HEAD_LIMIT}-byte probe window
     * (Docs/09 DEF-2). Phase 2's CharsetDetector refines this with confidence scoring
     * at the handler level.
     */
    private static BookFormat detectText(byte[] head) {
        if (head.length == 0) {
            throw fileTypeInvalid();
        }
        for (byte value : head) {
            if (value == 0) {
                throw fileTypeInvalid();
            }
        }
        if (decodesIgnoringTruncatedTail(head, StandardCharsets.UTF_8)) {
            return BookFormat.TXT;
        }
        if (decodesIgnoringTruncatedTail(head, Charset.forName("GB18030"))) {
            return BookFormat.TXT;
        }
        throw fileTypeInvalid();
    }

    /**
     * Strict decode with tail-truncation tolerance (Docs/09 DEF-2): the fixed-size
     * probe head may end inside a multibyte character, which must not fail detection.
     * Falls back to strictly decoding the head minus its final
     * {@value #MAX_SEQUENCE_BYTES} bytes; malformed data anywhere before that window
     * still fails, so genuinely corrupted payloads keep being rejected (1002).
     *
     * @param head    probe head bytes
     * @param charset target charset
     * @return true when the head decodes cleanly up to a possibly truncated tail
     */
    private static boolean decodesIgnoringTruncatedTail(byte[] head, Charset charset) {
        if (decodesStrictly(head, charset)) {
            return true;
        }
        int keep = head.length - MAX_SEQUENCE_BYTES;
        return keep > 0 && decodesStrictly(java.util.Arrays.copyOf(head, keep), charset);
    }

    private static boolean decodesStrictly(byte[] head, java.nio.charset.Charset charset) {
        CharsetDecoder decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            decoder.decode(ByteBuffer.wrap(head));
            return true;
        } catch (CharacterCodingException exception) {
            return false;
        }
    }

    private static boolean isWhitespace(byte value) {
        return value == ' ' || value == '\n' || value == '\r' || value == '\t' || value == 0x0C;
    }

    private static BizException fileTypeInvalid() {
        return new BizException(ResultCode.FILE_TYPE_INVALID);
    }
}
