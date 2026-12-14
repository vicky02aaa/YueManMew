import { describe, expect, it } from 'vitest';
import {
  CHAPTER_PATTERN,
  chapterLineIndexes,
  indexAtPercent,
  indexAtPermyriad,
  percentAtIndex,
  permyriadAtIndex,
  splitToLines,
} from './useVirtualScroll';

describe('useVirtualScroll 纯函数（TXT 虚拟滚动支撑）', () => {
  it('splitToLines 兼容 CRLF/LF/CR 并对空内容返回空数组', () => {
    expect(splitToLines('甲\r\n乙\n丙\r丁')).toEqual(['甲', '乙', '丙', '丁']);
    expect(splitToLines('单行')).toEqual(['单行']);
    expect(splitToLines('')).toEqual([]);
  });

  it('chapterLineIndexes 仅收录章节标题行', () => {
    const lines: string[] = [
      '序言',
      '第一章 开端',
      '正文甲',
      '第二章 转折',
      '第十章 收束',
      '正文乙',
    ];
    expect(chapterLineIndexes(lines)).toEqual([1, 3, 4]);
    expect(chapterLineIndexes([])).toEqual([]);
    expect(chapterLineIndexes(['没有章节'])).toEqual([]);
  });

  it('章节正则与后端 TxtFormatHandler 保持同一语义', () => {
    expect(CHAPTER_PATTERN.test('第 12 章 风起')).toBe(true);
    expect(CHAPTER_PATTERN.test('第一百零三回')).toBe(true);
    expect(CHAPTER_PATTERN.test('第三节 结语')).toBe(true);
    expect(CHAPTER_PATTERN.test('第二天早上')).toBe(false);
    expect(CHAPTER_PATTERN.test('普通正文')).toBe(false);
  });

  it('percentAtIndex 将行号换算为 0-100 百分比并收敛边界', () => {
    const lines: string[] = ['a', 'b', 'c', 'd'];
    expect(percentAtIndex(lines, 0)).toBe(0);
    expect(percentAtIndex(lines, 1)).toBe(25);
    expect(percentAtIndex(lines, 2)).toBe(50);
    expect(percentAtIndex(lines, 3)).toBe(75);
    expect(percentAtIndex(lines, 99)).toBe(100);
    expect(percentAtIndex([], 0)).toBe(0);
  });

  it('indexAtPercent 将百分比还原为行号并收敛边界', () => {
    const lines: string[] = ['a', 'b', 'c', 'd'];
    expect(indexAtPercent(lines, 0)).toBe(0);
    expect(indexAtPercent(lines, 50)).toBe(2);
    expect(indexAtPercent(lines, 75)).toBe(3);
    expect(indexAtPercent(lines, 100)).toBe(3);
    expect(indexAtPercent(lines, -1)).toBe(0);
    expect(indexAtPercent([], 50)).toBe(0);
  });

  it('percent/index 往返一致', () => {
    const lines: string[] = ['一', '二', '三', '四', '五'];
    for (const index of [0, 1, 2, 3, 4]) {
      expect(indexAtPercent(lines, percentAtIndex(lines, index))).toBe(index);
    }
  });

  it('permyriadAtIndex 输出 §7-8 万分比（0-10000）', () => {
    const lines: string[] = ['a', 'b', 'c', 'd'];
    expect(permyriadAtIndex(lines, 0)).toBe(0);
    expect(permyriadAtIndex(lines, 1)).toBe(2500);
    expect(permyriadAtIndex(lines, 2)).toBe(5000);
    expect(permyriadAtIndex(lines, 4)).toBe(10000);
    expect(permyriadAtIndex([], 0)).toBe(0);
  });

  it('indexAtPermyriad 将万分比还原为行号', () => {
    const lines: string[] = ['a', 'b', 'c', 'd'];
    expect(indexAtPermyriad(lines, 0)).toBe(0);
    expect(indexAtPermyriad(lines, 5000)).toBe(2);
    expect(indexAtPermyriad(lines, 10000)).toBe(3);
    expect(indexAtPermyriad(lines, -1)).toBe(0);
    expect(indexAtPermyriad([], 5000)).toBe(0);
  });

  it('permyriad 往返一致', () => {
    const lines: string[] = ['一', '二', '三', '四', '五'];
    for (const index of [0, 1, 2, 3, 4]) {
      expect(indexAtPermyriad(lines, permyriadAtIndex(lines, index))).toBe(index);
    }
  });
});
