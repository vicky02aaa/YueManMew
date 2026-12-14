import { beforeEach, describe, expect, it } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';
import { buildStorageKey } from '@/utils/storage';
import { useBookshelfStore, type BookshelfEntry } from './bookshelf';

function entryOf(uuid: string, overrides?: Partial<BookshelfEntry>): BookshelfEntry {
  return {
    uuid,
    title: `书 ${uuid}`,
    format: 'EPUB',
    fileSize: 1024,
    createdAt: '2026-12-14T00:00:00.000Z',
    addedAt: '2026-12-14T01:00:00.000Z',
    ...overrides,
  };
}

describe('useBookshelfStore（F21：ym:v1:bookshelf）', () => {
  beforeEach((): void => {
    window.localStorage.clear();
    setActivePinia(createPinia());
  });

  it('add 持久化到 ym:v1:bookshelf 且结构符合 §7-7', () => {
    const store = useBookshelfStore();
    store.add(entryOf('uuid-1'));

    const raw = window.localStorage.getItem(buildStorageKey('bookshelf'));
    expect(raw).not.toBeNull();
    const parsed = JSON.parse(raw ?? '[]') as BookshelfEntry[];
    expect(parsed).toHaveLength(1);
    expect(parsed[0]).toEqual(entryOf('uuid-1'));
    expect(parsed[0]['createdAt']).toMatch(/^\d{4}-\d{2}-\d{2}T/);
    expect(store.entries).toEqual([entryOf('uuid-1')]);
  });

  it('add 对同 uuid 去重且后写覆盖', () => {
    const store = useBookshelfStore();
    store.add(entryOf('uuid-1', { title: '旧标题' }));
    store.add(entryOf('uuid-1', { title: '新标题' }));

    expect(store.entries).toHaveLength(1);
    expect(store.entries[0]?.title).toBe('新标题');
  });

  it('remove 仅移除目标条目', () => {
    const store = useBookshelfStore();
    store.add(entryOf('uuid-1'));
    store.add(entryOf('uuid-2'));
    store.remove('uuid-1');

    expect(store.entries.map((item: BookshelfEntry): string => item.uuid)).toEqual(['uuid-2']);
  });

  it('clear 清空本地书架（不动后端数据）', () => {
    const store = useBookshelfStore();
    store.add(entryOf('uuid-1'));
    store.clear();

    expect(store.entries).toEqual([]);
    expect(JSON.parse(window.localStorage.getItem(buildStorageKey('bookshelf')) ?? 'x')).toEqual(
      [],
    );
  });
});
