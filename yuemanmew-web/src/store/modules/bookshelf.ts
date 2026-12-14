import { defineStore } from 'pinia';
import { ref } from 'vue';
import { storage } from '@/utils/storage';

const STORAGE_KEY = 'bookshelf';

/**
 * 本地书架条目（§7-7）：键 ym:v1:bookshelf，值 BookshelfEntry[]。
 * 上传成功即写入；删除条目同时调后端 DELETE 并本地移除；清空仅影响本地视图。
 */
export interface BookshelfEntry {
  uuid: string;
  title: string;
  author?: string;
  format: BookFormat;
  fileSize: number;
  /** 后端记录创建时间（ISO-8601 UTC）。 */
  createdAt: string;
  /** 本地加入书架时间（ISO-8601 UTC）。 */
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
