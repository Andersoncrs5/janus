// What people and systems do with Janus on a busy day, all at the same time. ops/cicd/load.sh runs it, and it fails when an
// answer is wrong or takes too long. The times are generous, because the machines of GitHub are small and shared
import { check } from 'k6';
import exec from 'k6/execution';
import http from 'k6/http';

const JANUS = __ENV.JANUS || 'http://localhost:8080';
const TIME = __ENV.TIME || '60s';
const PASSWORD = 'Correct-Horse-Battery-7';
const JSON_BODY = { 'Content-Type': 'application/json' };

function scenario(rate, exec, vus = 10) {
  return { executor: 'constant-arrival-rate', rate, exec, duration: TIME, preAllocatedVUs: vus, maxVUs: 100 };
}

export const options = {
  scenarios: {
    // Each password takes 64 MB and a tenth of a second of a processor, on purpose
    logins: scenario(3, 'login'),
    renewals: scenario(5, 'renew'),
    pages: scenario(40, 'read', 20),
    gateways: scenario(100, 'verify', 30),
    systems: scenario(5, 'provision'),
  },
  thresholds: {
    checks: ['rate==1'],
    // What nobody could even ask, because all the others still waited for an answer
    dropped_iterations: ['count<50'],
    'http_req_duration{scenario:logins}': ['p(95)<1500'],
    'http_req_duration{scenario:renewals}': ['p(95)<400'],
    'http_req_duration{scenario:pages}': ['p(95)<300'],
    'http_req_duration{scenario:gateways}': ['p(95)<200'],
    'http_req_duration{scenario:systems}': ['p(95)<600'],
  },
};

function post(path, body, headers = {}) {
  return http.post(`${JANUS}${path}`, JSON.stringify(body), { headers: { ...JSON_BODY, ...headers } });
}

function bearer(token) {
  return { Authorization: `Bearer ${token}` };
}

function logIn(email, password) {
  const answer = post('/v1/auth/login', { email, password });
  if (!check(answer, { 'the login works': (a) => a.status === 200 })) {
    exec.test.abort(`The login of ${email} says ${answer.status} ${answer.body}`);
  }
  return answer.json('data');
}

export function setup() {
  const run = Date.now();
  const all = Array.from({ length: 15 }, (_, n) => `load-${run}-${n}@example.com`);
  // Who logs in again and again loses the first sessions, so the ones who read are others
  const [readers, people] = [all.slice(0, 5), all.slice(5)];
  for (const email of all) {
    const answer = post(
      '/v1/auth/register',
      { email, username: email.split('@')[0], fullName: 'Somebody Busy', password: PASSWORD },
      { 'Idempotency-Key': crypto.randomUUID() },
    );
    check(answer, { 'the user registers': (a) => a.status === 201 });
  }
  return {
    run,
    people,
    tokens: readers.map((email) => logIn(email, PASSWORD).token),
    operator: logIn(__ENV.OPERATOR || 'admin@janus.local', __ENV.OPERATOR_PASSWORD || 'MasterPassword123!').token,
  };
}

function one(list) {
  return list[Math.floor(Math.random() * list.length)];
}

export function login(data) {
  logIn(one(data.people), PASSWORD);
}

// A refresh token works once, so each of the ones who renew has a login of their own
let refreshToken;

export function renew(data) {
  if (!refreshToken) {
    refreshToken = logIn(one(data.people), PASSWORD).refreshToken;
  }
  const answer = post('/v1/auth/refresh', { refreshToken }, { 'Idempotency-Key': crypto.randomUUID() });
  check(answer, { 'the session goes on': (a) => a.status === 200 });
  refreshToken = answer.status === 200 ? answer.json('data.refreshToken') : undefined;
}

export function read(data) {
  const [path, token] = one([
    ['/v1/user/me', one(data.tokens)],
    ['/v1/session/me', one(data.tokens)],
    ['/v1/device', one(data.tokens)],
    ['/v1/user?size=20&orders=fullName', data.operator],
    ['/v1/audit-log?size=20', data.operator],
    ['/v1/role?size=20', data.operator],
  ]);
  const answer = http.get(`${JANUS}${path}`, { headers: bearer(token), tags: { name: path } });
  check(answer, { 'the page is there': (a) => a.status === 200 });
}

export function verify(data) {
  const answer = http.get(`${JANUS}/v1/access/verify?permission=users:read`, {
    headers: bearer(data.operator),
    tags: { name: '/v1/access/verify' },
  });
  check(answer, { 'the gateway hears yes': (a) => a.status === 200 || a.status === 204 });
}

export function provision(data) {
  const userName = `scim-${data.run}-${exec.scenario.iterationInTest}@example.com`;
  const headers = { ...bearer(data.operator), 'Content-Type': 'application/scim+json' };
  const created = http.post(
    `${JANUS}/scim/v2/Users`,
    JSON.stringify({ userName, displayName: 'Somebody New', active: false }),
    { headers },
  );
  check(created, { 'the other system creates a user': (a) => a.status === 201 });
  const found = http.get(`${JANUS}/scim/v2/Users?filter=${encodeURIComponent(`userName eq "${userName}"`)}`, {
    headers,
    tags: { name: '/scim/v2/Users?filter' },
  });
  check(found, { 'and finds it again': (a) => a.status === 200 && a.json('totalResults') === 1 });
}
