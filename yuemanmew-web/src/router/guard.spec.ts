import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createMemoryHistory, createRouter } from 'vue-router';
import { guardCalls, registerGuard, resetGuardCalls } from './guard';
import { createRoutes, isAdminEnabled } from './routes';

// 阅读器/书架视图挂载真实业务链（epubjs/pdfjs/axios+antd），路由守卫单测只关心路由元信息，
// 用轻量桩替换视图模块，避免测试环境拉起重型依赖导致超时。
vi.mock('@/views/user/reader/Index.vue', (): Record<string, unknown> => ({
  default: { name: 'ReaderStub' },
}));
vi.mock('@/views/user/bookshelf/Index.vue', (): Record<string, unknown> => ({
  default: { name: 'BookshelfStub' },
}));

describe('router guard 与路由聚合', () => {
  beforeEach((): void => {
    resetGuardCalls();
    vi.spyOn(console, 'debug').mockImplementation((): void => undefined);
  });

  afterEach((): void => {
    vi.restoreAllMocks();
  });

  it('守卫被调用一次且一期直接放行到书架页', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: createRoutes(false) });
    registerGuard(router);

    await router.push('/');

    expect(guardCalls).toHaveLength(1);
    expect(guardCalls[0]?.to).toBe('/');
    expect(router.currentRoute.value.name).toBe('Bookshelf');
  });

  it('/read/test 使用 BlankLayout 对应的阅读器路由', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: createRoutes(false) });
    registerGuard(router);

    await router.push('/read/test');

    expect(router.currentRoute.value.name).toBe('Reader');
    expect(router.currentRoute.value.params['bookId']).toBe('test');
  });

  it('admin 开关关闭时 /admin 落 404', async () => {
    expect(isAdminEnabled).toBe(false);
    expect(createRoutes(false).some((route): boolean => route.path === '/admin')).toBe(false);

    const router = createRouter({ history: createMemoryHistory(), routes: createRoutes(false) });
    registerGuard(router);
    await router.push('/admin');

    expect(router.currentRoute.value.name).toBe('NotFound');
  });

  it('admin 路由仅由 admin.ts + 开关控制', () => {
    expect(createRoutes(true).some((route): boolean => route.path === '/admin')).toBe(true);
    expect(createRoutes(false).some((route): boolean => route.path === '/admin')).toBe(false);
  });
});
