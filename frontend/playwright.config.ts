import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: './e2e',
  timeout: 45000,
  expect:{ timeout:8000 },
  fullyParallel:false,
  workers:1,
  reporter:'list',
  use: {
    baseURL:process.env.WEB_URL||'http://127.0.0.1:5417',
    channel: process.env.PW_CHANNEL || undefined,
    viewport:{width:1400,height:920},
    locale:'zh-CN',
    screenshot:'only-on-failure',
    trace:'retain-on-failure',
  }
})
