<template>
  <div ref="hostRef" class="epub-renderer" data-testid="epub-renderer"></div>
</template>

<script lang="ts">
import { type App, createApp, defineComponent, onBeforeUnmount, onMounted, ref } from 'vue';
import ePub, { type Book, type Rendition } from 'epubjs';
import { fetchContent } from '@/api/modules/content';
import { estimateProgressPercent } from './progressPercent';
import type { ReaderBridge, ReaderContext, ReaderRenderer, ReaderTocItem } from './types';

/** epub.js 导航条目的宽松结构（兼容 nav 数组、forEach 迭代两种来源）。 */
interface RawNavItem {
  label?: unknown;
  href?: unknown;
}

/** 归一化 epub.js navigation 对象为数组（真实 Navigation 携带 forEach 与 toc）。 */
function normalizeNavigation(navigation: unknown): RawNavItem[] {
  if (Array.isArray(navigation)) {
    return navigation as RawNavItem[];
  }
  const navLike: { forEach?: (callback: (item: RawNavItem) => void) => void; nav?: unknown } =
    navigation as { forEach?: (callback: (item: RawNavItem) => void) => void; nav?: unknown };
  if (typeof navLike.forEach === 'function') {
    const items: RawNavItem[] = [];
    navLike.forEach((item: RawNavItem): void => {
      items.push(item);
    });
    return items;
  }
  if (Array.isArray(navLike.nav)) {
    return navLike.nav as RawNavItem[];
  }
  return [];
}

/** EpubRenderer 组件宿主 props（适配器与组件共用契约；类型别名以获得隐式索引签名）。 */
type RendererComponentProps = {
  ctx: ReaderContext;
  bridge: ReaderBridge;
};

/** epub.js 渲染宿主组件：拉取内容 → 构建 Book → Rendition 渲染与事件桥接。 */
const EpubRendererComponent = defineComponent({
  name: 'EpubRenderer',
  props: {
    ctx: { type: Object as () => ReaderContext, required: true },
    bridge: { type: Object as () => ReaderBridge, required: true },
  },
  setup(props) {
    const hostRef = ref<HTMLElement | null>(null);
    let book: Book | null = null;
    let rendition: Rendition | null = null;
    let tocItems: ReaderTocItem[] = [];

    /** 已加载 spine 总章节数（locations.generate() 未启用，供百分比估算，B-8）。 */
    const spineTotal = (): number => {
      const items = (book?.spine as unknown as { items?: unknown[] } | undefined)?.items;
      return Array.isArray(items) ? items.length : 0;
    };

    /**
     * 统一的定位回传：CFI 精确定位 + §7-8 spine 序号（0 起）+ 展示百分比。
     * percentage 依赖 locations.generate()（未启用），epub.js 以定义值 0 上报，
     * 由 estimateProgressPercent 的 >0 守卫统一走 spine 估算（B-8 终守卫）；
     * 仅 percentage===0 且 spine 未就绪时返回 undefined → 跳过回传，
     * 绝不回传 0% 以免工具栏误显。
     */
    const reportLocation = (location: {
      start?: { index?: number; percentage?: number; cfi?: string };
    }): void => {
      const start = location.start ?? {};
      const percent: number | undefined = estimateProgressPercent(
        typeof start.percentage === 'number' ? start.percentage : undefined,
        typeof start.index === 'number' ? start.index : undefined,
        spineTotal(),
      );
      if (percent === undefined) {
        return;
      }
      props.ctx.onProgress?.({
        position: percent,
        cfi: start.cfi,
        spineIndex: typeof start.index === 'number' ? start.index : undefined,
      });
    };

    /** 恢复定位完成后按 currentLocation() 补发一次进度（B-8：恢复后工具栏百分比同步）。 */
    const reportCurrentLocation = (): void => {
      if (rendition === null) {
        return;
      }
      const located = rendition.currentLocation() as unknown as {
        start?: { index?: number; percentage?: number; cfi?: string };
      };
      reportLocation(located);
    };

    onMounted((): void => {
      const load = async (): Promise<void> => {
        try {
          const data: ArrayBuffer = await fetchContent(props.ctx.uuid);
          if (!hostRef.value) {
            return;
          }
          book = ePub(data as unknown as string);
          rendition = book.renderTo(hostRef.value, { width: '100%', height: '100%' });
          // 桥接容器能力：跳转与目录（别名避开 vue/no-mutating-props）
          const bridge: ReaderBridge = props.bridge;
          bridge.goto = (target: string): void => {
            void rendition?.display(target);
          };
          bridge.getToc = (): ReaderTocItem[] => tocItems;
          // relocated：回传展示百分比、CFI 精确定位与 §7-8 spine 序号（0 起）
          rendition.on('relocated', reportLocation);
          // 初始定位（§7-8）：cfi 精确恢复优先，其次 spine 序号（0 起）
          const snapshot = props.ctx.initialProgress;
          if (snapshot !== undefined && snapshot.cfi !== undefined) {
            await rendition.display(snapshot.cfi);
          } else if (snapshot !== undefined) {
            await rendition.display(snapshot.position);
          } else {
            await rendition.display();
          }
          if (snapshot !== undefined) {
            // B-8：恢复后的 relocated 可能先于内部重定位完成而报 0%，补发一次最终定位
            reportCurrentLocation();
          }
          const navigation: unknown = await book.loaded.navigation;
          tocItems = normalizeNavigation(navigation)
            .map((item: RawNavItem): ReaderTocItem => {
              const title: string = String(item.label ?? '')
                .trim()
                .replace(/\s+/g, ' ');
              return { title, target: String(item.href ?? '') };
            })
            .filter((item: ReaderTocItem): boolean => {
              return item.title.length > 0 && item.target.length > 0;
            });
          props.ctx.onToc?.(tocItems);
        } catch (error) {
          console.error('EPUB 渲染失败', error);
        }
      };
      void load();
    });

    onBeforeUnmount((): void => {
      try {
        rendition?.destroy();
        book?.destroy();
      } catch (error) {
        console.warn('EPUB 资源销毁异常', error);
      }
      rendition = null;
      book = null;
    });

    return { hostRef };
  },
});

export default EpubRendererComponent;

/**
 * EPUB 渲染器适配器：以独立 createApp 宿主承载组件，
 * goto/getToc 经 ReaderBridge 代理，未渲染时安全降级。
 */
export function createEpubRenderer(): ReaderRenderer {
  let app: App | null = null;
  let host: HTMLElement | null = null;
  const bridge: ReaderBridge = {};

  return {
    format: 'EPUB',
    match: (ctx: ReaderContext): boolean => ctx.format === 'EPUB',
    render: (container: HTMLElement, ctx: ReaderContext): void => {
      host = document.createElement('div');
      host.style.height = '100%';
      container.appendChild(host);
      const props: RendererComponentProps = { ctx: { ...ctx, container: host }, bridge };
      app = createApp(EpubRendererComponent, props);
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
.epub-renderer {
  width: 100%;
  height: 100%;
}
</style>
