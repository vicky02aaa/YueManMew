package com.yuemanmew.infrastructure.storage;

/** Reference to a persisted file: server-generated uuid and byte size. */
public class StoredFile {

    private final String uuid;
    private final long size;

    private StoredFile(String uuid, long size) {
        this.uuid = uuid;
        this.size = size;
    }

    /**
     * Creates a stored file reference.
     *
     * @param uuid server-generated uuid (also the file name)
     * @param size byte size
     * @return reference
     */
    public static StoredFile of(String uuid, long size) {
        return new StoredFile(uuid, size);
    }

    /** @return server-generated uuid */
    public String getUuid() {
        return uuid;
    }

    /** @return byte size */
    public long getSize() {
        return size;
    }
}
