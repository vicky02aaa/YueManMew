/**
 * localStorage 统一封装：ym:{version}:{key} 命名空间 + 版本前缀 + JSON 序列化。
 * 阶段0 禁止任何其他文件直接读写 window.localStorage。
 */

/** 当前存储版本前缀。 */
export const STORAGE_VERSION = 'v1';

/** 命名空间前缀。 */
export const STORAGE_NAMESPACE = 'ym';

/** 可替换的存储后端（便于测试与 SSR 守卫）。 */
export interface StorageLike {
  readonly length: number;
  key(index: number): string | null;
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
}

/** 生成带命名空间的完整键名。 */
export function buildStorageKey(key: string, version: string = STORAGE_VERSION): string {
  return `${STORAGE_NAMESPACE}:${version}:${key}`;
}

/** 取浏览器存储后端；SSR / 禁用存储时返回 null。 */
function resolveBackend(): StorageLike | null {
  if (typeof window === 'undefined') {
    return null;
  }
  try {
    return window.localStorage as StorageLike;
  } catch {
    return null;
  }
}

/** 判断键是否属于当前版本命名空间。 */
function belongsToVersion(fullKey: string, version: string): boolean {
  return fullKey.startsWith(`${STORAGE_NAMESPACE}:${version}:`);
}

export const storage = {
  /** 读取并反序列化；不存在、解析失败或跨版本时返回 fallback。 */
  get<T>(key: string, fallback: T, version: string = STORAGE_VERSION): T {
    const backend: StorageLike | null = resolveBackend();
    if (backend === null) {
      return fallback;
    }
    const raw: string | null = backend.getItem(buildStorageKey(key, version));
    if (raw === null) {
      return fallback;
    }
    try {
      return JSON.parse(raw) as T;
    } catch {
      return fallback;
    }
  },

  /** 序列化写入；返回是否写入成功。 */
  set<T>(key: string, value: T, version: string = STORAGE_VERSION): boolean {
    const backend: StorageLike | null = resolveBackend();
    if (backend === null) {
      return false;
    }
    try {
      backend.setItem(buildStorageKey(key, version), JSON.stringify(value));
      return true;
    } catch {
      return false;
    }
  },

  /** 删除指定键（仅当前版本）。 */
  remove(key: string, version: string = STORAGE_VERSION): void {
    const backend: StorageLike | null = resolveBackend();
    if (backend === null) {
      return;
    }
    backend.removeItem(buildStorageKey(key, version));
  },

  /** 判断指定键是否存在（仅当前版本）。 */
  has(key: string, version: string = STORAGE_VERSION): boolean {
    const backend: StorageLike | null = resolveBackend();
    if (backend === null) {
      return false;
    }
    return backend.getItem(buildStorageKey(key, version)) !== null;
  },

  /** 清空当前版本命名空间下的全部键，不影响其他版本。 */
  clearNamespace(version: string = STORAGE_VERSION): void {
    const backend: StorageLike | null = resolveBackend();
    if (backend === null) {
      return;
    }
    const toRemove: string[] = [];
    for (let index = 0; index < backend.length; index += 1) {
      const fullKey: string | null = backend.key(index);
      if (fullKey !== null && belongsToVersion(fullKey, version)) {
        toRemove.push(fullKey);
      }
    }
    toRemove.forEach((fullKey: string): void => {
      backend.removeItem(fullKey);
    });
  },
};
