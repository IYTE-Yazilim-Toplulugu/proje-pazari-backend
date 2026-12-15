// Read-heavy traffic: project list pages, project details and search.
// Usage: docker run --rm -i --network host -e BASE_URL=http://localhost:8080 grafana/k6:1.4.2 run - < load/k6/browse.js
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const TERMS = ['web', 'mobil', 'yapay', 'veri', 'oyun', 'proje'];

export const options = {
  scenarios: {
    browse: {
      executor: 'ramping-vus',
      stages: [
        { duration: '30s', target: 20 },
        { duration: '1m', target: 50 },
        { duration: '30s', target: 0 },
      ],
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{name:list}': ['p(95)<500'],
    'http_req_duration{name:detail}': ['p(95)<500'],
    'http_req_duration{name:search}': ['p(95)<800'],
  },
};

export default function () {
  const page = Math.floor(Math.random() * 3);
  const list = http.get(`${BASE_URL}/api/v1/projects?page=${page}&size=12`, { tags: { name: 'list' } });
  check(list, { 'list 200': (r) => r.status === 200 });

  const projects = list.status === 200 ? list.json('data.projects') || [] : [];
  if (projects.length > 0) {
    const id = projects[Math.floor(Math.random() * projects.length)].projectId;
    const detail = http.get(`${BASE_URL}/api/v1/projects/${id}`, { tags: { name: 'detail' } });
    check(detail, { 'detail 200': (r) => r.status === 200 });
  }

  const q = TERMS[Math.floor(Math.random() * TERMS.length)];
  // Search is rate-limited per IP (60/min). From one load generator, 429s are expected
  // beyond that, so only 200/429 count as healthy here.
  const search = http.get(`${BASE_URL}/api/v1/search/projects?q=${q}&page=0&size=12`, {
    tags: { name: 'search' },
    responseCallback: http.expectedStatuses(200, 429),
  });
  check(search, { 'search 200/429': (r) => r.status === 200 || r.status === 429 });

  sleep(1);
}
