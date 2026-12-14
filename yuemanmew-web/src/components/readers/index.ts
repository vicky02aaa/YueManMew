import { registerRenderer } from './registry';
import { createEpubRenderer } from './EpubRenderer.vue';
import { createPdfRenderer } from './PdfRenderer.vue';
import { createTxtRenderer } from './TxtRenderer.vue';

/** 注册表函数统一出口：容器与调用方只依赖本入口。 */
export { getRenderer, registerRenderer, registeredFormats, clearRenderers } from './registry';

/**
 * 渲染器统一注册入口（阶段1：EPUB/PDF/TXT 三格式）。
 * 容器在注册表缺格式时调用；新增格式在此追加注册即可，不改容器代码。
 */
export function registerAllRenderers(): void {
  registerRenderer(createEpubRenderer());
  registerRenderer(createPdfRenderer());
  registerRenderer(createTxtRenderer());
}
