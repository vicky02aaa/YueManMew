/**
 * B-8 复修：EPUB 展示百分比计算（纯函数，独立单测覆盖）。
 *
 * epub.js 的 {@code location.start.percentage} 依赖 {@code book.locations.generate()}
 * （全书分页统计，大书成本高，阶段 1 未启用），因此真实数据流中它恒为 undefined。
 * 缺失时按 spine 序号占已加载总章节数估算：(index + 1) / totalSpine ——
 * 采用 (index + 1) 而非 index，保证任何合法定位（含第一章）都不会显示 0%。
 */

/**
 * 计算阅读进度展示百分比。
 *
 * @param percentage  epub.js 提供的精确百分比（0~1），locations 未生成时为 undefined
 * @param spineIndex  relocated/currentLocation 的 spine 序号（0 起），未知时为 undefined
 * @param totalSpine  已加载 spine 总章节数，未知时为 0
 * @returns 展示百分比（0~100 取整）；无法定位时返回 undefined（调用方应跳过回传而非报 0%）
 */
export function estimateProgressPercent(
  percentage: number | undefined,
  spineIndex: number | undefined,
  totalSpine: number,
): number | undefined {
  if (typeof percentage === 'number') {
    return Math.round(percentage * 100);
  }
  if (typeof spineIndex !== 'number' || !Number.isFinite(spineIndex) || totalSpine <= 0) {
    return undefined;
  }
  const clamped: number = Math.min(Math.max(Math.floor(spineIndex), 0), totalSpine - 1);
  return Math.round(((clamped + 1) / totalSpine) * 100);
}
