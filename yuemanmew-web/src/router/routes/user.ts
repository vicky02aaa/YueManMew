import type { RouteRecordRaw } from 'vue-router';
import UserLayout from '@/layouts/UserLayout.vue';
import BlankLayout from '@/layouts/BlankLayout.vue';
import { bookshelfRoute } from './modules/bookshelf';
import { uploadRoute } from './modules/upload';
import { readerRoute } from './modules/reader';

/** 用户端路由表：书架/上传使用 UserLayout，阅读器使用 BlankLayout。 */
export const userRoutes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'UserRoot',
    component: UserLayout,
    children: [bookshelfRoute, uploadRoute],
  },
  {
    path: '/read',
    name: 'ReaderRoot',
    component: BlankLayout,
    children: [readerRoute],
  },
];
