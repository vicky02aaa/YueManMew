import type { RouteRecordRaw } from 'vue-router';

/** 上传页路由元对象：挂在 UserLayout 下（阶段0 仅空骨架）。 */
export const uploadRoute: RouteRecordRaw = {
  path: 'upload',
  name: 'Upload',
  component: () => import('@/views/user/upload/Index.vue'),
  meta: { title: '上传', layout: 'user' },
};
