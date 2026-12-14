package com.yuemanmew.module.reader.service;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import org.springframework.stereotype.Service;

/**
 * Single-segment Range header parsing ({@code bytes=start-end} / {@code start-} /
 * {@code -suffix}), closed interval, end clamped to {@code totalSize-1}.
 *
 * <p>Multi-segment, syntactically invalid or unsatisfiable ranges raise
 * {@code BizException(PARAM_INVALID)} which the controller surfaces as HTTP 416
 * with body code 1001 (Docs/08 §3.3-⑥, §8-1).</p>
 */
@Service
public class RangeService {

    private static final String UNIT = "bytes";

    /**
     * Parses a Range header against a known total size.
     *
     * @param rangeHeader raw Range header value
     * @param totalSize   stored file byte size
     * @return clamped single-segment range
     * @throws BizException PARAM_INVALID for invalid/unsatisfiable/multi-segment ranges
     */
    public RangeSpec parse(String rangeHeader, long totalSize) {
        if (rangeHeader == null || rangeHeader.isBlank()) {
            throw invalid();
        }
        String normalized = rangeHeader.trim();
        int unitEnd = normalized.indexOf('=');
        if (unitEnd < 0 || !UNIT.equalsIgnoreCase(normalized.substring(0, unitEnd).trim())) {
            throw invalid();
        }
        String spec = normalized.substring(unitEnd + 1).trim();
        if (spec.indexOf(',') >= 0) {
            throw invalid();
        }
        int dash = spec.indexOf('-');
        if (dash < 0) {
            throw invalid();
        }
        String startToken = spec.substring(0, dash).trim();
        String endToken = spec.substring(dash + 1).trim();
        if (!startToken.isEmpty()) {
            return parseByPosition(startToken, endToken, totalSize);
        }
        return parseSuffix(endToken, totalSize);
    }

    private RangeSpec parseByPosition(String startToken, String endToken, long totalSize) {
        long start = parseLong(startToken);
        if (start >= totalSize) {
            throw invalid();
        }
        long end = endToken.isEmpty() ? totalSize - 1 : parseLong(endToken);
        if (end < start) {
            throw invalid();
        }
        return new RangeSpec(start, Math.min(end, totalSize - 1));
    }

    private RangeSpec parseSuffix(String endToken, long totalSize) {
        long suffixLength = parseLong(endToken);
        if (suffixLength <= 0 || totalSize <= 0) {
            throw invalid();
        }
        long start = Math.max(0L, totalSize - suffixLength);
        return new RangeSpec(start, totalSize - 1);
    }

    private long parseLong(String token) {
        if (token.isEmpty()) {
            throw invalid();
        }
        try {
            return Long.parseLong(token);
        } catch (NumberFormatException exception) {
            throw invalid();
        }
    }

    private BizException invalid() {
        return new BizException(ResultCode.PARAM_INVALID);
    }
}
