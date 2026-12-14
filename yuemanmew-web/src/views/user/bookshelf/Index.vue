<template>
  <section class="bookshelf-page" data-testid="bookshelf-page">
    <header class="bookshelf-page__header">
      <h1 class="bookshelf-page__title">我的书架</h1>
      <button
        type="button"
        class="bookshelf-page__add"
        data-testid="bookshelf-goto-upload"
        @click="goUpload"
      >
        上传新书
      </button>
    </header>

    <div v-if="entries.length === 0" class="bookshelf-page__empty" data-testid="bookshelf-empty">
      <p>书架还是空的</p>
      <button
        type="button"
        class="bookshelf-page__add"
        data-testid="bookshelf-empty-upload"
        @click="goUpload"
      >
        去上传第一本书
      </button>
    </div>

    <ul v-else class="bookshelf-page__list" data-testid="bookshelf-list">
      <li
        v-for="entry in entries"
        :key="entry.uuid"
        class="bookshelf-page__item"
        data-testid="bookshelf-item"
      >
        <div class="bookshelf-page__info">
          <span class="bookshelf-page__name" data-testid="bookshelf-title">{{ entry.title }}</span>
          <span v-if="entry.author" class="bookshelf-page__author" data-testid="bookshelf-author">
            {{ entry.author }}
          </span>
          <span class="bookshelf-page__badge" data-testid="bookshelf-format">
            {{ formatLabel(entry.format) }}
          </span>
          <span class="bookshelf-page__size" data-testid="bookshelf-size">
            {{ formatFileSize(entry.fileSize) }}
          </span>
          <span class="bookshelf-page__time" data-testid="bookshelf-time">
            {{ formatTime(entry.addedAt) }}
          </span>
        </div>
        <div class="bookshelf-page__actions">
          <button
            type="button"
            class="bookshelf-page__open"
            data-testid="bookshelf-open"
            @click="open(entry)"
          >
            打开
          </button>
          <button
            type="button"
            class="bookshelf-page__delete"
            data-testid="bookshelf-delete"
            :disabled="deletingUuid === entry.uuid"
            @click="removeEntry(entry)"
          >
            删除
          </button>
        </div>
      </li>
    </ul>

    <div
      v-if="deleteWarning"
      class="bookshelf-page__warning"
      data-testid="bookshelf-delete-warning"
    >
      {{ deleteWarning }}
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, type ComputedRef, type Ref } from 'vue';
import { useRouter } from 'vue-router';
import dayjs from 'dayjs';
import { getBook, removeBook } from '@/api/modules/book';
import { formatFileSize } from '@/utils/file';
import { formatLabel } from '@/utils/format';
import { useBookshelfStore, type BookshelfEntry } from '@/store/modules/bookshelf';

const router: ReturnType<typeof useRouter> = useRouter();
const bookshelfStore = useBookshelfStore();

const deletingUuid: Ref<string> = ref('');
const deleteWarning: Ref<string> = ref('');

const entries: ComputedRef<BookshelfEntry[]> = computed(
  (): BookshelfEntry[] => bookshelfStore.entries,
);

/** 加入时间展示（ISO-8601 UTC → 本地 YYYY-MM-DD HH:mm）。 */
function formatTime(isoTime: string): string {
  const parsed = dayjs(isoTime);
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm') : isoTime;
}

/** 打开阅读（T1.7-②）：路由参数为书籍 uuid，阅读容器负责拉详情并恢复进度。 */
function open(entry: BookshelfEntry): void {
  void router.push(`/read/${entry.uuid}`);
}

/**
 * 删除（T1.7-③/§7-7）：调后端 DELETE（uuid → id → DELETE /books/{id}）并移除本地记录。
 * 后端不可达时仍保证本地移除（书架数据源为纯 localStorage），并以警告提示。
 */
async function removeEntry(entry: BookshelfEntry): Promise<void> {
  deleteWarning.value = '';
  deletingUuid.value = entry.uuid;
  try {
    const detail: BookVO = await getBook(entry.uuid);
    await removeBook(detail.id);
  } catch (error) {
    deleteWarning.value =
      error instanceof Error
        ? `后端删除失败（${error.message}），已仅移除本地记录`
        : '后端删除失败，已仅移除本地记录';
  } finally {
    deletingUuid.value = '';
    bookshelfStore.remove(entry.uuid);
  }
}

function goUpload(): void {
  void router.push('/upload');
}
</script>

<style lang="less" scoped>
@import '../../../styles/variables.less';

.bookshelf-page {
  max-width: 720px;

  &__header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: @space-md;
  }

  &__title {
    margin: 0;
    color: @text-color;
    font-size: @font-size-xl;
  }

  &__add {
    padding: @space-xs @space-md;
    color: @primary-color;
    border: 1px solid @primary-color;
    background: @surface-color;
    border-radius: 4px;
    cursor: pointer;
  }

  &__empty {
    padding: @space-xl;
    color: @text-color-secondary;
    text-align: center;
    border: 1px dashed @border-color;
    border-radius: 8px;

    p {
      margin: 0 0 @space-md;
    }
  }

  &__list {
    margin: 0;
    padding: 0;
    list-style: none;
  }

  &__item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: @space-sm @space-md;
    margin-bottom: @space-sm;
    border: 1px solid @border-color;
    border-radius: 6px;
    background: @surface-color;
  }

  &__info {
    display: flex;
    flex-wrap: wrap;
    gap: @space-sm;
    align-items: center;
  }

  &__name {
    color: @text-color;
    font-weight: 600;
  }

  &__author,
  &__size,
  &__time {
    color: @text-color-secondary;
    font-size: @font-size-sm;
  }

  &__badge {
    padding: 0 @space-xs;
    color: @primary-color;
    font-size: @font-size-sm;
    border: 1px solid @primary-color;
    border-radius: 4px;
  }

  &__actions {
    display: flex;
    gap: @space-sm;
  }

  &__open,
  &__delete {
    padding: 2px @space-sm;
    cursor: pointer;
    border-radius: 4px;
  }

  &__open {
    color: @surface-color;
    background: @primary-color;
    border: 1px solid @primary-color;
  }

  &__delete {
    color: #cf1322;
    background: @surface-color;
    border: 1px solid #ffa39e;
  }

  &__warning {
    margin-top: @space-md;
    padding: @space-sm @space-md;
    color: #d46b08;
    background: #fff7e6;
    border: 1px solid #ffd591;
    border-radius: 4px;
  }
}
</style>
