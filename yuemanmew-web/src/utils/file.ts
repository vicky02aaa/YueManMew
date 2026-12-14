import { formatFromExtension } from './format';

/** 文件大小上限（MB），与后端 yue.file.max-upload-mb 保持一致。 */
const DEFAULT_MAX_UPLOAD_MB: number = Number(import.meta.env.VITE_UPLOAD_MAX_MB) || 500;

/** 一期允许上传的后缀。 */
export const ALLOWED_EXTENSIONS: readonly BookFormat[] = ['EPUB', 'PDF', 'TXT'];

/** 取文件后缀（含点号），无后缀时返回空串。 */
export function extensionOf(fileName: string): string {
  const normalized: string = fileName.trim();
  const lastSlash: number = Math.max(normalized.lastIndexOf('/'), normalized.lastIndexOf('\\'));
  const baseName: string = normalized.slice(lastSlash + 1);
  const dotIndex: number = baseName.lastIndexOf('.');
  return dotIndex > 0 ? baseName.slice(dotIndex).toLowerCase() : '';
}

/** 前端后缀预校验：阶段0 只提供纯函数，不触发任何上传请求。 */
export function isAllowedFile(fileName: string): boolean {
  const format: BookFormat | undefined = formatFromExtension(extensionOf(fileName));
  return format !== undefined && (ALLOWED_EXTENSIONS as readonly BookFormat[]).includes(format);
}

/** 前端大小预校验（fileSize 单位：字节）。 */
export function isWithinSizeLimit(
  fileSize: number,
  maxUploadMb: number = DEFAULT_MAX_UPLOAD_MB,
): boolean {
  if (
    !Number.isFinite(fileSize) ||
    fileSize < 0 ||
    !Number.isFinite(maxUploadMb) ||
    maxUploadMb <= 0
  ) {
    return false;
  }
  return fileSize <= maxUploadMb * 1024 * 1024;
}

/** 人类可读的文件大小文案。 */
export function formatFileSize(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes < 0) {
    return '-';
  }
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  const units: readonly string[] = ['KB', 'MB', 'GB', 'TB'];
  let value: number = bytes / 1024;
  let unitIndex: number = 0;
  while (value >= 1024 && unitIndex < units.length - 1) {
    value /= 1024;
    unitIndex += 1;
  }
  return `${value.toFixed(1)} ${units[unitIndex]}`;
}
