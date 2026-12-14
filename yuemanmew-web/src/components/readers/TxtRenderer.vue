<template>
  <div class="txt-renderer">
    <div v-if="items.length === 0" class="txt-renderer__empty" data-testid="txt-empty">
      暂无可显示的正文内容
    </div>
    <DynamicScroller
      v-else
      ref="scrollerRef"
      class="txt-renderer__scroller"
      data-testid="txt-scroller"
      :items="items"
      :min-item-size="24"
      key-field="id"
      @update="onScrollerUpdate"
    >
      <template #default="{ item }">
        <DynamicScrollerItem :item="item" :active="true" :size-dependencies="[item.label]">
          <div class="txt-renderer__line" data-testid="txt-line">{{ item.label }}</div>
        </DynamicScrollerItem>
      </template>
    </DynamicScroller>
  </div>
</template>

<script lang="ts">
import { type App, createApp, defineComponent, nextTick, onMounted, ref } from 'vue';
import { DynamicScroller, DynamicScrollerItem } from 'vue-virtual-scroller';
import 'vue-virtual-scroller/dist/vue-virtual-scroller.css';
import { fetchContentText } from '@/api/modules/content';
import {
  chapterLineIndexes,
  indexAtPermyriad,
  percentAtIndex,
  permyriadAtIndex,
  splitToLines,
} from '@/composables/useVirtualScroll';
import type { ReaderBridge, ReaderContext, ReaderRenderer, ReaderTocItem } from './types';

/** 虚拟滚动行条目。 */
interface TxtLineItem {
  id: number;
  label: string;
}

/** TxtRenderer 组件宿主 props（适配器与组件共用契约；类型别名以获得隐式索引签名）。 */
type RendererComponentProps = {
  ctx: ReaderContext;
  bridge: ReaderBridge;
};

/** 暴露给父组件的滚动控制面（真实组件同样提供 scrollToItem）。 */
interface ScrollerExposed {
  scrollToItem: (index: number) => void;
}

/** TXT 渲染宿主组件：拉取 UTF-8 文本 → 分行 → 虚拟滚动渲染。 */
const TxtRendererComponent = defineComponent({
  name: 'TxtRenderer',
  components: { DynamicScroller, DynamicScrollerItem },
  props: {
    ctx: { type: Object as () => ReaderContext, required: true },
    bridge: { type: Object as () => ReaderBridge, required: true },
  },
  setup(props) {
    const scrollerRef = ref<ScrollerExposed | null>(null);
    const lines = ref<string[]>([]);
    const items = ref<TxtLineItem[]>([]);
    let tocItems: ReaderTocItem[] = [];

    /** 滚动窗口变化：回传展示百分比与 §7-8 万分比。 */
    const onScrollerUpdate = (startIndex: number): void => {
      props.ctx.onProgress?.({
        position: percentAtIndex(lines.value, startIndex),
        permyriad: permyriadAtIndex(lines.value, startIndex),
      });
    };

    /** 定位到指定行。 */
    const scrollToLine = (lineIndex: number): void => {
      scrollerRef.value?.scrollToItem(lineIndex);
    };

    onMounted((): void => {
      const load = async (): Promise<void> => {
        try {
          const text: string = await fetchContentText(props.ctx.uuid);
          lines.value = splitToLines(text).map((line: string): string => line.trimEnd());
          items.value = lines.value.map((label: string, id: number): TxtLineItem => ({
            id,
            label,
          }));
          const chapterIndexes: number[] = chapterLineIndexes(lines.value);
          tocItems = chapterIndexes.map((index: number): ReaderTocItem => ({
            title: lines.value[index] ?? '',
            target: String(index),
          }));
          const bridge: ReaderBridge = props.bridge;
          bridge.goto = (target: string): void => {
            scrollToLine(Number.parseInt(target, 10));
          };
          bridge.getToc = (): ReaderTocItem[] => tocItems;
          props.ctx.onToc?.(tocItems);
          // 初始定位（§7-8）：position 为滚动万分比（0-10000）
          // items 变化后 DynamicScroller 由 v-else 分支挂载，需等一个 tick 才能拿到模板引用。
          if (items.value.length > 0) {
            await nextTick();
            scrollToLine(indexAtPermyriad(lines.value, props.ctx.initialProgress?.position ?? 0));
          }
        } catch (error) {
          console.error('TXT 渲染失败', error);
        }
      };
      void load();
    });

    return { scrollerRef, items, onScrollerUpdate };
  },
});

export default TxtRendererComponent;

/**
 * TXT 渲染器适配器：以独立 createApp 宿主承载组件，
 * goto 按行号跳转、getToc 返回章节目录，未渲染时安全降级。
 */
export function createTxtRenderer(): ReaderRenderer {
  let app: App | null = null;
  let host: HTMLElement | null = null;
  const bridge: ReaderBridge = {};

  return {
    format: 'TXT',
    match: (ctx: ReaderContext): boolean => ctx.format === 'TXT',
    render: (container: HTMLElement, ctx: ReaderContext): void => {
      host = document.createElement('div');
      host.style.height = '100%';
      container.appendChild(host);
      const props: RendererComponentProps = { ctx: { ...ctx, container: host }, bridge };
      app = createApp(TxtRendererComponent, props);
      app.mount(host);
    },
    destroy: (): void => {
      app?.unmount();
      app = null;
      host?.remove();
      host = null;
    },
    goto: (target: string): void => {
      bridge.goto?.(target);
    },
    getToc: (): ReaderTocItem[] => bridge.getToc?.() ?? [],
  };
}
</script>

<style lang="less" scoped>
@import '../../styles/variables.less';

.txt-renderer {
  height: 100%;

  &__empty {
    padding: @space-lg;
    color: @reader-text-color;
    text-align: center;
  }

  &__scroller {
    height: 100%;
  }

  &__line {
    padding: 0 @space-md;
    line-height: 1.8;
    color: @reader-text-color;
  }
}
</style>
