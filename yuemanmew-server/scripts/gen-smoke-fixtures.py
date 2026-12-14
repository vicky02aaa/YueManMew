"""U3 冒烟测试夹具生成：最小 EPUB / PDF / TXT 文件（写入 .smoke/smoke-fixtures）。"""
import os
import zipfile

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'smoke-fixtures')
os.makedirs(OUT, exist_ok=True)

# ---------- TXT（UTF-8，三个章节） ----------
txt_lines = ['第一章 开端', '正文甲：阅漫喵冒烟测试。', '正文乙。', '第二章 转折', '正文丙。', '第三章 结局', '正文丁。']
with open(os.path.join(OUT, 'smoke.txt'), 'w', encoding='utf-8') as f:
    f.write('\n'.join(txt_lines))

# ---------- PDF（2 页，手写对象，无 xref —— 只需 %PDF- 头与 /Type /Page 计数） ----------
pdf = """%PDF-1.4
1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj
2 0 obj<</Type/Pages/Kids[3 0 R 4 0 R]/Count 2>>endobj
3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 612 792]>>endobj
4 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 612 792]>>endobj
trailer<</Root 1 0 R/Size 5>>
%%EOF
"""
with open(os.path.join(OUT, 'smoke.pdf'), 'wb') as f:
    f.write(pdf.encode('ascii'))

# ---------- EPUB（mimetype 首条目 STORED + container.xml + OPF + NCX + 3 章） ----------
container = (
    '<?xml version="1.0"?>'
    '<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">'
    '<rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>'
    '</rootfiles></container>'
)
opf = (
    '<?xml version="1.0"?>'
    '<package xmlns="http://www.idpf.org/2007/opf" version="2.0" unique-identifier="bookid">'
    '<metadata xmlns:dc="http://purl.org/dc/elements/1.1/">'
    '<dc:title>冒烟测试电子书</dc:title><dc:creator>寇豆码</dc:creator>'
    '<dc:identifier id="bookid">urn:uuid:smoke-0001</dc:identifier>'
    '</metadata>'
    '<manifest>'
    '<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>'
    '<item id="c1" href="ch1.xhtml" media-type="application/xhtml+xml"/>'
    '<item id="c2" href="ch2.xhtml" media-type="application/xhtml+xml"/>'
    '<item id="c3" href="ch3.xhtml" media-type="application/xhtml+xml"/>'
    '</manifest>'
    '<spine toc="ncx"><itemref idref="c1"/><itemref idref="c2"/><itemref idref="c3"/></spine>'
    '</package>'
)
nav_points = ''.join(
    f'<navPoint id="n{i}" playOrder="{i}"><navLabel><text>第{i}章</text></navLabel>'
    f'<content src="ch{i}.xhtml"/></navPoint>'
    for i in (1, 2, 3)
)
ncx = (
    '<?xml version="1.0"?>'
    '<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">'
    '<head/><docTitle><text>冒烟测试电子书</text></docTitle>'
    f'<navMap>{nav_points}</navMap></ncx>'
)
epub_path = os.path.join(OUT, 'smoke.epub')
with zipfile.ZipFile(epub_path, 'w') as z:
    z.writestr(zipfile.ZipInfo('mimetype'), 'application/epub+zip', compress_type=zipfile.ZIP_STORED)
    z.writestr('META-INF/container.xml', container)
    z.writestr('OEBPS/content.opf', opf)
    z.writestr('OEBPS/toc.ncx', ncx)
    for i in (1, 2, 3):
        z.writestr(
            f'OEBPS/ch{i}.xhtml',
            f'<html xmlns="http://www.w3.org/1999/xhtml"><head><title>第{i}章</title></head>'
            f'<body><h1>第{i}章</h1><p>冒烟测试章节内容 {i}。</p></body></html>',
        )

print('fixtures written to', OUT)
for name in ('smoke.epub', 'smoke.pdf', 'smoke.txt'):
    path = os.path.join(OUT, name)
    print(name, os.path.getsize(path), 'bytes')
