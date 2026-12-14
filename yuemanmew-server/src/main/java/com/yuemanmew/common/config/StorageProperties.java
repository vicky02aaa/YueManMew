package com.yuemanmew.common.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Storage paths and upload limits. Registered via {@code @EnableConfigurationProperties}, not a component. */
@ConfigurationProperties(prefix = "yue.file")
public class StorageProperties {

    private String rootPath = "./storage";
    private int maxUploadMb = 500;
    private int maxUncompressedMb = 500;
    private List<String> allowedFormats = new ArrayList<>(List.of("EPUB", "PDF", "TXT"));
    private int zipMaxEntries = 10000;
    private int zipRatioThreshold = 200;
    private long zipSuspiciousMinBytes = 10L * 1024L * 1024L;

    public String getRootPath() {
        return rootPath;
    }

    public void setRootPath(String rootPath) {
        this.rootPath = rootPath;
    }

    public int getMaxUploadMb() {
        return maxUploadMb;
    }

    public void setMaxUploadMb(int maxUploadMb) {
        this.maxUploadMb = maxUploadMb;
    }

    public int getMaxUncompressedMb() {
        return maxUncompressedMb;
    }

    public void setMaxUncompressedMb(int maxUncompressedMb) {
        this.maxUncompressedMb = maxUncompressedMb;
    }

    public List<String> getAllowedFormats() {
        return allowedFormats;
    }

    public void setAllowedFormats(List<String> allowedFormats) {
        this.allowedFormats = allowedFormats;
    }

    /** @return maximum number of zip entries accepted */
    public int getZipMaxEntries() {
        return zipMaxEntries;
    }

    public void setZipMaxEntries(int zipMaxEntries) {
        this.zipMaxEntries = zipMaxEntries;
    }

    /** @return per-entry compression ratio above which entries are suspicious */
    public int getZipRatioThreshold() {
        return zipRatioThreshold;
    }

    public void setZipRatioThreshold(int zipRatioThreshold) {
        this.zipRatioThreshold = zipRatioThreshold;
    }

    /** @return minimum uncompressed entry size before the ratio rule applies */
    public long getZipSuspiciousMinBytes() {
        return zipSuspiciousMinBytes;
    }

    public void setZipSuspiciousMinBytes(long zipSuspiciousMinBytes) {
        this.zipSuspiciousMinBytes = zipSuspiciousMinBytes;
    }
}
