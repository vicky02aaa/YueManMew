import type { RouteRecordRaw } from 'vue-router';

/** 阅读器路由元对象：/:bookId，挂在 BlankLayout 下全屏展示。 */
export const readerRoute: RouteRecordRaw = {
  path: ':bookId',
  name: 'Reader',
  component: () => import('@/views/user/reader/Index.vue'),
  meta: { title: '阅读', layout: 'blank' },
};
