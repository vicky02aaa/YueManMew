<template>
  <section class="reader" data-testid="reader-page">
    <header class="reader__toolbar" data-testid="reader-toolbar">
      <button type="button" class="reader__button" data-testid="reader-back" @click="goBack">
        返回
      </button>
      <h1 class="reader__title" data-testid="reader-title">{{ book?.title ?? '加载中…' }}</h1>
      <span class="reader__meta" data-testid="reader-meta">{{ metaText }}</span>
      <span class="reader__progress" data-testid="reader-progress">{{ progressText }}</span>
      <button
        type="button"
        class="reader__button"
        data-testid="reader-toc-toggle"
        :disabled="tocItems.length === 0"
        @click="tocOpen = !tocOpen"
      >
        目录
      </button>
    </header>
    <div v-if="errorText" class="reader__error" data-testid="reader-error">{{ errorText }}</div>
    <div v-else-if="unsupported" class="reader__unsupported" data-testid="reader-unsupported">
      暂不支持该格式阅读
    </div>
    <div v-else-if="book !== null" class="reader__body">
      <aside v-if="tocOpen" class="reader__toc" data-testid="reader-toc">
        <button
          v-for="item in tocItems"
          :key="item.target"
          type="button"
          class="reader__toc-item"
          data-testid="reader-toc-item"
          @click="jumpTo(item)"
        >
          {{ item.title }}
        </button>
      </aside>
      <div ref="contentRef" class="reader__content" data-testid="reader-content"></div>
    </div>
    <div v-else class="reader__loading" data-testid="reader-loading">正在载入阅读器…</div>
  </section>
</template>

<script setup lang="ts">
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  type ComputedRef,
  type Ref,
} from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { getBook } from '@/api/modules/book';
import { getRenderer, registerAllRenderers } from '@/components/readers';
import type {
  ReaderProgressPayload,
  ReaderRenderer,
  ReaderTocItem,
} from '@/components/readers/types';
import type { ReaderProgress } from '@/store/modules/reader';
import { useReaderStore } from '@/store/modules/reader';

const route: ReturnType<typeof useRoute> = useRoute();
const router: ReturnType<typeof useRouter> = useRouter();
const readerStore = useReaderStore();

const book: Ref<BookVO | null> = ref(null);
const contentRef: Ref<HTMLElement | null> = ref(null);
const tocItems: Ref<ReaderTocItem[]> = ref([]);
const tocOpen: Ref<boolean> = ref(true);
const progress: Ref<number> = ref(0);
const errorText: Ref<string> = ref('');
const unsupported: Ref<boolean> = ref(false);
let renderer: ReaderRenderer | null = null;

const bookId = computed((): string => {
  const raw: unknown = route.params['bookId'];
  if (typeof raw === 'string') {
    return raw;
  }
  if (Array.isArray(raw) && typeof raw[0] === 'string') {
    return raw[0];
  }
  return '';
});

const metaText: ComputedRef<string> = computed((): string => {
  if (book.value === null) {
    return '';
  }
  const author: string = book.value.author ?? '佚名';
  return `${author} · ${book.value.format}`;
});

const progressText: ComputedRef<string> = computed((): string => `${progress.value}%`);

/**
 * 进度回传（T1.7-②/§7-8）：工具栏展示百分比；
 * localStorage 持久化采用 §7-8 语义——EPUB=spine 序号（0 起）+ cfi、PDF=页码（1 起）、
 * TXT=滚动万分比（0-10000）。渲染器载荷携带的格式专属字段优先生效。
 */
function handleProgress(payload: ReaderProgressPayload): void {
  progress.value = payload.position;
  const detail: BookVO | null = book.value;
  if (detail === null) {
    return;
  }
  const record: ReaderProgress = {
    uuid: detail.uuid,
    format: detail.format,
    position: payload.position,
    updatedAt: new Date().toISOString(),
  };
  if (payload.spineIndex !== undefined) {
    record.position = payload.spineIndex;
  }
  if (payload.page !== undefined) {
    record.position = payload.page;
  }
  if (payload.permyriad !== undefined) {
    record.position = payload.permyriad;
  }
  if (payload.cfi !== undefined) {
    record.cfi = payload.cfi;
  }
  readerStore.saveProgress(record);
}

/** 目录回传：渲染器异步就绪后交付。 */
function handleToc(items: ReaderTocItem[]): void {
  tocItems.value = items;
}

/** 拉取书籍详情并按格式分派渲染器。 */
async function loadBook(): Promise<void> {
  if (bookId.value.length === 0) {
    errorText.value = '缺少书籍标识';
    return;
  }
  try {
    const detail: BookVO = await getBook(bookId.value);
    book.value = detail;
    // 按需注册：注册表缺该格式时补齐内置渲染器（便于宿主/测试预先注册自定义实现）。
    let matched: ReaderRenderer | undefined = getRenderer(detail.format);
    if (matched === undefined) {
      registerAllRenderers();
      matched = getRenderer(detail.format);
    }
    if (matched === undefined) {
      unsupported.value = true;
      return;
    }
    await nextTick();
    const container: HTMLElement | null = contentRef.value;
    if (container === null) {
      return;
    }
    matched.render(container, {
      bookId: bookId.value,
      uuid: detail.uuid,
      format: detail.format,
      container,
      book: {
        title: detail.title,
        author: detail.author,
        encoding: detail.encoding ?? null,
        pageCount: detail.pageCount ?? null,
      },
      onProgress: handleProgress,
      onToc: handleToc,
      initialProgress: readerStore.getProgress(detail.uuid),
    });
    renderer = matched;
  } catch (error) {
    errorText.value = error instanceof Error ? error.message : '书籍加载失败';
  }
}

/** 目录跳转：target 为渲染器自定义定位串。 */
function jumpTo(item: ReaderTocItem): void {
  renderer?.goto?.(item.target);
}

/** 返回书架。 */
function goBack(): void {
  router.back();
}

onMounted((): void => {
  void loadBook();
});

onBeforeUnmount((): void => {
  renderer?.destroy();
  renderer = null;
});
</script>

<style lang="less" scoped>
@import '../../../styles/variables.less';

.reader {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: @page-padding;
  color: @reader-text-color;

  &__toolbar {
    display: flex;
    align-items: center;
    gap: @space-md;
    margin-bottom: @space-md;
  }

  &__title {
    margin: 0;
    font-size: @font-size-xl;
  }

  &__toc {
    width: 220px;
    margin-right: @space-md;
    overflow: auto;
  }

  &__toc-item {
    display: block;
    width: 100%;
    margin-bottom: @space-xs;
    padding: @space-xs @space-sm;
    text-align: left;
    cursor: pointer;
  }

  &__body {
    display: flex;
    flex: 1;
    overflow: hidden;
  }

  &__content {
    flex: 1;
    overflow: auto;
  }

  &__error,
  &__unsupported,
  &__loading {
    padding: @space-lg;
    text-align: center;
  }
}
</style>
