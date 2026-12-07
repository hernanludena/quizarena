import { defineConfig } from '@playwright/test';
export default defineConfig({testDir:'./e2e',workers:1,retries:0,timeout:180000,use:{baseURL:process.env.QUIZ_BASE_URL||'https://d3e1v6ntqsv69p.cloudfront.net',trace:'off',screenshot:'off',video:'off'}});
