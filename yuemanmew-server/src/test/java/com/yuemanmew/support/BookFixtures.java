package com.yuemanmew.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Programmatic fixture factory shared by U1 unit and integration tests.
 *
 * <p>Fixtures are generated in code instead of committed binaries so that every
 * test always runs against structurally consistent samples (Docs/08 B30).</p>
 */
public final class BookFixtures {

    /** OCF mandatory mimetype value carried by the first EPUB entry. */
    public static final String EPUB_MIMETYPE = "application/epub+zip";

    private static final byte[] MIMETYPE = EPUB_MIMETYPE.getBytes(StandardCharsets.US_ASCII);

    private BookFixtures() {
    }

    /**
     * Builds a valid EPUB (OCF): stored {@code mimetype} first entry, container.xml
     * pointing to an OPF with title/creator and a 3-item spine.
     *
     * @return epub bytes
     */
    public static byte[] validEpub() {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("META-INF/container.xml", containerXml().getBytes(StandardCharsets.UTF_8));
        entries.put("OEBPS/content.opf", contentOpf("测试电子书", "张三").getBytes(StandardCharsets.UTF_8));
        entries.put("OEBPS/toc.ncx", tocNcx("测试电子书").getBytes(StandardCharsets.UTF_8));
        for (int chapter = 1; chapter <= 3; chapter++) {
            entries.put("OEBPS/chapter" + chapter + ".xhtml", chapterXml(chapter).getBytes(StandardCharsets.UTF_8));
        }
        return epubOf(entries);
    }

