<template>
  <div class="pdf-renderer">
    <div class="pdf-renderer__toolbar" data-testid="pdf-toolbar">
      <button
        type="button"
        class="pdf-renderer__button"
        data-testid="pdf-prev"
        :disabled="page <= 1"
        @click="goToPage(page - 1)"
      >
        上一页
      </button>
      <span class="pdf-renderer__indicator" data-testid="pdf-page-indicator"
        >{{ page }} / {{ pageCount }}</span
      >
      <button
        type="button"
        class="pdf-renderer__button"
        data-testid="pdf-next"
        :disabled="page >= pageCount"
        @click="goToPage(page + 1)"
      >
        下一页
      </button>
      <span class="pdf-renderer__divider"></span>
      <button
        type="button"
        class="pdf-renderer__button"
        data-testid="pdf-zoom-out"
        @click="zoom(-zoomStep)"
      >
        缩小
      </button>
      <span class="pdf-renderer__scale" data-testid="pdf-scale">{{ scalePercent }}%</span>
      <button
        type="button"
        class="pdf-renderer__button"
        data-testid="pdf-zoom-in"
        @click="zoom(zoomStep)"
      >
        放大
      </button>
    </div>
    <div class="pdf-renderer__body">
      <canvas ref="canvasRef" class="pdf-renderer__canvas" data-testid="pdf-canvas"></canvas>
    </div>
  </div>
</template>

<script lang="ts">
import {
  type App,
  computed,
  createApp,
  defineComponent,
  onBeforeUnmount,
  onMounted,
  ref,
} from 'vue';
import { getDocument, type PDFDocumentProxy, type RenderTask } from 'pdfjs-dist';
import { contentUrl } from '@/api/modules/content';
import { TRACE_HEADER, createTraceId } from '@/api/request';
import type { ReaderBridge, ReaderContext, ReaderRenderer, ReaderTocItem } from './types';
import './pdfWorker';

/** 默认缩放倍率与上下限。 */
const INITIAL_SCALE = 1;
const MIN_SCALE = 0.5;
const MAX_SCALE = 3;
const SCALE_STEP = 0.25;
/** Range 分段大小：pdfjs 按需拉取单段字节（T1.5-④，后端 Accept-Ranges 已就绪）。 */
const RANGE_CHUNK_SIZE = 64 * 1024;

/** PdfRenderer 组件宿主 props（适配器与组件共用契约；类型别名以获得隐式索引签名）。 */
type RendererComponentProps = {
  ctx: ReaderContext;
  bridge: ReaderBridge;
};

