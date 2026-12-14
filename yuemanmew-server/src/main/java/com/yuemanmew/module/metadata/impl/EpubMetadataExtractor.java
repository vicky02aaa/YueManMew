package com.yuemanmew.module.metadata.impl;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.module.book.enums.BookFormat;
import com.yuemanmew.module.metadata.MetadataExtractor;
import com.yuemanmew.module.metadata.entity.BookMetadata;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/**
 * EPUB metadata extractor: container.xml → OPF (dc:title/dc:creator/spine count) →
 * NCX navMap chapter count, parsed with jsoup XML mode. Small metadata files
 * (container/opf/ncx) are cached during the single streaming pass; structural
 * failures (no container.xml, missing/unparseable OPF) reject the file as 1002.
 */
@Slf4j
@Component
public class EpubMetadataExtractor implements MetadataExtractor {

    private static final String CONTAINER_PATH = "META-INF/container.xml";
    private static final long METADATA_FILE_CACHE_LIMIT = 4L * 1024L * 1024L;

    @Override
    public BookFormat format() {
        return BookFormat.EPUB;
    }

    @Override
    public BookMetadata extract(InputStream content) {
        Map<String, byte[]> cached = readMetadataEntries(content);
        String containerXml = asText(cached.get(CONTAINER_PATH));
        if (containerXml == null) {
            throw invalid("缺少 META-INF/container.xml");
        }
        String opfPath = parseRootFilePath(containerXml);
        byte[] opfBytes = cached.get(opfPath);
        if (opfBytes == null) {
            throw invalid("container.xml 指向的 OPF 文件缺失: " + opfPath);
        }
        Document opf = parseXml(asText(opfBytes), opfPath);

        BookMetadata metadata = BookMetadata.empty();
        metadata.setTitle(namespacedValue(opf, "title"));
        metadata.setAuthor(namespacedValue(opf, "creator"));
        metadata.setSpineCount(countSpineItems(opf));

        String ncxPath = resolveNcxPath(opf);
        byte[] ncxBytes = null;
        if (ncxPath != null) {
            ncxBytes = cached.get(resolveAgainstOpfDirectory(opfPath, ncxPath));
        }
        if (ncxBytes == null) {
            ncxBytes = singleCachedBySuffix(cached, ".ncx");
        }
        if (ncxBytes != null) {
            metadata.setChapterCount(countNavPoints(parseXml(asText(ncxBytes), ncxPath)));
        }
        return metadata;
    }

    /** NCX/chapter hrefs are relative to the OPF directory; normalize to archive paths. */
    private String resolveAgainstOpfDirectory(String opfPath, String href) {
        if (href == null || href.isBlank() || href.contains("/") || !opfPath.contains("/")) {
            return href;
        }
        return opfPath.substring(0, opfPath.lastIndexOf('/') + 1) + href;
    }

    private byte[] singleCachedBySuffix(Map<String, byte[]> cached, String suffix) {
        byte[] found = null;
        for (Map.Entry<String, byte[]> entry : cached.entrySet()) {
            if (!entry.getKey().toLowerCase(java.util.Locale.ROOT).endsWith(suffix)) {
                continue;
            }
            if (found != null) {
                return null;
            }
            found = entry.getValue();
        }
        return found;
    }

    private Map<String, byte[]> readMetadataEntries(InputStream content) {
        Map<String, byte[]> cached = new HashMap<>();
        try (ZipInputStream zipStream = new ZipInputStream(content, StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zipStream.getNextEntry()) != null) {
                String name = entry.getName();
                boolean isMetadata = CONTAINER_PATH.equals(name)
                        || name.toLowerCase(java.util.Locale.ROOT).endsWith(".opf")
                        || name.toLowerCase(java.util.Locale.ROOT).endsWith(".ncx");
                if (isMetadata && entry.getSize() <= METADATA_FILE_CACHE_LIMIT) {
                    cached.put(name, readBounded(zipStream, METADATA_FILE_CACHE_LIMIT));
                }
            }
        } catch (IOException | IllegalArgumentException exception) {
            throw invalid("EPUB 结构非法，无法解析元数据");
        }
        return cached;
    }

    private String parseRootFilePath(String containerXml) {
        Document document = parseXml(containerXml, CONTAINER_PATH);
        Element rootFile = document.selectFirst("rootfile");
        if (rootFile == null || rootFile.attr("full-path").isBlank()) {
            throw invalid("container.xml 缺少 rootfile 定义");
        }
        return rootFile.attr("full-path");
    }

    private Integer countSpineItems(Document opf) {
        Element spine = opf.selectFirst("spine");
        return spine == null ? null : spine.select("itemref").size();
    }

    private String resolveNcxPath(Document opf) {
        Element manifest = opf.selectFirst("manifest");
        if (manifest == null) {
            return null;
        }
        String spineTocId = null;
        Element spine = opf.selectFirst("spine");
        if (spine != null && !spine.attr("toc").isBlank()) {
            spineTocId = spine.attr("toc");
        }
        for (Element item : manifest.select("item")) {
            boolean declaredToc = spineTocId != null && spineTocId.equals(item.attr("id"));
            boolean ncxMediaType = "application/x-dtbncx+xml".equals(item.attr("media-type"));
            if (declaredToc || ncxMediaType) {
                return item.attr("href");
            }
        }
        return null;
    }

    private Integer countNavPoints(Document ncx) {
        Element navMap = ncx.selectFirst("navMap");
        return navMap == null ? null : navMap.getElementsByTag("navPoint").size();
    }

    private String namespacedValue(Document opf, String localName) {
        Element metadata = opf.selectFirst("metadata");
        if (metadata == null) {
            return null;
        }
        for (Element element : metadata.children()) {
            String tagName = element.tagName();
            if (tagName.equals(localName) || tagName.endsWith(":" + localName)) {
                String text = element.text();
                return text.isBlank() ? null : text;
            }
        }
        return null;
    }

    private Document parseXml(String xml, String sourceName) {
        if (xml == null || xml.isBlank()) {
            throw invalid("EPUB 元数据文件为空: " + sourceName);
        }
        try {
            return Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser());
        } catch (RuntimeException exception) {
            throw invalid("EPUB 元数据解析失败: " + sourceName);
        }
    }

    private byte[] readBounded(InputStream in, long limit) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        long total = 0;
        int read;
        while ((read = in.read(chunk)) != -1) {
            total += read;
            if (total > limit) {
                return new byte[0];
            }
            buffer.write(chunk, 0, read);
        }
        return buffer.toByteArray();
    }

    private String asText(byte[] bytes) {
        return bytes == null || bytes.length == 0 ? null : new String(bytes, StandardCharsets.UTF_8);
    }

    private BizException invalid(String detail) {
        log.info("EPUB 元数据解析拒绝 detail={}", detail);
        return new BizException(ResultCode.FILE_TYPE_INVALID);
    }
}
