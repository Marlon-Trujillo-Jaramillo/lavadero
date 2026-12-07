import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: './e2e',
  reporter: 'list',
  use: { baseURL: 'http://127.0.0.1:4173' },
  webServer: {
    // Construye siempre con estos valores: los NEXT_PUBLIC_* quedan fijos en el JS al construir,
    // así que servir un `out/` de otro build (deploy, `npm run build` a secas) rompe las pruebas.
    // webServer.env pisa lo que traiga el shell; next build no deja que .env* pise process.env.
    command: 'npx next build && node scripts/servir.mjs',
    env: {
      NEGOCIO_FIXTURES: '1',
      NEXT_PUBLIC_HORARIOS_FIXTURE: '1',
      NEXT_PUBLIC_NEGOCIO_WHATSAPP: '573233075596',
      NEXT_PUBLIC_BASE_PATH: '',
    },
    url: 'http://127.0.0.1:4173/',
    timeout: 240_000,
    reuseExistingServer: false,
  },
  projects: [{ name: 'chromium', use: { browserName: 'chromium' } }],
});