/** pdf.js 渲染宿主组件：拉取内容 → getDocument → 逐页渲染 canvas。 */
const PdfRendererComponent = defineComponent({
  name: 'PdfRenderer',
  props: {
    ctx: { type: Object as () => ReaderContext, required: true },
    bridge: { type: Object as () => ReaderBridge, required: true },
  },
  setup(props) {
    const canvasRef = ref<HTMLCanvasElement | null>(null);
    const page = ref(1);
    const pageCount = ref(0);
    const scale = ref(INITIAL_SCALE);
    const scalePercent = computed((): number => Math.round(scale.value * 100));
    let pdfDoc: PDFDocumentProxy | null = null;
    let renderTask: RenderTask | null = null;

    /** 渲染指定页：viewport 按当前 scale 计算，完成后回传进度。 */
    const renderPage = async (pageNum: number): Promise<void> => {
      if (pdfDoc === null) {
        return;
      }
      const clamped: number = Math.min(Math.max(pageNum, 1), pdfDoc.numPages);
      const pdfPage = await pdfDoc.getPage(clamped);
      const viewport = pdfPage.getViewport({ scale: scale.value });
      const canvas: HTMLCanvasElement | null = canvasRef.value;
      const context: CanvasRenderingContext2D | null = canvas?.getContext('2d') ?? null;
      if (canvas === null || context === null) {
        return;
      }
      canvas.width = Math.floor(viewport.width);
      canvas.height = Math.floor(viewport.height);
      if (renderTask !== null && typeof renderTask.cancel === 'function') {
        renderTask.cancel();
      }
      renderTask = pdfPage.render({ canvasContext: context, viewport });
      await renderTask.promise;
      page.value = clamped;
      props.ctx.onProgress?.({
        position: Math.round((clamped / pdfDoc.numPages) * 100),
        page: clamped,
      });
    };

    /** 跳页：越界收敛到有效页码。 */
    const goToPage = (pageNum: number): void => {
      if (Number.isNaN(pageNum)) {
        return;
      }
      void renderPage(pageNum);
    };

    /** 缩放：按步进调整并重绘当前页。 */
    const zoom = (delta: number): void => {
      const next: number = Math.min(MAX_SCALE, Math.max(MIN_SCALE, scale.value + delta));
      if (next === scale.value) {
        return;
      }
      scale.value = next;
      void renderPage(page.value);
    };

    onMounted((): void => {
      const load = async (): Promise<void> => {
        try {
          // DEF-3（T1.5-④）：交给 pdfjs 内容 URL 自行协商 HTTP Range（206 分段按需拉取），
          // 禁止全量 fetchContent 预取；disableStream:true 使 pdfjs 走
          // PDFFetchStreamRangeReader（初始请求即携带 Range: bytes=0-{chunk-1}），
          // 否则 PDFFetchStreamReader 会先全量拉取整份文件（QA Round 2 实证）。
          pdfDoc = await getDocument({
            url: contentUrl(props.ctx.uuid),
            httpHeaders: { [TRACE_HEADER]: createTraceId() },
            rangeChunkSize: RANGE_CHUNK_SIZE,
            disableAutoFetch: true,
            disableStream: true,
          }).promise;
          pageCount.value = pdfDoc.numPages;
          const bridge: ReaderBridge = props.bridge;
          bridge.goto = (target: string): void => {
            goToPage(Number.parseInt(target, 10));
          };
          bridge.getToc = (): ReaderTocItem[] => {
            const items: ReaderTocItem[] = [];
            for (let index = 1; index <= pageCount.value; index += 1) {
              items.push({ title: `第 ${index} 页`, target: String(index) });
            }
            return items;
          };
          props.ctx.onToc?.(bridge.getToc());
          // 初始定位（§7-8）：position 为页码（1 起），越界收敛到有效范围
          const initialPage: number = Math.min(
            Math.max(Number(props.ctx.initialProgress?.position ?? 1) || 1, 1),
            pdfDoc.numPages,
          );
          await renderPage(initialPage);
        } catch (error) {
          console.error('PDF 渲染失败', error);
        }
      };
      void load();
    });

    onBeforeUnmount((): void => {
      try {
        if (renderTask !== null && typeof renderTask.cancel === 'function') {
          renderTask.cancel();
        }
        void pdfDoc?.destroy();
      } catch (error) {
        console.warn('PDF 资源销毁异常', error);
      }
      renderTask = null;
      pdfDoc = null;
    });

    return { canvasRef, page, pageCount, scalePercent, zoomStep: SCALE_STEP, goToPage, zoom };
  },
});

export default PdfRendererComponent;

/**
 * PDF 渲染器适配器：以独立 createApp 宿主承载组件，
 * goto 按页码跳转、getToc 返回逐页目录，未渲染时安全降级。
 */
export function createPdfRenderer(): ReaderRenderer {
  let app: App | null = null;
  let host: HTMLElement | null = null;
  const bridge: ReaderBridge = {};

  return {
    format: 'PDF',
    match: (ctx: ReaderContext): boolean => ctx.format === 'PDF',
    render: (container: HTMLElement, ctx: ReaderContext): void => {
      host = document.createElement('div');
      host.style.height = '100%';
      container.appendChild(host);
      const props: RendererComponentProps = { ctx: { ...ctx, container: host }, bridge };
      app = createApp(PdfRendererComponent, props);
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

.pdf-renderer {
  display: flex;
  flex-direction: column;
  height: 100%;

  &__toolbar {
    display: flex;
    align-items: center;
    gap: @space-sm;
    padding: @space-sm @space-md;
  }

  &__button {
    cursor: pointer;
  }

  &__body {
    flex: 1;
    overflow: auto;
    text-align: center;
  }

  &__canvas {
    max-width: 100%;
  }
}
</style>
