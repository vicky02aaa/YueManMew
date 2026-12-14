/**
 * TXT 虚拟滚动支撑纯函数：分页无关、可独立单测。
 * 章节正则与后端 TxtFormatHandler（Docs/08 §8-5）保持同一语义。
 */

/** 章节标题行匹配模式：第X章/回/节/卷，数字支持阿拉伯与中文数字。 */
export const CHAPTER_PATTERN: RegExp = /第\s*[0-9零一二三四五六七八九十百千两]+\s*[章回节卷]/;

/** 按换行切分文本行；兼容 CRLF / LF / CR，空内容返回空数组。 */
export function splitToLines(content: string): string[] {
  if (content.length === 0) {
    return [];
  }
  return content.split(/\r\n|\r|\n/);
}

/** 收录匹配章节模式的行号（升序）。 */
export function chapterLineIndexes(lines: string[]): number[] {
  const indexes: number[] = [];
  lines.forEach((line: string, index: number): void => {
    if (CHAPTER_PATTERN.test(line)) {
      indexes.push(index);
    }
  });
  return indexes;
}

/** 行号换算为 0-100 百分比（四舍五入）；空行集恒为 0。 */
export function percentAtIndex(lines: string[], index: number): number {
  if (lines.length === 0) {
    return 0;
  }
  const clamped: number = Math.min(Math.max(index, 0), lines.length);
  return Math.round((clamped / lines.length) * 100);
}

/** 行号换算为 §7-8 万分比（0-10000 整数）；空行集恒为 0。 */
export function permyriadAtIndex(lines: string[], index: number): number {
  if (lines.length === 0) {
    return 0;
  }
  const clamped: number = Math.min(Math.max(index, 0), lines.length);
  return Math.min(10000, Math.round((clamped / lines.length) * 10000));
}

/** 万分比（0-10000）还原为行号；空行集恒为 0，10000 指向最后一行。 */
export function indexAtPermyriad(lines: string[], permyriad: number): number {
  return indexAtPercent(lines, permyriad / 100);
}

/** 百分比还原为行号；空行集恒为 0，100% 指向最后一行。 */
export function indexAtPercent(lines: string[], percent: number): number {
  if (lines.length === 0) {
    return 0;
  }
  const clamped: number = Math.min(Math.max(percent, 0), 100);
  if (clamped >= 100) {
    return lines.length - 1;
  }
  return Math.floor((clamped / 100) * lines.length);
}
