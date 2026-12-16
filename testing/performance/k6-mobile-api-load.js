import http from 'k6/http';
import { check, sleep } from 'k6';

/**
 * MelodySync Mobile Backend / Health Endpoint Gradual Ramp-Up Load Test
 * Safe non-destructive load test targeting staging or local health endpoints.
 */
export const options = {
  stages: [
    { duration: '20s', target: 10 },
    { duration: '40s', target: 25 },
    { duration: '20s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.02'],
    http_req_duration: ['p(95)<600'],
  },
};

const TARGET_URL = __ENV.TARGET_URL || 'https://example.com/';

export default function () {
  const res = http.get(TARGET_URL);
  check(res, {
    'status is 2xx or 3xx': (r) => r.status >= 200 && r.status < 400,
    'response time < 600ms': (r) => r.timings.duration < 600,
  });
  sleep(1);
}
