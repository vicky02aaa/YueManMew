import { beforeEach, describe, expect, it } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';
import { buildStorageKey } from '@/utils/storage';
import { useReaderStore } from './reader';

describe('useReaderStore（阶段0 Pinia 组件级缺口补齐）', () => {
  beforeEach((): void => {
    window.localStorage.clear();
    setActivePinia(createPinia());
  });

  it('saveProgress 持久化到 ym:v1:reader 且 getProgress 可读回', () => {
    const store = useReaderStore();
    store.saveProgress({ uuid: 'uuid-1', position: 42, updatedAt: '2026-01-01T00:00:00Z' });

    const raw = window.localStorage.getItem(buildStorageKey('reader'));
    expect(raw).not.toBeNull();
    expect(JSON.parse(raw ?? '{}')).toEqual({
      'uuid-1': { uuid: 'uuid-1', position: 42, updatedAt: '2026-01-01T00:00:00Z' },
    });
    expect(store.getProgress('uuid-1')).toEqual({
      uuid: 'uuid-1',
      position: 42,
      updatedAt: '2026-01-01T00:00:00Z',
    });
  });

  it('新增书籍进度不影响既有条目', () => {
    const store = useReaderStore();
    store.saveProgress({ uuid: 'uuid-1', position: 10, updatedAt: 'T1' });
    store.saveProgress({ uuid: 'uuid-2', position: 20, updatedAt: 'T2' });

    expect(store.getProgress('uuid-1')?.position).toBe(10);
    expect(store.getProgress('uuid-2')?.position).toBe(20);
    expect(store.getProgress('missing')).toBeUndefined();
  });

  it('进度快照支持渲染器扩展字段 cfi/format（U4 持久化前的契约预留）', () => {
    const store = useReaderStore();
    store.saveProgress({
      uuid: 'uuid-epub',
      position: 40,
      updatedAt: 'T3',
      cfi: 'epubcfi(/6/4)',
      format: 'EPUB',
    });

    const progress = store.getProgress('uuid-epub');
    expect(progress?.cfi).toBe('epubcfi(/6/4)');
    expect(progress?.format).toBe('EPUB');
  });

  it('clearProgress 清空内存与 localStorage', () => {
    const store = useReaderStore();
    store.saveProgress({ uuid: 'uuid-1', position: 10, updatedAt: 'T1' });
    store.clearProgress();

    expect(store.getProgress('uuid-1')).toBeUndefined();
    expect(JSON.parse(window.localStorage.getItem(buildStorageKey('reader')) ?? '{}')).toEqual({});
  });
});
