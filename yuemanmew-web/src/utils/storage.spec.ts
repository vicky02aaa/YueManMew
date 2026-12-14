import { beforeEach, describe, expect, it } from 'vitest';
import { buildStorageKey, STORAGE_VERSION, storage } from './storage';

interface TestPayload {
  title: string;
  count: number;
}

describe('utils/storage', () => {
  beforeEach((): void => {
    window.localStorage.clear();
  });

  it('使用 ym:v1:* 命名空间读写，刷新语义下重复读取仍存在', () => {
    const payload: TestPayload = { title: '阅漫喵', count: 1 };
    expect(storage.set('test', payload)).toBe(true);

    expect(window.localStorage.getItem('ym:v1:test')).toBe(JSON.stringify(payload));
    // 重新调用 get 等价于刷新页面后的读取（封装本身无内存缓存）。
    expect(storage.get<TestPayload | null>('test', null)).toEqual(payload);
    expect(buildStorageKey('test')).toBe('ym:v1:test');
    expect(STORAGE_VERSION).toBe('v1');
  });

  it('remove 后键消失，读取回退到 fallback', () => {
    storage.set('test', { title: '临时', count: 2 });
    expect(storage.has('test')).toBe(true);

    storage.remove('test');

    expect(storage.has('test')).toBe(false);
    expect(window.localStorage.getItem('ym:v1:test')).toBeNull();
    expect(storage.get<TestPayload | null>('test', null)).toBeNull();
  });

  it('v2 不读取 v1 数据（版本隔离）', () => {
    storage.set('test', { title: 'v1 数据', count: 3 }, 'v1');

    expect(window.localStorage.getItem('ym:v2:test')).toBeNull();
    expect(storage.get<TestPayload | null>('test', null, 'v2')).toBeNull();
    expect(storage.get<TestPayload | null>('test', null, 'v1')).toEqual({
      title: 'v1 数据',
      count: 3,
    });
  });

  it('clearNamespace 仅清理指定版本', () => {
    storage.set('test', { title: 'v1', count: 1 }, 'v1');
    storage.set('test', { title: 'v2', count: 2 }, 'v2');

    storage.clearNamespace('v1');

    expect(storage.has('test', 'v1')).toBe(false);
    expect(storage.has('test', 'v2')).toBe(true);
  });

  it('损坏的 JSON 返回 fallback 而不抛异常', () => {
    window.localStorage.setItem('ym:v1:broken', '{invalid');
    expect(storage.get<string>('broken', 'fallback')).toBe('fallback');
  });
});
