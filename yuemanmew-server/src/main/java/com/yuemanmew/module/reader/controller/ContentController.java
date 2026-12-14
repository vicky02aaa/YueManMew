package com.yuemanmew.module.reader.controller;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.Result;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.reader.service.ContentMeta;
import com.yuemanmew.module.reader.service.ContentService;
import com.yuemanmew.module.reader.service.RangeService;
import com.yuemanmew.module.reader.service.RangeSpec;
import java.io.InputStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Content distribution endpoint — the phase 1 exception to the "constant HTTP 200"
 * convention (Docs/08 §8-1): 200 full / 206 single-segment Range with
 * {@code Content-Range}, 416 for invalid or unsatisfiable ranges (body code 1001),
 * real HTTP 404 for unknown uuid (body code 2001). Direct disk streaming, no caching.
 */
@Slf4j
@RestController
public class ContentController {

    private final ContentService contentService;
    private final RangeService rangeService;

    /**
     * Creates the controller.
     *
     * @param contentService content opening service
     * @param rangeService   single-segment Range parser
     */
    public ContentController(ContentService contentService, RangeService rangeService) {
        this.contentService = contentService;
        this.rangeService = rangeService;
    }

    /**
     * Streams book content, honoring a single-segment Range header when present.
     *
     * @param uuid        business uuid
     * @param rangeHeader optional Range header
     * @return streaming response with real HTTP status semantics
     */
    @GetMapping("/api/v1/content/{uuid}")
    public ResponseEntity<?> content(@PathVariable String uuid,
                                     @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader) {
        ContentMeta meta;
        try {
            meta = contentService.open(uuid);
        } catch (BizException exception) {
            if (exception.getResultCode() == ResultCode.BOOK_NOT_FOUND) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Result.fail(ResultCode.BOOK_NOT_FOUND));
            }
            log.error("Content open failed uuid={} code={}", uuid, exception.getResultCode().getCode());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.fail(exception.getResultCode()));
        }

        MediaType contentType = MediaType.parseMediaType(meta.contentType());
        if (rangeHeader == null || rangeHeader.isBlank()) {
            return fullContent(uuid, meta, contentType);
        }

        RangeSpec range;
        try {
            range = rangeService.parse(rangeHeader, meta.totalSize());
        } catch (BizException exception) {
            // Docs/08 §3.3-⑤/§7-6：416 必须携带 Content-Range: bytes */{total} 告知客户端总长
            return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                    .header(HttpHeaders.CONTENT_RANGE, "bytes */" + meta.totalSize())
                    .body(Result.fail(ResultCode.PARAM_INVALID));
        }
        InputStream stream = contentService.openStream(uuid, range.start(), range.end());
        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                .contentType(contentType)
                .header(HttpHeaders.CONTENT_RANGE, "bytes " + range.start() + "-" + range.end() + "/" + meta.totalSize())
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .contentLength(range.length())
                .body(new InputStreamResource(stream));
    }

    private ResponseEntity<?> fullContent(String uuid, ContentMeta meta, MediaType contentType) {
        InputStream stream = contentService.openStream(uuid, 0, -1);
        return ResponseEntity.ok()
                .contentType(contentType)
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .contentLength(meta.totalSize())
                .body(new InputStreamResource(stream));
    }
}
