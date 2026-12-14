import { describe, expect, it } from 'vitest';
import { buildRangeHeader, CONTENT_ENDPOINTS, contentUrl } from './content';

describe('api/modules/content 纯函数回归（F23）', () => {
  it('buildRangeHeader 生成闭区间字节头', () => {
    expect(buildRangeHeader({ start: 0, end: 99 })).toBe('bytes=0-99');
    expect(buildRangeHeader({ start: 1024, end: 2047 })).toBe('bytes=1024-2047');
  });

  it('CONTENT_ENDPOINTS.read 对 uuid 做 URI 编码', () => {
    expect(CONTENT_ENDPOINTS.read('plain-uuid')).toBe('/content/plain-uuid');
    expect(CONTENT_ENDPOINTS.read('u v/1')).toBe('/content/u%20v%2F1');
  });

  it('contentUrl 拼接 API 前缀', () => {
    expect(contentUrl('abc')).toContain('/content/abc');
    expect(contentUrl('abc').startsWith('/api/v1')).toBe(true);
  });
});
