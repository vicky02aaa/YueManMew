import { createRouter, createWebHistory, type Router } from 'vue-router';
import { registerGuard } from './guard';
import { routes } from './routes';

/** 路由实例：HTML5 history + 聚合路由表 + 前置守卫。 */
export const router: Router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior: (): { top: number } => ({ top: 0 }),
});

registerGuard(router);

export default router;
