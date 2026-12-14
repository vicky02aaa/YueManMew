/**
 * lint-staged routing:
 * - staged front-end code: ESLint (diagnostics with file:line) + Prettier check (file:line)
 * - staged back-end Java: Checkstyle via Maven, with file:line diagnostics
 * Commands are check-only on purpose: violations block the commit instead of being silently rewritten.
 */
module.exports = {
  'yuemanmew-web/**/*.{ts,js,vue}': [
    'pnpm --dir yuemanmew-web exec eslint',
    'node scripts/check-prettier.cjs',
  ],
  'yuemanmew-web/**/*.{json,html,css,less}': ['node scripts/check-prettier.cjs'],
  'yuemanmew-server/src/**/*.java': [
    () => 'mvn -f yuemanmew-server/pom.xml checkstyle:check',
  ],
};
