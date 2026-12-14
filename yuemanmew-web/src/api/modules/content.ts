/**
 * 内容/Range API 类型化占位（阶段0 仅路径与工具函数，阶段1 填充阅读器调用）。
 */

export const CONTENT_ENDPOINTS = {
  read: (uuid: string): string => `/content/${encodeURIComponent(uuid)}`,
} as const;

/** Range 请求区间（闭区间，字节单位）。 */
export interface ContentRange {
  start: number;
  end: number;
}

/** 生成 HTTP Range 头值。 */
export function buildRangeHeader(range: ContentRange): string {
  return `bytes=${range.start}-${range.end}`;
}

/** 内容分发载荷：阶段1 以 ArrayBuffer 交给 pdfjs-dist。 */
export type ContentResult = ArrayBuffer;
