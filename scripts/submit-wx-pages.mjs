#!/usr/bin/env node
/**
 * 主动向微信搜一搜推送小程序核心页面（wxaapi_submitpages），加速页面收录。
 * 用法：
 *   node scripts/submit-wx-pages.mjs           # 自动读取环境变量或 backend/.env 中的 AppID/Secret 并推送
 *   node scripts/submit-wx-pages.mjs --dry-run # 仅检查配置与待推送页面列表，不发起请求
 */
import { existsSync, readFileSync } from 'node:fs';

const DRY_RUN = process.argv.includes('--dry-run');
const ROOT_DIR = new URL('../', import.meta.url);

function loadEnvFile(fileUrl) {
  const vars = {};
  if (!existsSync(fileUrl)) return vars;
  const content = readFileSync(fileUrl, 'utf8');
  for (const rawLine of content.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith('#')) continue;
    const eq = line.indexOf('=');
    if (eq <= 0) continue;
    const key = line.slice(0, eq).trim();
    let val = line.slice(eq + 1).trim();
    if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
      val = val.slice(1, -1);
    }
    vars[key] = val;
  }
  return vars;
}

function loadAllowedPagesFromSitemap() {
  const sitemapPath = new URL('src/sitemap.json', ROOT_DIR);
  const sitemap = JSON.parse(readFileSync(sitemapPath, 'utf8'));
  const rules = Array.isArray(sitemap?.rules) ? sitemap.rules : [];
  return rules
    .filter((r) => r?.action === 'allow' && r?.page && r.page !== '*')
    .map((r) => ({ path: r.page, query: '' }));
}

async function fetchStableAccessToken(appid, secret) {
  const res = await fetch('https://api.weixin.qq.com/cgi-bin/stable_token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      grant_type: 'client_credential',
      appid,
      secret,
      force_refresh: false,
    }),
  });
  const data = await res.json();
  if (!res.ok || !data?.access_token) {
    throw new Error(`获取微信 access_token 失败: errcode=${data?.errcode ?? res.status}, errmsg=${data?.errmsg || 'unknown'}`);
  }
  return data.access_token;
}

async function submitPages(accessToken, pages) {
  const url = `https://api.weixin.qq.com/wxa/search/wxaapi_submitpages?access_token=${encodeURIComponent(accessToken)}`;
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ pages }),
  });
  const data = await res.json();
  if (!res.ok || data?.errcode !== 0) {
    throw new Error(`提交页面收录失败: errcode=${data?.errcode ?? res.status}, errmsg=${data?.errmsg || 'unknown'}`);
  }
  return data;
}

async function main() {
  const pages = loadAllowedPagesFromSitemap();
  if (!pages.length) {
    throw new Error('src/sitemap.json 中没有找到任何 action=allow 的页面');
  }

  console.log('待推送收录页面：');
  pages.forEach((p, idx) => console.log(`  ${idx + 1}. ${p.path}`));

  if (DRY_RUN) {
    console.log('\n[--dry-run] 预检通过，未发起微信网络请求。');
    return;
  }

  const fileEnv = loadEnvFile(new URL('backend/.env', ROOT_DIR));
  const appid = (process.env.WECHAT_APP_ID || fileEnv.WECHAT_APP_ID || '').trim();
  const secret = (process.env.WECHAT_APP_SECRET || fileEnv.WECHAT_APP_SECRET || '').trim();
  if (!appid || !secret) {
    throw new Error('缺少 WECHAT_APP_ID 或 WECHAT_APP_SECRET（请在环境变量或 backend/.env 中配置）');
  }

  console.log(`\n正在为小程序 ${appid} 获取稳定版 access_token 并推送页面...`);
  const token = await fetchStableAccessToken(appid, secret);
  await submitPages(token, pages);
  console.log('✅ 微信页面收录推送成功（errcode=0）！');
  console.log('提示：微信收录统计有 T+1 ~ T+3 天延迟，请过 1-3 天后在 MP 后台「页面内容接入 -> 接入概况」查看。');
}

main().catch((err) => {
  console.error('❌', err.message || err);
  process.exit(1);
});
