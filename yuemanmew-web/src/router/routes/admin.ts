import type { RouteRecordRaw } from 'vue-router';
import AdminLayout from '@/layouts/AdminLayout.vue';

/**
 * 管理端路由表（预留）：阶段0 默认不注册。
 * 阶段4 只需在本文件新增子路由，并将 VITE_ENABLE_ADMIN 置为 true 即生效。
 * 当前仅提供占位路由并重定向首页，不引入任何账号/权限页面。
 */
export const adminRoutes: RouteRecordRaw[] = [
  {
    path: '/admin',
    name: 'AdminRoot',
    component: AdminLayout,
    redirect: '/',
    children: [],
    meta: { title: '管理端（预留）', layout: 'admin' },
  },
];
