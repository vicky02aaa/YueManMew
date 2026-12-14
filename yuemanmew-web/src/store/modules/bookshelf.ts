import { defineStore } from 'pinia';
import { ref } from 'vue';
import { storage } from '@/utils/storage';

const STORAGE_KEY = 'bookshelf';

/** 本地书架条目（阶段0 仅数据结构，不含业务读写入口）。 */
export interface BookshelfEntry {
  uuid: string;
  title: string;
  format: BookFormat;
  addedAt: string;
}

/** 本地书架 Pinia 骨架：经 utils/storage 持久化到 ym:v1:bookshelf。 */
export const useBookshelfStore = defineStore('bookshelf', () => {
  const entries = ref<BookshelfEntry[]>(storage.get<BookshelfEntry[]>(STORAGE_KEY, []));

  function setEntries(next: BookshelfEntry[]): void {
    entries.value = next;
    storage.set(STORAGE_KEY, next);
  }

  function add(entry: BookshelfEntry): void {
    setEntries([
      ...entries.value.filter((item: BookshelfEntry): boolean => item.uuid !== entry.uuid),
      entry,
    ]);
  }

  function remove(uuid: string): void {
    setEntries(entries.value.filter((item: BookshelfEntry): boolean => item.uuid !== uuid));
  }

  function clear(): void {
    setEntries([]);
  }

  return { entries, setEntries, add, remove, clear };
});
