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
}
