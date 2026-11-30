import js from '@eslint/js';
import tseslint from 'typescript-eslint';
import globals from 'globals';

export default tseslint.config(
  { ignores: ['dist', 'node_modules', 'test-results', 'playwright-report', 'android', 'ios', 'mobile', 'e2e/android*.mjs', 'e2e/ios.mjs', 'e2e/out', 'capacitor.config.json'] },
  js.configs.recommended,
  ...tseslint.configs.recommended,
  {
    languageOptions: { globals: { ...globals.browser, ...globals.node } },
    rules: {
      '@typescript-eslint/no-unused-vars': ['error', { argsIgnorePattern: '^_' }],
      'no-console': ['error', { allow: ['warn', 'error'] }],
      'max-lines': ['error', { max: 400, skipBlankLines: true, skipComments: true }],
    },
  },
  { files: ['scripts/**', 'e2e/**', 'tests/**'], rules: { 'no-console': 'off', 'max-lines': 'off' } },
  { files: ['src/core/levels/data/**'], rules: { 'max-lines': 'off' } },
);
