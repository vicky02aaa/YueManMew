package com.yuemanmew.infrastructure.storage;

import com.yuemanmew.common.config.StorageProperties;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.infrastructure.storage.impl.LocalDiskStorage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Local disk storage contract: UUID naming, atomic write, range streams, disk-space guard. */
class LocalDiskStorageTest {

    @TempDir
    Path tempDir;

    private byte[] payload;

    @BeforeEach
    void setUp() {
        payload = new byte[1024];
        for (int index = 0; index < payload.length; index++) {
            payload[index] = (byte) (index % 251);
        }
    }

    private LocalDiskStorage newStorage() {
        StorageProperties props = new StorageProperties();
        props.setRootPath(tempDir.toString());
        return new LocalDiskStorage(props);
    }

    @Test
    void saveUsesUuidFileNameUnrelatedToOriginalName() throws IOException {
        LocalDiskStorage storage = newStorage();
        StoredFile stored = storage.save(new ByteArrayInputStream(payload), "我的秘密小说.epub");
        assertEquals(36, stored.getUuid().length());
        assertEquals(payload.length, stored.getSize());
        assertTrue(Files.isRegularFile(tempDir.resolve(stored.getUuid())));
        assertTrue(!stored.getUuid().contains("秘密"));
    }

    @Test
    void saveWritesExactBytes() throws IOException {
        LocalDiskStorage storage = newStorage();
        StoredFile stored = storage.save(new ByteArrayInputStream(payload), "book.epub");
        assertArrayEquals(payload, Files.readAllBytes(tempDir.resolve(stored.getUuid())));
    }

    @Test
    void interruptedWriteLeavesNoResidualFile() throws Exception {
        LocalDiskStorage storage = newStorage();
        InputStream failing = new InputStream() {
            private int written;

            @Override
            public int read() {
                if (written >= 100) {
                    throw new IllegalStateException("simulated mid-write failure");
                }
                written++;
                return 1;
            }
        };
        assertThrows(Exception.class, () -> storage.save(failing, "broken.epub"));
        try (Stream<Path> files = Files.list(tempDir)) {
            assertEquals(List.of(), files.toList(), "no temp or final files may remain");
        }
    }

    @Test
    void insufficientDiskSpaceThrowsFileUnsafeAndWritesNothing() {
        StorageProperties props = new StorageProperties();
        props.setRootPath(tempDir.toString());
        LocalDiskStorage storage = new LocalDiskStorage(props) {
            @Override
            protected long usableSpace() {
                return 0L;
            }
        };
        BizException exception = assertThrows(BizException.class,
                () -> storage.save(new ByteArrayInputStream(payload), "book.epub"));
        assertEquals(ResultCode.FILE_UNSAFE.getCode(), exception.getResultCode().getCode());
        assertTrue(exception.getMessage().contains("存储空间"));
        assertFalse(storage.exists("anything"));
    }

    @Test
    void openStreamFullRangeMatchesSource() throws IOException {
        LocalDiskStorage storage = newStorage();
        StoredFile stored = storage.save(new ByteArrayInputStream(payload), "book.epub");
        try (InputStream in = storage.openStream(stored.getUuid(), 0, -1)) {
            assertArrayEquals(payload, in.readAllBytes());
        }
    }

    @Test
    void openStreamIntervalMatchesSourceByteForByte() throws IOException {
        LocalDiskStorage storage = newStorage();
        StoredFile stored = storage.save(new ByteArrayInputStream(payload), "book.epub");
        try (InputStream in = storage.openStream(stored.getUuid(), 5, 9)) {
            byte[] slice = in.readAllBytes();
            assertEquals(5, slice.length, "closed interval [5,9] must yield exactly 5 bytes");
            byte[] expected = new byte[5];
            System.arraycopy(payload, 5, expected, 0, 5);
            assertArrayEquals(expected, slice);
        }
    }

    @Test
    void openStreamClampsEndBeyondFileSize() throws IOException {
        LocalDiskStorage storage = newStorage();
        StoredFile stored = storage.save(new ByteArrayInputStream(payload), "book.epub");
        try (InputStream in = storage.openStream(stored.getUuid(), 1020, 99999)) {
            byte[] slice = in.readAllBytes();
            assertEquals(4, slice.length, "end is clamped to size-1");
            assertArrayEquals(new byte[]{payload[1020], payload[1021], payload[1022], payload[1023]}, slice);
        }
    }

    @Test
    void openStreamMissingUuidThrowsBookNotFound() {
        LocalDiskStorage storage = newStorage();
        BizException exception = assertThrows(BizException.class,
                () -> storage.openStream("missing-uuid", 0, -1));
        assertEquals(ResultCode.BOOK_NOT_FOUND.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void deleteRemovesFileAndExistsReflectsState() throws IOException {
        LocalDiskStorage storage = newStorage();
        StoredFile stored = storage.save(
                new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8)), "book.epub");
        assertTrue(storage.exists(stored.getUuid()));
        storage.delete(stored.getUuid());
        assertFalse(storage.exists(stored.getUuid()));
        storage.delete(stored.getUuid());
    }
}
