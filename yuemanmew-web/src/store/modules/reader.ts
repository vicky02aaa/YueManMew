import { defineStore } from 'pinia';
import { ref } from 'vue';
import { storage } from '@/utils/storage';

const STORAGE_KEY = 'reader';

/** 单本书的阅读进度快照（cfi/format 为渲染器扩展字段，U4 起参与持久化）。 */
export interface ReaderProgress {
  uuid: string;
  position: number;
  updatedAt: string;
  cfi?: string;
  format?: BookFormat;
}

export type ProgressMap = Record<string, ReaderProgress>;

/** 阅读进度 Pinia 骨架：经 utils/storage 持久化到 ym:v1:reader。 */
export const useReaderStore = defineStore('reader', () => {
  const progressMap = ref<ProgressMap>(storage.get<ProgressMap>(STORAGE_KEY, {}));

  function saveProgress(progress: ReaderProgress): void {
    const next: ProgressMap = { ...progressMap.value, [progress.uuid]: progress };
    progressMap.value = next;
    storage.set(STORAGE_KEY, next);
  }

  function getProgress(uuid: string): ReaderProgress | undefined {
    return progressMap.value[uuid];
  }

  function clearProgress(): void {
    progressMap.value = {};
    storage.set(STORAGE_KEY, {});
  }

  return { progressMap, saveProgress, getProgress, clearProgress };
});
