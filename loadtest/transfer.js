import http from "k6/http";
import { check } from "k6";

// 10 virtual users, 30 second
export const options = {
  vus: 50,
  duration: "30s",
};

const BASE = __ENV.BASE_URL || "http://localhost:8080";

// ek baar chalta hai — apna naya user, wallets aur deposit bana leta hai
export function setup() {
  const email = `load-${Date.now()}@test.com`;
  const password = "loadtest1234";

  // 1. register
  http.post(`${BASE}/api/v1/auth/register`, JSON.stringify({ email, password }), {
    headers: { "Content-Type": "application/json" },
  });

  // 2. login -> token
  const token = http.post(
    `${BASE}/api/v1/auth/login`,
    JSON.stringify({ email, password }),
    { headers: { "Content-Type": "application/json" } }
  ).body;

  const auth = { headers: { Authorization: `Bearer ${token}` } };

  // 3. do wallets
  const from = http.post(`${BASE}/api/v1/accounts`, null, auth).json();
  const to = http.post(`${BASE}/api/v1/accounts`, null, auth).json();

  // 4. bada deposit — 30s me balance khatam na ho
  http.post(
    `${BASE}/api/v1/accounts/${from.id}/deposit`,
    JSON.stringify({ amount: 1000000 }),
    { headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` } }
  );

  return { token, fromId: from.id, toId: to.id };
}

export default function (data) {
  const res = http.post(
    `${BASE}/api/v1/transfers`,
    JSON.stringify({ fromAccountId: data.fromId, toAccountId: data.toId, amount: 1 }),
    {
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${data.token}`,
        "Idempotency-Key": `${__VU}-${__ITER}-${Date.now()}`,
      },
    }
  );

    check(res, { "2xx": (r) => r.status < 300 });

}
