/** 书籍格式枚举与展示名工具；格式标识与后端 BookFormat 对齐。 */

/** 后端支持的全部格式（含后续阶段预留格式）。 */
export const BOOK_FORMAT_VALUES: readonly BookFormat[] = [
  'EPUB',
  'PDF',
  'TXT',
  'CBZ',
  'CBR',
  'MOBI',
  'AZW3',
];

/** 一期可直接阅读的格式。 */
export const READABLE_FORMATS: readonly BookFormat[] = ['EPUB', 'PDF', 'TXT'];

/** 格式展示名。 */
export const BOOK_FORMAT_LABELS: Readonly<Record<BookFormat, string>> = {
  EPUB: 'EPUB 电子书',
  PDF: 'PDF 文档',
  TXT: 'TXT 文本',
  CBZ: 'CBZ 漫画',
  CBR: 'CBR 漫画',
  MOBI: 'MOBI 电子书',
  AZW3: 'AZW3 电子书',
};

/** 判断字符串是否为合法格式标识。 */
export function isBookFormat(value: string): value is BookFormat {
  return (BOOK_FORMAT_VALUES as readonly string[]).includes(value);
}

/** 取格式的中文展示名。 */
export function formatLabel(format: BookFormat): string {
  return BOOK_FORMAT_LABELS[format];
}

/** 由文件后缀推断格式（忽略大小写）。 */
export function formatFromExtension(extension: string): BookFormat | undefined {
  const normalized: string = extension.replace(/^\./, '').trim().toUpperCase();
  return isBookFormat(normalized) ? normalized : undefined;
}

/** 判断格式是否可在一期阅读。 */
export function isReadableFormat(format: BookFormat): boolean {
  return (READABLE_FORMATS as readonly BookFormat[]).includes(format);
}
