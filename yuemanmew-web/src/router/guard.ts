import type { RouteLocationNormalized, Router } from 'vue-router';

/** 守卫调用记录，便于单测与 DevTools 观测（阶段3 在此接权限）。 */
export interface GuardInvocation {
  from: string;
  to: string;
}

export const guardCalls: GuardInvocation[] = [];

/** 清空守卫调用记录（测试辅助）。 */
export function resetGuardCalls(): void {
  guardCalls.length = 0;
}

/** 注册全局前置守卫：一期直接放行，但钩子可观测。 */
export function registerGuard(router: Router): void {
  router.beforeEach((to: RouteLocationNormalized, from: RouteLocationNormalized): true => {
    guardCalls.push({ from: from.fullPath, to: to.fullPath });
    console.debug('[ym-router] 守卫放行', from.fullPath, '->', to.fullPath);
    return true;
  });
}
