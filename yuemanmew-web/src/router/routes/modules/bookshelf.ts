import type { RouteRecordRaw } from 'vue-router';

/** 书架页路由元对象：挂在 UserLayout 下，路径为根路径。 */
export const bookshelfRoute: RouteRecordRaw = {
  path: '',
  name: 'Bookshelf',
  component: () => import('@/views/user/bookshelf/Index.vue'),
  meta: { title: '书架', layout: 'user' },
};
