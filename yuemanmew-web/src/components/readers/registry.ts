import type { ReaderRenderer } from './types';

/**
 * format → renderer 注册表（阶段0 为空注册表）。
 * 阶段1 起由各渲染器模块调用 registerRenderer 注册；容器只按 format 查询。
 */
const rendererMap = new Map<BookFormat, ReaderRenderer>();

/** 注册/替换某格式的渲染器。 */
export function registerRenderer(renderer: ReaderRenderer): void {
  rendererMap.set(renderer.format, renderer);
}

/** 按格式取渲染器；阶段0 空注册表恒返回 undefined。 */
export function getRenderer(format: BookFormat): ReaderRenderer | undefined {
  return rendererMap.get(format);
}

/** 列出已注册格式（阶段0 为空数组）。 */
export function registeredFormats(): BookFormat[] {
  return [...rendererMap.keys()];
}

/** 清空注册表（测试与热更新使用）。 */
export function clearRenderers(): void {
  rendererMap.clear();
}
