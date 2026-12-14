import { describe, expect, it } from 'vitest';
import {
  ALLOWED_EXTENSIONS,
  extensionOf,
  formatFileSize,
  isAllowedFile,
  isWithinSizeLimit,
} from './file';

describe('utils/file 预校验纯函数（T1.7-④ 基座）', () => {
  it('extensionOf 提取小写后缀并容忍路径与隐藏文件', () => {
    expect(extensionOf('书籍.EPUB')).toBe('.epub');
    expect(extensionOf('a.b/c.PDF')).toBe('.pdf');
    expect(extensionOf('c:\\dir\\book.txt')).toBe('.txt');
    expect(extensionOf('noext')).toBe('');
    expect(extensionOf('.hidden')).toBe('');
  });

  it('isAllowedFile 仅放行一期白名单 EPUB/PDF/TXT', () => {
    expect(ALLOWED_EXTENSIONS).toEqual(['EPUB', 'PDF', 'TXT']);
    expect(isAllowedFile('a.epub')).toBe(true);
    expect(isAllowedFile('B.Pdf')).toBe(true);
    expect(isAllowedFile('c.txt')).toBe(true);
    expect(isAllowedFile('d.exe')).toBe(false);
    expect(isAllowedFile('e.mobi')).toBe(false);
    expect(isAllowedFile('无后缀')).toBe(false);
  });

  it('isWithinSizeLimit 收敛 500MB 边界与非法值', () => {
    const mb: number = 1024 * 1024;
    expect(isWithinSizeLimit(500 * mb)).toBe(true);
    expect(isWithinSizeLimit(500 * mb + 1)).toBe(false);
    expect(isWithinSizeLimit(0)).toBe(true);
    expect(isWithinSizeLimit(-1)).toBe(false);
    expect(isWithinSizeLimit(Number.NaN)).toBe(false);
  });

  it('formatFileSize 人类可读展示', () => {
    expect(formatFileSize(0)).toBe('0 B');
    expect(formatFileSize(1024)).toBe('1.0 KB');
    expect(formatFileSize(2658)).toBe('2.6 KB');
    expect(formatFileSize(-5)).toBe('-');
  });
});