    /**
     * Builds an EPUB-structured zip whose first entry is the stored {@code mimetype},
     * followed by the given body entries.
     *
     * @param bodyEntries ordered body entries
     * @return epub bytes
     */
    public static byte[] epubOf(Map<String, byte[]> bodyEntries) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ZipOutputStream zipStream = new ZipOutputStream(buffer, StandardCharsets.UTF_8)) {
            CRC32 crc = new CRC32();
            crc.update(MIMETYPE);
            ZipEntry mimetype = new ZipEntry("mimetype");
            mimetype.setMethod(ZipEntry.STORED);
            mimetype.setSize(MIMETYPE.length);
            mimetype.setCrc(crc.getValue());
            zipStream.putNextEntry(mimetype);
            zipStream.write(MIMETYPE);
            zipStream.closeEntry();
            for (Map.Entry<String, byte[]> entry : bodyEntries.entrySet()) {
                zipStream.putNextEntry(new ZipEntry(entry.getKey()));
                zipStream.write(entry.getValue());
                zipStream.closeEntry();
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return buffer.toByteArray();
    }

    /**
     * Builds a plain zip with the given entries (deflated, UTF-8 names).
     *
     * @param entries ordered entries
     * @return zip bytes
     */
    public static byte[] zipOf(Map<String, byte[]> entries) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ZipOutputStream zipStream = new ZipOutputStream(buffer, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zipStream.putNextEntry(new ZipEntry(entry.getKey()));
                zipStream.write(entry.getValue());
                zipStream.closeEntry();
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return buffer.toByteArray();
    }

    /**
     * Builds a nested zip with the given number of zip layers.
     *
     * @param layers zip layers including the outermost archive; 1 means no nesting
     * @return zip bytes
     */
    public static byte[] nestedZip(int layers) {
        byte[] current = zipOf(Map.of("payload.txt", "nested payload".getBytes(StandardCharsets.UTF_8)));
        for (int level = 1; level < layers; level++) {
            current = zipOf(Map.of("layer" + level + ".zip", current));
        }
        return current;
    }

    /**
     * Builds an EPUB-structured archive containing one highly compressible entry
     * (ratio far above 200 once the suspicious-size threshold is scaled down in tests).
     *
     * @param uncompressedSize bytes of zeros carried by the bomb entry
     * @return epub bytes
     */
    public static byte[] bombEpub(long uncompressedSize) {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("bomb.txt", new byte[(int) uncompressedSize]);
        return epubOf(entries);
    }

    /**
     * Builds an EPUB-structured archive containing a {@code ../} traversal entry.
     *
     * @return epub bytes
     */
    public static byte[] traversalEpub() {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("../evil.txt", "evil".getBytes(StandardCharsets.UTF_8));
        return epubOf(entries);
    }

    /**
     * Builds a deeply nested archive (3 zip layers) wrapped in EPUB structure.
     *
     * @return epub bytes
     */
    public static byte[] deepNestedEpub() {
        return epubOf(Map.of("nested.zip", nestedZip(3)));
    }

    /**
     * Builds an exe-like payload (PE header + binary blob) used to impersonate books.
     *
     * @return exe bytes
     */
    public static byte[] exeBytes() {
        byte[] bytes = new byte[2048];
        bytes[0] = 'M';
        bytes[1] = 'Z';
        bytes[2] = (byte) 0x90;
        bytes[3] = 0x03;
        bytes[64] = (byte) 0xFF;
        bytes[65] = 0x00;
        bytes[100] = 0x00;
        return bytes;
    }

    /** @return exe payload named as an epub file (impersonation sample) */
    public static byte[] fakeEpub() {
        return exeBytes();
    }

    /**
     * Builds a minimal structurally sound PDF with the given page count.
     *
     * @param pages page count (>= 1)
     * @return pdf bytes
     */
    public static byte[] pdfBytes(int pages) {
        StringBuilder pdf = new StringBuilder();
        pdf.append("%PDF-1.4\n");
        pdf.append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        StringBuilder kids = new StringBuilder("[");
        for (int page = 0; page < pages; page++) {
            if (page > 0) {
                kids.append(' ');
            }
            kids.append(3 + page).append(" 0 R");
        }
        kids.append(']');
        pdf.append("2 0 obj\n<< /Type /Pages /Kids ").append(kids).append(" /Count ").append(pages).append(" >>\nendobj\n");
        for (int page = 0; page < pages; page++) {
            pdf.append(3 + page).append(" 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>\nendobj\n");
        }
        pdf.append("trailer\n<< /Root 1 0 R >>\n%%EOF\n");
        return pdf.toString().getBytes(StandardCharsets.US_ASCII);
    }

    /** @return multi-line UTF-8 Chinese plain text */
    public static byte[] utf8Text() {
        return ("少年闰土\n第一段：深蓝的天空中挂着一轮金黄的圆月。\n第二段：海边沙地种着一望无际的碧绿的西瓜。\n").getBytes(StandardCharsets.UTF_8);
    }

    /** @return the same UTF-8 text prefixed with a UTF-8 BOM */
    public static byte[] utf8BomText() {
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] body = utf8Text();
        byte[] result = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, result, 0, bom.length);
        System.arraycopy(body, 0, result, bom.length, body.length);
        return result;
    }

    /** @return Chinese plain text encoded in GBK */
    public static byte[] gbkText() {
        try {
            return "这是GBK编码的中文内容，用于上传编码识别测试。".getBytes("GBK");
        } catch (IOException exception) {
            throw new IllegalStateException("GBK charset missing", exception);
        }
    }

    /** @return chapter-structured Chinese plain text encoded in GBK（第X章 x3） */
    public static byte[] gbkChapterText() {
        try {
            return gbkChapterString().getBytes("GBK");
        } catch (IOException exception) {
            throw new IllegalStateException("GBK charset missing", exception);
        }
    }

    /** @return the same chapter text as a String (expected UTF-8 transcode target) */
    public static String gbkChapterString() {
        return "第一章 少年闰土\n深蓝的天空中挂着一轮金黄的圆月，下面是海边的沙地。\n"
                + "第二章 故乡\n海边沙地种着一望无际的碧绿的西瓜，其间有一个十一二岁的少年。\n"
                + "第三章 离别\n我冒了严寒，回到相隔二千余里，别了二十余年的故乡去。\n";
    }

    /** @return traditional Chinese plain text encoded in Big5 */
    public static byte[] big5Text() {
        try {
            String text = "這是BIG5編碼的繁體中文測試內容，用於上傳編碼識別測試。繁體字型編碼包含常用的國字與符號，"
                    + "測試文字需要足夠長度才能讓偵測器達到足夠信心水準，所以這裡重複一段說明文字以增加樣本數量。";
            return text.getBytes("Big5");
        } catch (IOException exception) {
            throw new IllegalStateException("Big5 charset missing", exception);
        }
    }

    /**
     * Builds a binary blob (guaranteed NUL byte) that must never be judged as TXT.
     *
     * @return binary bytes
     */
    public static byte[] binaryBlob() {
        byte[] bytes = new byte[4096];
        java.util.Random random = new java.util.Random(42L);
        random.nextBytes(bytes);
        bytes[100] = 0x00;
        return bytes;
    }

    /**
     * Builds a single-entry STORED zip by hand (no data descriptor): local header
     * carries the real crc/sizes, which makes the declared-size patch effective
     * for forging tests.
     *
     * @param name entry name
     * @param data entry content
     * @return zip bytes
     */
    public static byte[] storedZip(String name, byte[] data) {
        java.nio.ByteBuffer buffer = java.nio.ByteBuffer.allocate(200 + name.length() + data.length);
        CRC32 crc = new CRC32();
        crc.update(data);
        long crcValue = crc.getValue();
        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        int localOffset = 0;

        // local file header
        buffer.put(new byte[]{'P', 'K', 0x03, 0x04});
        buffer.putShort((short) 20);          // version needed
        buffer.putShort((short) 0);           // flags: no data descriptor
        buffer.putShort((short) 0);           // method: stored
        buffer.putShort((short) 0);           // mod time
        buffer.putShort((short) 0);           // mod date
        buffer.putInt((int) crcValue);
        buffer.putInt(data.length);           // compressed size
        buffer.putInt(data.length);           // uncompressed size
        buffer.putShort((short) nameBytes.length);
        buffer.putShort((short) 0);           // extra length
        buffer.put(nameBytes);
        buffer.put(data);

        int centralOffset = buffer.position();
        int cdSize = 46 + nameBytes.length;

        // central directory record
        buffer.put(new byte[]{'P', 'K', 0x01, 0x02});
        buffer.putShort((short) 20);          // version made by
        buffer.putShort((short) 20);          // version needed
        buffer.putShort((short) 0);           // flags
        buffer.putShort((short) 0);           // method
        buffer.putShort((short) 0);           // mod time
        buffer.putShort((short) 0);           // mod date
        buffer.putInt((int) crcValue);
        buffer.putInt(data.length);
        buffer.putInt(data.length);
        buffer.putShort((short) nameBytes.length);
        buffer.putShort((short) 0);           // extra
        buffer.putShort((short) 0);           // comment
        buffer.putShort((short) 0);           // disk number
        buffer.putShort((short) 0);           // internal attrs
        buffer.putInt(0);                     // external attrs
        buffer.putInt(localOffset);
        buffer.put(nameBytes);

        // end of central directory
        buffer.put(new byte[]{'P', 'K', 0x05, 0x06});
        buffer.putShort((short) 0);
        buffer.putShort((short) 0);
        buffer.putShort((short) 1);
        buffer.putShort((short) 1);
        buffer.putInt(cdSize);
        buffer.putInt(centralOffset);
        buffer.putShort((short) 0);

        return java.util.Arrays.copyOf(buffer.array(), buffer.position());
    }

    /**
     * Rewrites the declared uncompressed size of one entry in a hand-built zip:
     * both the local file header (offset +22) and the central directory record
     * (offset +24) are patched with the fake 4-byte little-endian value.
     *
     * @param zip        source zip bytes (entries written with known sizes)
     * @param entryIndex zero-based index of the entry among local headers
     * @param fakeSize   forged uncompressed size
     * @return patched zip bytes
     */
    public static byte[] patchDeclaredUncompressedSize(byte[] zip, int entryIndex, long fakeSize) {
        byte[] patched = zip.clone();
        int[] localOffsets = signatureOffsets(patched, new byte[]{'P', 'K', 0x03, 0x04});
        int[] centralOffsets = signatureOffsets(patched, new byte[]{'P', 'K', 0x01, 0x02});
        if (entryIndex >= localOffsets.length || entryIndex >= centralOffsets.length) {
            throw new IllegalArgumentException("entry index out of range");
        }
        writeIntLe(patched, localOffsets[entryIndex] + 22, fakeSize);
        writeIntLe(patched, centralOffsets[entryIndex] + 24, fakeSize);
        return patched;
    }

    private static int[] signatureOffsets(byte[] data, byte[] signature) {
        java.util.List<Integer> offsets = new java.util.ArrayList<>();
        outer:
        for (int index = 0; index <= data.length - signature.length; index++) {
            for (int offset = 0; offset < signature.length; offset++) {
                if (data[index + offset] != signature[offset]) {
                    continue outer;
                }
            }
            offsets.add(index);
        }
        return offsets.stream().mapToInt(Integer::intValue).toArray();
    }

    private static void writeIntLe(byte[] data, int offset, long value) {
        data[offset] = (byte) value;
        data[offset + 1] = (byte) (value >>> 8);
        data[offset + 2] = (byte) (value >>> 16);
        data[offset + 3] = (byte) (value >>> 24);
    }

    private static String containerXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\">\n"
                + "  <rootfiles>\n"
                + "    <rootfile full-path=\"OEBPS/content.opf\" media-type=\"application/oebps-package+xml\"/>\n"
                + "  </rootfiles>\n"
                + "</container>\n";
    }

    private static String contentOpf(String title, String creator) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"2.0\" unique-identifier=\"book-id\">\n"
                + "  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n"
                + "    <dc:title>" + title + "</dc:title>\n"
                + "    <dc:creator>" + creator + "</dc:creator>\n"
                + "    <dc:identifier id=\"book-id\">urn:uuid:yuemanmew-fixture</dc:identifier>\n"
                + "  </metadata>\n"
                + "  <manifest>\n"
                + "    <item id=\"ncx\" href=\"toc.ncx\" media-type=\"application/x-dtbncx+xml\"/>\n"
                + "    <item id=\"ch1\" href=\"chapter1.xhtml\" media-type=\"application/xhtml+xml\"/>\n"
                + "    <item id=\"ch2\" href=\"chapter2.xhtml\" media-type=\"application/xhtml+xml\"/>\n"
                + "    <item id=\"ch3\" href=\"chapter3.xhtml\" media-type=\"application/xhtml+xml\"/>\n"
                + "  </manifest>\n"
                + "  <spine toc=\"ncx\">\n"
                + "    <itemref idref=\"ch1\"/>\n"
                + "    <itemref idref=\"ch2\"/>\n"
                + "    <itemref idref=\"ch3\"/>\n"
                + "  </spine>\n"
                + "</package>\n";
    }

    private static String chapterXml(int chapter) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<html xmlns=\"http://www.w3.org/1999/xhtml\">\n"
                + "  <head><title>第" + chapter + "章</title></head>\n"
                + "  <body><h1>第" + chapter + "章</h1><p>这是第" + chapter + "章的正文内容。</p></body>\n"
                + "</html>\n";
    }

    private static String tocNcx(String title) {
        StringBuilder navPoints = new StringBuilder();
        for (int chapter = 1; chapter <= 3; chapter++) {
            navPoints.append("    <navPoint id=\"np").append(chapter).append("\" playOrder=\"").append(chapter)
                    .append("\">\n")
                    .append("      <navLabel><text>第").append(chapter).append("章</text></navLabel>\n")
                    .append("      <content src=\"chapter").append(chapter).append(".xhtml\"/>\n")
                    .append("    </navPoint>\n");
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<ncx xmlns=\"http://www.daisy.org/z3986/2005/ncx/\" version=\"2005-1\">\n"
                + "  <head/>\n"
                + "  <docTitle><text>" + title + "</text></docTitle>\n"
                + "  <navMap>\n"
                + navPoints
                + "  </navMap>\n"
                + "</ncx>\n";
    }
}
