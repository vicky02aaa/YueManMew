package com.yuemanmew.infrastructure.storage.impl;

import com.yuemanmew.common.config.StorageProperties;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.infrastructure.storage.FileStorage;
import com.yuemanmew.infrastructure.storage.StoredFile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Local-disk {@link FileStorage} implementation: UUID file names, temp-file plus
 * atomic rename writes, pre-write disk space guard and random-access range streams.
 *
 * <p>Assumption: the caller does not know the content size up front (TXT transcoding
 * changes it), so the disk guard checks a minimum free-space floor before writing;
 * the space probe is a protected method so tests can simulate saturation.</p>
 */
@Slf4j
@Component
public class LocalDiskStorage implements FileStorage {

    private static final long MIN_FREE_BYTES = 1024L * 1024L;
    private static final String TEMP_SUFFIX = ".tmp";

    private final Path rootPath;

    /**
     * Creates the storage and ensures the root directory exists.
     *
     * @param storageProperties storage configuration
     */
    public LocalDiskStorage(StorageProperties storageProperties) {
        this.rootPath = Paths.get(storageProperties.getRootPath()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootPath);
        } catch (IOException exception) {
            throw new IllegalStateException("无法创建存储根目录: " + rootPath, exception);
        }
    }

    @Override
    public StoredFile save(InputStream content, String originalFileName) {
        String uuid = UUID.randomUUID().toString();
        Path target = resolve(uuid);
        Path temp = rootPath.resolve(uuid + TEMP_SUFFIX);
        if (usableSpace() < MIN_FREE_BYTES) {
            throw new BizException(ResultCode.FILE_UNSAFE, "服务器存储空间不足");
        }
        long size;
        try (InputStream in = content) {
            Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
            size = Files.size(temp);
            moveToTarget(temp, target);
        } catch (IOException | RuntimeException exception) {
            deleteQuietly(temp);
            if (exception instanceof BizException businessException) {
                throw businessException;
            }
            throw new BizException(ResultCode.INTERNAL_ERROR, "文件写入失败");
        }
        log.info("Stored file uuid={} size={} originalNameLength={}", uuid, size,
                originalFileName == null ? 0 : originalFileName.length());
        return StoredFile.of(uuid, size);
    }

    @Override
    public InputStream openStream(String uuid, long start, long end) {
        Path file = resolve(uuid);
        if (!Files.isRegularFile(file)) {
            throw new BizException(ResultCode.BOOK_NOT_FOUND);
        }
        try {
            long size = Files.size(file);
            long safeEnd = end < 0 ? size - 1 : Math.min(end, size - 1);
            if (start < 0 || start > safeEnd) {
                throw new BizException(ResultCode.PARAM_INVALID);
            }
            FileChannel channel = FileChannel.open(file, StandardOpenOption.READ);
            channel.position(start);
            return new BoundedChannelInputStream(channel, safeEnd - start + 1);
        } catch (IOException exception) {
            throw new BizException(ResultCode.INTERNAL_ERROR, "文件读取失败");
        }
    }

    @Override
    public void delete(String uuid) {
        try {
            Files.deleteIfExists(resolve(uuid));
        } catch (IOException exception) {
            log.warn("删除存储文件失败 uuid={}", uuid, exception);
        }
    }

    @Override
    public boolean exists(String uuid) {
        return Files.isRegularFile(resolve(uuid));
    }

    /**
     * Free-space probe on the storage root; overridable by tests to simulate
     * a saturated disk.
     *
     * @return usable bytes on the root file store
     */
    protected long usableSpace() {
        return rootPath.toFile().getUsableSpace();
    }

    /**
     * Moves the temp file to its final target. Prefers {@code ATOMIC_MOVE}; on
     * {@code AtomicMoveNotSupportedException} (e.g. temp and target on different
     * volumes, Docs/09 B-9) it falls back to a non-atomic {@code REPLACE_EXISTING}
     * move — a half-written target is theoretically possible in that window, so
     * deployments must keep the temp directory on the same volume as the storage root.
     */
    private void moveToTarget(Path temp, Path target) throws IOException {
        try {
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private Path resolve(String uuid) {
        if (uuid == null || uuid.isBlank() || uuid.contains("/") || uuid.contains("\\") || uuid.contains("..")) {
            throw new BizException(ResultCode.PARAM_INVALID);
        }
        return rootPath.resolve(uuid);
    }

    private void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            log.warn("清理临时文件失败 path={}", file, exception);
        }
    }

    /** Fixed-length stream over a positioned file channel; closing it closes the channel. */
    private static final class BoundedChannelInputStream extends InputStream {

        private final FileChannel channel;
        private long remaining;

        private BoundedChannelInputStream(FileChannel channel, long length) {
            this.channel = channel;
            this.remaining = length;
        }

        @Override
        public int read() throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            ByteBuffer single = ByteBuffer.allocate(1);
            int read = channel.read(single);
            if (read <= 0) {
                return -1;
            }
            remaining -= read;
            return single.get(0) & 0xFF;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            int bounded = (int) Math.min(length, remaining);
            int read = channel.read(ByteBuffer.wrap(buffer, offset, bounded));
            if (read > 0) {
                remaining -= read;
            }
            return read;
        }

        @Override
        public void close() throws IOException {
            channel.close();
        }
    }
}
