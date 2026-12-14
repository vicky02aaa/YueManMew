package com.yuemanmew.module.reader;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.reader.service.RangeService;
import com.yuemanmew.module.reader.service.RangeSpec;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Single-segment Range parsing contract: valid forms, clamping, invalid/unsatisfiable rejection. */
class RangeServiceTest {

    private static final long TOTAL = 2048L;

    private final RangeService rangeService = new RangeService();

    private BizException parseFails(String header, long total) {
        return assertThrows(BizException.class, () -> rangeService.parse(header, total));
    }

    @Test
    void closedRangeParsesExactly() {
        RangeSpec spec = rangeService.parse("bytes=0-1023", TOTAL);
        assertEquals(0L, spec.start());
        assertEquals(1023L, spec.end());
    }

    @Test
    void openEndedRangeGoesToFileEnd() {
        RangeSpec spec = rangeService.parse("bytes=100-", TOTAL);
        assertEquals(100L, spec.start());
        assertEquals(TOTAL - 1L, spec.end());
    }

    @Test
    void suffixRangeMeansLastNBytes() {
        RangeSpec spec = rangeService.parse("bytes=-50", TOTAL);
        assertEquals(TOTAL - 50L, spec.start());
        assertEquals(TOTAL - 1L, spec.end());
    }

    @Test
    void endBeyondFileSizeIsClamped() {
        RangeSpec spec = rangeService.parse("bytes=2000-99999", TOTAL);
        assertEquals(2000L, spec.start());
        assertEquals(TOTAL - 1L, spec.end());
    }

    @Test
    void whitespaceAroundTokensIsTolerated() {
        RangeSpec spec = rangeService.parse("bytes= 0 - 1023 ", TOTAL);
        assertEquals(0L, spec.start());
        assertEquals(1023L, spec.end());
    }

    @Test
    void unitPrefixIsCaseInsensitive() {
        RangeSpec spec = rangeService.parse("BYTES=0-1", TOTAL);
        assertEquals(0L, spec.start());
        assertEquals(1L, spec.end());
    }

    @Test
    void multiSegmentRangeIsRejected() {
        BizException exception = parseFails("bytes=0-1,5-9", TOTAL);
        assertEquals(ResultCode.PARAM_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void reversedRangeIsRejected() {
        BizException exception = parseFails("bytes=5-2", TOTAL);
        assertEquals(ResultCode.PARAM_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void startBeyondFileSizeIsUnsatisfiable() {
        BizException exception = parseFails("bytes=2048-3000", TOTAL);
        assertEquals(ResultCode.PARAM_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void zeroSuffixRangeIsUnsatisfiable() {
        BizException exception = parseFails("bytes=-0", TOTAL);
        assertEquals(ResultCode.PARAM_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void wrongUnitPrefixIsRejected() {
        parseFails("items=0-5", TOTAL);
    }

    @Test
    void nonNumericTokensAreRejected() {
        parseFails("bytes=abc-5", TOTAL);
    }

    @Test
    void bareDashIsRejected() {
        parseFails("bytes=-", TOTAL);
    }

    @Test
    void emptyFileMakesAnyRangeUnsatisfiable() {
        parseFails("bytes=0-0", 0L);
    }
}
