import { describe, expect, it } from 'vitest';
import { estimateProgressPercent } from './progressPercent';

describe('estimateProgressPercent（B-8 展示百分比计算）', () => {
  it('percentage 已知时直接取整（locations 已生成路径）', () => {
    expect(estimateProgressPercent(0.42, 3, 10)).toBe(42);
    expect(estimateProgressPercent(0.999, 0, 10)).toBe(100);
  });

  it('percentage 为 0（epub.js 以定义值 0 上报）时必须走 spine 估算，不得短路返回 0%', () => {
    expect(estimateProgressPercent(0, 2, 5)).toBe(60);
    expect(estimateProgressPercent(0, 0, 5)).toBe(20);
  });

  it('percentage 为 0 且 spine 未就绪时返回 undefined（调用方跳过回传）', () => {
    expect(estimateProgressPercent(0, undefined, 5)).toBeUndefined();
    expect(estimateProgressPercent(0, 2, 0)).toBeUndefined();
  });

  it('percentage 缺失时按 (spineIndex + 1) / totalSpine 估算（真实数据流）', () => {
    expect(estimateProgressPercent(undefined, 2, 5)).toBe(60);
    expect(estimateProgressPercent(undefined, 0, 5)).toBe(20);
    expect(estimateProgressPercent(undefined, 4, 5)).toBe(100);
  });

  it('spineIndex 越界时收敛到有效范围', () => {
    expect(estimateProgressPercent(undefined, 9, 5)).toBe(100);
    expect(estimateProgressPercent(undefined, -1, 5)).toBe(20);
  });

  it('无法定位（无 percentage 且 spine 未就绪）时返回 undefined，调用方不得回传 0%', () => {
    expect(estimateProgressPercent(undefined, undefined, 0)).toBeUndefined();
    expect(estimateProgressPercent(undefined, 2, 0)).toBeUndefined();
    expect(estimateProgressPercent(undefined, undefined, 5)).toBeUndefined();
  });
});
