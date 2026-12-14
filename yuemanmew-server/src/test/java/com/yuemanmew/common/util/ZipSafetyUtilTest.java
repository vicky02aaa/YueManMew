package com.yuemanmew.common.util;

import com.yuemanmew.common.config.StorageProperties;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.support.BookFixtures;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Zip bomb protection contract (Docs/01 §9.5): entry count, total uncompressed size,
 * per-entry compression ratio, path traversal and nesting depth.
 *
 * <p>Heavy thresholds are scaled down through {@link StorageProperties} so that no test
 * materializes 500MB payloads (allowed by Docs/08 §5.2 验证方式 1).</p>
 */
class ZipSafetyUtilTest {

    private static final long MB = 1024L * 1024L;

    private StorageProperties props(int maxUncompressedMb, int maxEntries, int ratioThreshold, long suspiciousMinBytes) {
        StorageProperties props = new StorageProperties();
        props.setMaxUncompressedMb(maxUncompressedMb);
        props.setZipMaxEntries(maxEntries);
        props.setZipRatioThreshold(ratioThreshold);
        props.setZipSuspiciousMinBytes(suspiciousMinBytes);
        return props;
    }

    private BizException validateUnsafe(byte[] zip, StorageProperties props) {
        return assertThrows(BizException.class, () -> ZipSafetyUtil.validate(new ByteArrayInputStream(zip), props));
    }

    @Test
    void validEpubPassesAllChecks() {
        assertDoesNotThrow(() -> ZipSafetyUtil.validate(new ByteArrayInputStream(BookFixtures.validEpub()),
                props(500, 10000, 200, 10 * MB)));
    }

    @Test
    void rejectHighRatioEntryAboveScaledThreshold() {
        // 600KB of zeros deflate to ~600 bytes: ratio ~1000, above scaled suspicious floor of 100KB.
        byte[] bomb = BookFixtures.bombEpub(600L * 1024L);
        BizException exception = validateUnsafe(bomb, props(500, 10000, 200, 100L * 1024L));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectFakeDeclaredSizeBomb() {
        // Hand-built stored entry (no data descriptor) lying about its uncompressed
        // size (declared 1 byte) must be rejected by the streaming validation.
        byte[] zip = BookFixtures.storedZip("bomb.bin", BookFixtures.binaryBlob());
        byte[] faked = BookFixtures.patchDeclaredUncompressedSize(zip, 0, 1L);
        BizException exception = validateUnsafe(faked, props(500, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectTotalUncompressedOverLimit() {
        // 2MB deflated zeros: ratio high but below the 10MB suspicious floor, so the
        // total-uncompressed rule (1MB limit) is the one that fires.
        byte[] bomb = BookFixtures.bombEpub(2L * MB);
        BizException exception = validateUnsafe(bomb, props(1, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectEntryCountOverLimit() {
        java.util.Map<String, byte[]> entries = new java.util.LinkedHashMap<>();
        for (int index = 0; index < 5; index++) {
            entries.put("file" + index + ".txt", ("content-" + index).getBytes());
        }
        byte[] zip = BookFixtures.zipOf(entries);
        BizException exception = validateUnsafe(zip, props(500, 3, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectParentDirectoryTraversalEntry() {
        byte[] zip = BookFixtures.zipOf(java.util.Map.of("../evil.txt", "evil".getBytes()));
        BizException exception = validateUnsafe(zip, props(500, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectBackslashTraversalEntry() {
        byte[] zip = BookFixtures.zipOf(java.util.Map.of("..\\evil.txt", "evil".getBytes()));
        BizException exception = validateUnsafe(zip, props(500, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectAbsoluteOrDrivePathEntry() {
        BizException absolute = validateUnsafe(BookFixtures.zipOf(java.util.Map.of("/etc/passwd", "x".getBytes())),
                props(500, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), absolute.getResultCode().getCode());
        BizException drive = validateUnsafe(BookFixtures.zipOf(java.util.Map.of("C:/evil.txt", "x".getBytes())),
                props(500, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), drive.getResultCode().getCode());
    }

    @Test
    void rejectNestedZipDeeperThanTwoLayers() {
        BizException exception = validateUnsafe(BookFixtures.nestedZip(3), props(500, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void allowNestedZipUpToTwoLayers() {
        assertDoesNotThrow(() -> ZipSafetyUtil.validate(new ByteArrayInputStream(BookFixtures.nestedZip(2)),
                props(500, 10000, 200, 10 * MB)));
    }

    @Test
    void rejectEntrySizeMismatchCorruption() {
        // Declared uncompressed size of the stored mimetype entry patched to 19 bytes
        // (real content 20 bytes): the streaming check must reject the mismatch.
        byte[] corrupted = BookFixtures.patchDeclaredUncompressedSize(BookFixtures.validEpub(), 0, 19L);
        BizException exception = validateUnsafe(corrupted, props(500, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void rejectNonZipContent() {
        BizException exception = validateUnsafe(BookFixtures.utf8Text(), props(500, 10000, 200, 10 * MB));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
    }
}
