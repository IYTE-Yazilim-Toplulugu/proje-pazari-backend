// Write path: signed-in users applying to open projects.
// Needs pre-created, verified accounts: USERS="a@std.iyte.edu.tr:Pass123!,b@...:..."
// Usage: docker run --rm -i --network host -e BASE_URL=... -e USERS=... grafana/k6:1.4.2 run - < load/k6/apply.js
import http from 'k6/http';
import { check, fail, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const USERS = (__ENV.USERS || '').split(',').filter(Boolean).map((u) => u.split(':'));

export const options = {
  vus: Math.max(1, USERS.length),
  duration: '1m',
  thresholds: {
    'http_req_duration{name:apply}': ['p(95)<800'],
    // 409 (already applied) and 429 (rate limit) are expected outcomes, not errors.
    http_req_failed: ['rate<0.01'],
  },
};

export function setup() {
  if (USERS.length === 0) fail('Set USERS=email:password,...');
  const tokens = USERS.map(([email, password]) => {
    const r = http.post(`${BASE_URL}/api/v1/auth/login`, JSON.stringify({ email, password }), {
      headers: { 'Content-Type': 'application/json' },
    });
    if (r.status !== 200) fail(`login failed for ${email}: ${r.status}`);
    return r.json('data.accessToken');
  });
  const list = http.get(`${BASE_URL}/api/v1/projects?status=OPEN&size=50`);
  const projects = (list.json('data.projects') || []).map((p) => p.projectId);
  if (projects.length === 0) fail('No OPEN projects to apply to');
  return { tokens, projects };
}

export default function ({ tokens, projects }) {
  const token = tokens[(__VU - 1) % tokens.length];
  const id = projects[Math.floor(Math.random() * projects.length)];
  const r = http.post(`${BASE_URL}/api/v1/projects/${id}/applications`, null, {
    headers: { Authorization: `Bearer ${token}` },
    tags: { name: 'apply' },
    responseCallback: http.expectedStatuses(200, 201, 400, 403, 409, 429),
  });
  check(r, { 'apply handled': (res) => [200, 201, 400, 403, 409, 429].includes(res.status) });
  sleep(2);
}
