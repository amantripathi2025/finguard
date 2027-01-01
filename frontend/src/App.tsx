import { useState } from "react";

const API = "http://localhost:8080";

type Account = { id: string; type: string; currency: string; status: string; balance: string };
type Tx = { id: string; journalEntryId: string; amount: string; createdAt: string };

export default function App() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [token, setToken] = useState<string | null>(null);
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [error, setError] = useState("");

  const [fromId, setFromId] = useState("");
  const [toId, setToId] = useState("");
  const [amount, setAmount] = useState("");
  const [message, setMessage] = useState("");

  const [history, setHistory] = useState<Tx[]>([]);
  const [historyAccount, setHistoryAccount] = useState("");
  const [nextCursor, setNextCursor] = useState<string | null>(null);

  async function loadAccounts(t: string) {
    const acc = await fetch(`${API}/api/v1/accounts`, {
      headers: { Authorization: `Bearer ${t}` },
    });
    setAccounts(await acc.json());
  }

  async function loadHistory(accountId: string) {
    setHistoryAccount(accountId);
    const res = await fetch(`${API}/api/v1/accounts/${accountId}/transactions?limit=5`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    const page = await res.json();
    setHistory(page.items);
    setNextCursor(page.nextCursor);
  }

  async function loadMore() {
    if (!nextCursor) return;
    const res = await fetch(
      `${API}/api/v1/accounts/${historyAccount}/transactions?limit=5&cursor=${nextCursor}`,
      { headers: { Authorization: `Bearer ${token}` } }
    );
    const page = await res.json();
    setHistory([...history, ...page.items]);
    setNextCursor(page.nextCursor);
  }

  async function login(e: React.FormEvent) {
    e.preventDefault();
    setError("");

    const res = await fetch(`${API}/api/v1/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password }),
    });

    if (!res.ok) {
      setError("Login failed");
      return;
    }

    const t = await res.text();
    setToken(t);
    await loadAccounts(t);
  }

  async function send(e: React.FormEvent) {
    e.preventDefault();
    setMessage("");

    const key = crypto.randomUUID();

    const res = await fetch(`${API}/api/v1/transfers`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
        "Idempotency-Key": key,
      },
      body: JSON.stringify({ fromAccountId: fromId, toAccountId: toId, amount: Number(amount) }),
    });

    if (!res.ok) {
      setMessage("Transfer failed");
      return;
    }

    setMessage("Transfer ok: " + (await res.text()));
    await loadAccounts(token!);
  }

  if (token) {
    return (
      <div style={{ padding: 24 }}>
        <h1>FinGuard</h1>
        <p>Logged in</p>

        <h2>Your wallets</h2>
        {accounts.map((a) => (
          <div key={a.id} style={{ border: "1px solid #444", padding: 8, marginBottom: 8 }}>
            {a.type} · {a.currency} · ₹{a.balance} · {a.id}
            {" "}
            <button onClick={() => loadHistory(a.id)}>History</button>
          </div>
        ))}

        <h2>Send money</h2>
        <form onSubmit={send}>
          <div>
            <select value={fromId} onChange={(e) => setFromId(e.target.value)}>
              <option value="">from</option>
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>{a.id.slice(0, 8)} (₹{a.balance})</option>
              ))}
            </select>
          </div>
          <div>
            <select value={toId} onChange={(e) => setToId(e.target.value)}>
              <option value="">to</option>
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>{a.id.slice(0, 8)} (₹{a.balance})</option>
              ))}
            </select>
          </div>
          <div><input placeholder="amount" value={amount} onChange={(e) => setAmount(e.target.value)} /></div>
          <button type="submit">Send</button>
        </form>
        {message && <p>{message}</p>}

        <h2>History</h2>
        {history.map((t) => (
          <div key={t.id} style={{ border: "1px solid #333", padding: 6, marginBottom: 4 }}>
            {t.amount} · {new Date(t.createdAt).toLocaleString()}
          </div>
        ))}
        {nextCursor && <button onClick={loadMore}>Load more</button>}
      </div>
    );
  }

  return (
    <div style={{ padding: 24 }}>
      <h1>FinGuard</h1>
      <form onSubmit={login}>
        <div><input placeholder="email" value={email} onChange={(e) => setEmail(e.target.value)} /></div>
        <div><input placeholder="password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} /></div>
        <button type="submit">Login</button>
      </form>
      {error && <p style={{ color: "red" }}>{error}</p>}
    </div>
  );
}
