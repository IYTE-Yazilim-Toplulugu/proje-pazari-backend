// End-to-end smoke test for a running Proje Pazarı stack (frontend + backend + Mailpit).
// Usage: node smoke.mjs  (env: FE=http://localhost:3000 API=http://localhost:8080 MAILPIT=http://localhost:8025)
// Exits non-zero when any check fails. Prints one line per check.
// The last check fills the login rate limit (5/min per IP): wait a minute between runs.
import { chromium } from '@playwright/test';

const FE = process.env.FE || 'http://localhost:3000';
const API = process.env.API || 'http://localhost:8080';
const MAILPIT = process.env.MAILPIT || 'http://localhost:8025';
const run = Date.now().toString(36);
const password = 'Smoke-Pass-123!';
const userA = { email: `smoke.a.${run}@std.iyte.edu.tr`, first: 'Smoke', last: 'Owner' };
const userB = { email: `smoke.b.${run}@std.iyte.edu.tr`, first: 'Smoke', last: 'Reporter' };
const projectName = `Smoke Project ${run}`;

const results = [];
const check = (name, ok, detail = '') => {
  results.push({ name, ok });
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${detail ? `  (${detail})` : ''}`);
};
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
async function api(path, { method = 'GET', token, body, headers = {}, redirect = 'follow' } = {}) {
  const h = { ...headers };
  if (token) h.Authorization = `Bearer ${token}`;
  if (body && !(body instanceof FormData)) h['Content-Type'] = 'application/json';
  const res = await fetch(API + path, {
    method, headers: h, redirect,
    body: body instanceof FormData ? body : body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let json = null;
  try { json = JSON.parse(text); } catch { /* not json */ }
  return { status: res.status, json, headers: res.headers };
}
async function verificationLink(email) {
  for (let i = 0; i < 30; i++) {
    const list = await (await fetch(`${MAILPIT}/api/v1/search?query=${encodeURIComponent(`to:${email}`)}`)).json();
    if (list.messages?.length) {
      const msg = await (await fetch(`${MAILPIT}/api/v1/message/${list.messages[0].ID}`)).json();
      const link = (msg.HTML || msg.Text).match(/https?:\/\/[^"'\s<>]*verify-email[^"'\s<>]*/);
      if (link) return link[0].replace(/&amp;/g, '&');
    }
    await sleep(1000);
  }
  return null;
}
async function registerViaApiAndVerify(u) {
  await api('/api/v1/auth/register', { method: 'POST', body: {
    email: u.email, password, firstName: u.first, lastName: u.last, acceptPrivacyNotice: true, acceptTermsOfUse: true } });
  const link = await verificationLink(u.email);
  const token = link && new URL(link).searchParams.get('token');
  if (token) await api(`/api/v1/auth/verify-email?token=${encodeURIComponent(token)}`);
  const login = await api('/api/v1/auth/login', { method: 'POST', body: { email: u.email, password } });
  return login.json?.data;
}

const browser = await chromium.launch();
const context = await browser.newContext();
const page = await context.newPage();
const cspViolations = [];
page.on('console', (m) => { if (/Content Security Policy|violates the following/i.test(m.text())) cspViolations.push(`${page.url()} ${m.text().slice(0, 160)}`); });

try {
  // 1. Platform hardening visible from outside
  check('API health', (await api('/api/v1/health')).status === 200);
  const prom = await api('/actuator/prometheus');
  check('actuator/prometheus not public on the main port', prom.status !== 200, `status ${prom.status}`);
  const docs = await api('/v3/api-docs');
  check('OpenAPI docs disabled in prod', docs.status !== 200, `status ${docs.status}`);
  const cors = await fetch(`${API}/api/v1/projects`, { method: 'OPTIONS', headers: { Origin: 'https://evil.example', 'Access-Control-Request-Method': 'GET' } });
  check('CORS rejects unknown origin', !cors.headers.get('access-control-allow-origin'));
  const qsRefresh = await api('/api/v1/auth/refresh?refreshToken=x', { method: 'POST' });
  check('refresh token in query string rejected', qsRefresh.status === 400, `status ${qsRefresh.status}`);

  // 2. Registration through the UI with consent
  await page.goto(`${FE}/register`);
  await page.fill('#firstName', userA.first);
  await page.fill('#lastName', userA.last);
  await page.fill('#email', userA.email);
  await page.fill('#password', password);
  await page.fill('#passwordConfirm', password);
  page.on('dialog', (d) => d.accept().catch(() => {}));
  await page.click('button[type=submit]');
  await sleep(500);
  const blockedWithoutConsent = page.url().includes('/register') && !page.url().includes('/complete');
  check('registration blocked without consent', blockedWithoutConsent);
  await page.check('#acceptPrivacyNotice');
  await page.check('#acceptTermsOfUse');
  await page.click('button[type=submit]');
  await page.waitForURL(/register\/complete/, { timeout: 15000 }).catch(() => {});
  check('registration with consent reaches the verify step', page.url().includes('/register/complete'), page.url());

  // 3. Email verification through the link from the real mail
  const link = await verificationLink(userA.email);
  check('verification email delivered (SMTP via MAIL_*)', !!link);
  if (link) {
    const feLink = link.replace(/^https?:\/\/[^/]+/, FE);
    await page.goto(feLink);
    await sleep(3000);
  }

  // 4. Login through the UI; refresh token must be httpOnly
  await page.goto(`${FE}/login`);
  await page.fill('#email', userA.email);
  await page.fill('#password', password);
  await page.click('button[type=submit]');
  await page.waitForURL((u) => !u.pathname.startsWith('/login'), { timeout: 15000 }).catch(() => {});
  const cookies = await context.cookies(FE);
  const refreshCookie = cookies.find((c) => c.name === 'refreshToken');
  const authCookie = cookies.find((c) => c.name === 'authToken');
  check('login sets access token cookie', !!authCookie);
  check('refresh token cookie is httpOnly', refreshCookie?.httpOnly === true);
  const jsSeesRefresh = await page.evaluate(() => document.cookie.includes('refreshToken'));
  check('refresh token not readable from JavaScript', !jsSeesRefresh);

  // 5. Create a project through the UI
  await page.goto(`${FE}/my-projects/new`);
  await page.fill('#projectName', projectName);
  await page.fill('#description', 'Smoke test project created through the browser to check indexing.');
  await page.fill('#summary', 'Smoke summary');
  await page.fill('#requiredSkills', 'Java, TypeScript');
  await page.click('button[type=submit]');
  await page.waitForURL(/\/my-projects\/[0-9A-Z]{26}/, { timeout: 20000 }).catch(() => {});
  const projectId = page.url().match(/my-projects\/([0-9A-Z]{26})/)?.[1];
  check('project created from the UI', !!projectId, page.url());

  // 6. New project becomes searchable (Elasticsearch indexing, BE #176)
  let found = false;
  for (let i = 0; i < 30 && !found; i++) {
    const r = await api(`/api/v1/search/projects?q=${encodeURIComponent(`Smoke Project ${run}`)}&page=0&size=12`);
    found = (r.json?.data?.projects || []).some((p) => p.projectId === projectId);
    if (!found) await sleep(1000);
  }
  check('new project appears in search', found);

  // 7. Token refresh (body) and data export, using API tokens of user A
  const tokensA = (await api('/api/v1/auth/login', { method: 'POST', body: { email: userA.email, password } })).json?.data;
  const refreshed = await api('/api/v1/auth/refresh', { method: 'POST', body: { refreshToken: tokensA?.refreshToken } });
  check('refresh with token in body works', refreshed.status === 200 && !!refreshed.json?.data?.accessToken, `status ${refreshed.status}`);
  const exp = await api('/api/v1/users/me/export', { token: tokensA?.accessToken });
  check('personal data export', exp.status === 200 && /attachment/.test(exp.headers.get('content-disposition') || ''), `status ${exp.status}`);

  // 8. Avatar upload; public link must be reachable by a browser
  const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==', 'base64');
  const form = new FormData();
  form.append('file', new Blob([png], { type: 'image/png' }), 'avatar.png');
  const up = await api('/api/v1/users/me/profile-picture', { method: 'POST', token: tokensA?.accessToken, body: form });
  check('avatar upload', up.status === 200, `status ${up.status}`);
  const me = await api('/api/v1/users/me', { token: tokensA?.accessToken });
  const avatarPath = me.json?.data?.profilePictureUrl;
  const redirect = avatarPath ? await api(`/api/v1/files/${avatarPath}`, { redirect: 'manual' }) : null;
  const location = redirect?.headers.get('location') || '';
  check('avatar link redirects to the public storage URL', location.startsWith('http://localhost:9002/'), location.slice(0, 60));
  const img = location ? await fetch(location) : null;
  check('avatar downloadable from the public URL', img?.status === 200, `status ${img?.status}`);

  // 9. Public profile hides email; project detail hides owner email
  const pub = await api(`/api/v1/users/${tokensA?.userId}`);
  check('public profile hides email', pub.status === 200 && !pub.json?.data?.email);
  const detail = await api(`/api/v1/projects/${projectId}`);
  check('project detail hides owner email', detail.status === 200 && !('ownerEmail' in (detail.json?.data || {})));

  // 10. Another user reports the project
  const tokensB = await registerViaApiAndVerify(userB);
  const rep = await api(`/api/v1/content/flags/PROJECT/${projectId}`, { method: 'POST', token: tokensB?.accessToken, body: { reason: 'SPAM' } });
  check('signed-in user can report content', rep.status === 200, `status ${rep.status}`);
  const anonRep = await api(`/api/v1/content/flags/PROJECT/${projectId}`, { method: 'POST', body: { reason: 'SPAM' } });
  check('anonymous report rejected', anonRep.status === 401 || anonRep.status === 403, `status ${anonRep.status}`);

  // 11. CSP on signed-in pages
  for (const p of ['/', '/projects', `/projects/${projectId}`, '/my-projects', `/my-projects/${projectId}`, '/profile']) {
    await page.goto(FE + p, { waitUntil: 'load' });
    await sleep(1500);
  }
  check('no CSP violations on signed-in pages', cspViolations.length === 0, cspViolations[0] || '');

  // 12. Delete the project from the UI, then delete account A (anonymisation)
  await page.goto(`${FE}/my-projects/${projectId}`);
  await sleep(1500);
  const del = await api(`/api/v1/projects/${projectId}`, { method: 'DELETE', token: tokensA?.accessToken });
  check('project delete', del.status === 200 || del.status === 204, `status ${del.status}`);
  const delAcc = await api('/api/v1/users/me', { method: 'DELETE', token: tokensA?.accessToken });
  check('account deletion', delAcc.status === 200, `status ${delAcc.status}`);
  const relogin = await api('/api/v1/auth/login', { method: 'POST', body: { email: userA.email, password } });
  check('deleted account can no longer log in', relogin.status !== 200, `status ${relogin.status}`);

  // 13. Login rate limit (5/min per IP)
  let limited = false;
  for (let i = 0; i < 8 && !limited; i++) {
    limited = (await api('/api/v1/auth/login', { method: 'POST', body: { email: `nobody.${run}@std.iyte.edu.tr`, password: 'x' } })).status === 429;
  }
  check('login rate limit returns 429', limited);
} catch (e) {
  check('smoke run completed without exceptions', false, e.message);
} finally {
  await browser.close();
}
const failed = results.filter((r) => !r.ok).length;
console.log(`\n${results.length - failed}/${results.length} checks passed`);
process.exit(failed ? 1 : 0);
