import type { RouteRecordRaw } from 'vue-router';
import NotFound from '@/views/error/404.vue';
import { adminRoutes } from './admin';
import { userRoutes } from './user';

/** 一期恒为 false；阶段4 通过 VITE_ENABLE_ADMIN=true 开启管理端。 */
export const isAdminEnabled: boolean = import.meta.env.VITE_ENABLE_ADMIN === 'true';

/** 构造路由表：仅在开关打开时挂载 admin 路由；404 兜底永远最后。 */
export function createRoutes(enableAdmin: boolean = isAdminEnabled): RouteRecordRaw[] {
  const notFoundRoute: RouteRecordRaw = {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: NotFound,
    meta: { title: '页面不存在' },
  };
  return enableAdmin
    ? [...userRoutes, ...adminRoutes, notFoundRoute]
    : [...userRoutes, notFoundRoute];
}

/** 应用实际使用的路由表。 */
export const routes: RouteRecordRaw[] = createRoutes();
