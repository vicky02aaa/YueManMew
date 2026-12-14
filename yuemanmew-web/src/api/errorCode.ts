/**
 * 错误码 → 中文提示映射，与后端 ResultCode 一一对应。
 * 任何新增码必须同步 ResultCode、Docs/05-错误码表.md 与本文件三处。
 */

/** 10 个固定错误码（数值不得改动）。 */
export const ERROR_CODES = {
  SUCCESS: 0,
  PARAM_INVALID: 1001,
  FILE_TYPE_INVALID: 1002,
  FILE_TOO_LARGE: 1003,
  FILE_UNSAFE: 1004,
  BOOK_NOT_FOUND: 2001,
  CONVERT_FAILED: 3001,
  UNAUTHORIZED: 4001,
  FORBIDDEN: 4003,
  INTERNAL_ERROR: 9001,
} as const;

export type ErrorCode = (typeof ERROR_CODES)[keyof typeof ERROR_CODES];

/** 兜底文案：未映射的错误码使用。 */
export const FALLBACK_MESSAGE = '请求失败，请稍后重试';

const MESSAGES: Readonly<Record<number, string>> = {
  [ERROR_CODES.SUCCESS]: '成功',
  [ERROR_CODES.PARAM_INVALID]: '参数校验失败',
  [ERROR_CODES.FILE_TYPE_INVALID]: '文件类型不支持',
  [ERROR_CODES.FILE_TOO_LARGE]: '文件过大',
  [ERROR_CODES.FILE_UNSAFE]: '文件存在安全风险',
  [ERROR_CODES.BOOK_NOT_FOUND]: '书籍不存在',
  [ERROR_CODES.CONVERT_FAILED]: '格式转换失败',
  [ERROR_CODES.UNAUTHORIZED]: '未登录或登录已失效',
  [ERROR_CODES.FORBIDDEN]: '无权限访问',
  [ERROR_CODES.INTERNAL_ERROR]: '系统繁忙，请稍后重试',
};

/**
 * 取业务错误提示文案。
 * - SUCCESS 不提示；
 * - INTERNAL_ERROR 固定提示，绝不展示服务端细节；
 * - 其他错误优先展示后端 message（与契约中的中文文案一致），为空时回退映射表。
 */
export function messageOf(code: number, serverMessage: string = ''): string {
  if (code === ERROR_CODES.SUCCESS) {
    return '';
  }
  if (code === ERROR_CODES.INTERNAL_ERROR) {
    return MESSAGES[ERROR_CODES.INTERNAL_ERROR];
  }
  const normalized: string = serverMessage.trim();
  if (normalized.length > 0) {
    return normalized;
  }
  return MESSAGES[code] ?? FALLBACK_MESSAGE;
}

/** 判断数值是否为契约内的合法错误码。 */
export function isKnownErrorCode(code: number): boolean {
  return Object.values(ERROR_CODES).includes(code as ErrorCode);
}
