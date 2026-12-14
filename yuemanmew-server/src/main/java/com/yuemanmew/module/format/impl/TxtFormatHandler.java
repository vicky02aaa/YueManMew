package com.yuemanmew.module.format.impl;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.format.FormatContext;
import com.yuemanmew.module.format.FormatHandler;
import com.yuemanmew.module.format.FormatResult;
import com.yuemanmew.module.format.detect.CharsetDetector;
import com.yuemanmew.module.format.detect.DetectedCharset;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.Reader;
import java.io.SequenceInputStream;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * TXT format handler: detects the original encoding (ICU4J whitelist + confidence ≥ 50,
 * binary disguises rejected), transcodes the whole content to UTF-8 (strict decode —
 * broken byte sequences are rejected with 1002, Docs/08 §8-5), records the original
 * encoding and counts chapter headings (第X章 regex, nullable).
 *
 * <p>Contents up to {@link #MEMORY_CAP_BYTES} are transcoded in memory (enables chapter
 * counting); larger files fall back to a piped streaming transcode with chapter count
 * left null — both paths stream within the documented limits (Docs/01 §9.5-6).</p>
 */
@Slf4j
@Component
public class TxtFormatHandler implements FormatHandler {

    private static final int DETECT_HEAD_BYTES = 16 * 1024;
    private static final long MEMORY_CAP_BYTES = 32L * 1024L * 1024L;
    private static final int COPY_CHARS = 8192;
    private static final Pattern CHAPTER_PATTERN = Pattern.compile("第\\s*[0-9零一二三四五六七八九十百千两]+\\s*[章回节卷]");

    private final CharsetDetector charsetDetector = new CharsetDetector();

    @Override
    public BookFormat format() {
        return BookFormat.TXT;
    }

    @Override
    public FormatResult handle(FormatContext context) {
        byte[] head = readHead(context.getContent());
        DetectedCharset detected = charsetDetector.detect(head);
        log.info("TXT 编码探测完成 encoding={} fileSize={}", detected.encoding(), context.getFileSize());
        if (context.getFileSize() <= MEMORY_CAP_BYTES) {
            return transcodeInMemory(context.getContent(), head, detected);
        }
        return transcodeStreaming(context.getContent(), head, detected);
    }

    private FormatResult transcodeInMemory(InputStream rest, byte[] head, DetectedCharset detected) {
        byte[] all = concat(head, readAll(rest));
        for (byte value : all) {
            if (value == 0) {
                throw new BizException(ResultCode.FILE_TYPE_INVALID);
            }
        }
        String text = strictDecode(all, detected.charset());
        if (detected.bom() && !text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        Integer chapterCount = countChapters(text);
        byte[] utf8Bytes = text.getBytes(StandardCharsets.UTF_8);
        return FormatResult.empty()
                .withEncoding(detected.encoding())
                .withPageCount(chapterCount)
                .withTranscodedContent(new ByteArrayInputStream(utf8Bytes), utf8Bytes.length);
    }

    private FormatResult transcodeStreaming(InputStream rest, byte[] head, DetectedCharset detected) {
        PipedOutputStream pipeOut = new PipedOutputStream();
        PipedInputStream pipeIn;
        try {
            pipeIn = new PipedInputStream(pipeOut, 64 * 1024);
        } catch (IOException exception) {
            throw new BizException(ResultCode.INTERNAL_ERROR, "TXT 转码管道创建失败");
        }
        SequenceInputStream combined = new SequenceInputStream(
                new ByteArrayInputStream(head), rest);
        Thread worker = new Thread(() -> {
            try (Reader reader = new InputStreamReader(combined, strictDecoder(detected.charset()));
                 Writer writer = new OutputStreamWriter(pipeOut, StandardCharsets.UTF_8)) {
                char[] buffer = new char[COPY_CHARS];
                int read;
                while ((read = reader.read(buffer)) != -1) {
                    writer.write(buffer, 0, read);
                }
            } catch (IOException exception) {
                log.warn("TXT 流式转码失败，上传将被中断 encoding={} reason={}", detected.encoding(),
                        exception.getMessage());
            } finally {
                try {
                    pipeOut.close();
                } catch (IOException ignored) {
                    // pipe already broken; the reader surfaces the failure
                }
            }
        }, "txt-transcode");
        worker.setDaemon(true);
        worker.start();
        return FormatResult.empty()
                .withEncoding(detected.encoding())
                .withTranscodedContent(pipeIn, -1L);
    }

    private Integer countChapters(String text) {
        Matcher matcher = CHAPTER_PATTERN.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count > 0 ? count : null;
    }

    private String strictDecode(byte[] bytes, java.nio.charset.Charset charset) {
        try {
            CharsetDecoder decoder = charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return decoder.decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException exception) {
            throw new BizException(ResultCode.FILE_TYPE_INVALID);
        }
    }

    private CharsetDecoder strictDecoder(java.nio.charset.Charset charset) {
        return charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
    }

    private byte[] readHead(InputStream in) {
        try {
            return in.readNBytes(DETECT_HEAD_BYTES);
        } catch (IOException exception) {
            throw new BizException(ResultCode.FILE_TYPE_INVALID);
        }
    }

    private byte[] readAll(InputStream in) {
        try {
            return in.readAllBytes();
        } catch (IOException exception) {
            throw new BizException(ResultCode.INTERNAL_ERROR, "TXT 内容读取失败");
        }
    }

    private byte[] concat(byte[] first, byte[] second) {
        byte[] all = new byte[first.length + second.length];
        System.arraycopy(first, 0, all, 0, first.length);
        System.arraycopy(second, 0, all, first.length, second.length);
        return all;
    }
}
