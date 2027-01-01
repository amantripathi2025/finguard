import { useState } from "react";

const API = "http://localhost:8080";

// backend se aane wale shapes
type Account = { id: string; type: string; currency: string; status: string; balance: string };
type Tx = { id: string; journalEntryId: string; amount: string; createdAt: string };

// ₹ me format karo — 850 -> ₹850.00
const inr = (v: string | number) =>
  "₹" + Number(v).toLocaleString("en-IN", { minimumFractionDigits: 2 });

export default function App() {
  // login form
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [token, setToken] = useState<string | null>(null);
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [error, setError] = useState("");
  const [mode, setMode] = useState<"login" | "register">("login");

  // transfer form
  const [fromId, setFromId] = useState("");
  const [toId, setToId] = useState("");
  const [amount, setAmount] = useState("");
  const [message, setMessage] = useState("");

  // history
  const [history, setHistory] = useState<Tx[]>([]);
  const [historyAccount, setHistoryAccount] = useState("");
  const [nextCursor, setNextCursor] = useState<string | null>(null);

  // sab wallets ka total
  const total = accounts.reduce((s, a) => s + Number(a.balance), 0);

  // wallets laao — token header me
  async function loadAccounts(t: string) {
    const acc = await fetch(`${API}/api/v1/accounts`, {
      headers: { Authorization: `Bearer ${t}` },
    });
    setAccounts(await acc.json());
  }

  // ek account ki history ka pehla page
  async function loadHistory(accountId: string) {
    setHistoryAccount(accountId);
    const res = await fetch(`${API}/api/v1/accounts/${accountId}/transactions?limit=3`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    const page = await res.json();
    setHistory(page.items);
    setNextCursor(page.nextCursor);
  }

  // agli page — cursor ke aage
  async function loadMore() {
    if (!nextCursor) return;
    const res = await fetch(
      `${API}/api/v1/accounts/${historyAccount}/transactions?limit=3&cursor=${nextCursor}`,
      { headers: { Authorization: `Bearer ${token}` } }
    );
    const page = await res.json();
    setHistory([...history, ...page.items]);
    setNextCursor(page.nextCursor);
  }

  // login ya register — mode ke hisaab se
  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setError("");

    // register mode -> pehle account banao
    if (mode === "register") {
      const reg = await fetch(`${API}/api/v1/auth/register`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email, password }),
      });
      if (!reg.ok) {
        // server ka asli message dikhao — status ke saath
        const text = await reg.text();
        let detail = text;
        try {
          detail = JSON.parse(text).detail ?? text;
        } catch {
          // plain text body
        }
        setError(`Register failed (${reg.status}): ${detail}`);
        return;
      }
    }

    // phir login (dono mode me)
    const res = await fetch(`${API}/api/v1/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password }),
    });

    if (!res.ok) {
      const body = await res.json().catch(() => null);
      setError(body?.detail ?? "Login failed");
      return;
    }

    const t = await res.text();
    setToken(t);
    await loadAccounts(t);
  }

  // transfer bhejo
  async function send(e: React.FormEvent) {
    e.preventDefault();
    setMessage("");

    // har submit pe naya idempotency key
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
      const body = await res.json().catch(() => null);
      setMessage(body?.detail ?? "Transfer failed");
      return;
    }

    setMessage("Transfer ok: " + (await res.text()));
    await loadAccounts(token!); // balances refresh
  }

  // account permanently delete karo
  async function deleteAccount() {
    if (!confirm("Delete account permanently? Wallets aur history sab delete ho jayegi.")) return;

    const res = await fetch(`${API}/api/v1/me`, {
      method: "DELETE",
      headers: { Authorization: `Bearer ${token}` },
    });

    if (!res.ok) {
      setError("Delete failed");
      return;
    }

    // sab clear — login screen pe wapas
    setToken(null);
    setAccounts([]);
    setHistory([]);
  }

  // ---- logged in screen ----
  if (token) {
    return (
      <div className="shell">
        <header className="topbar">
          <div className="logo">
            <span className="logo-mark">F</span>
            <span className="logo-text">FinGuard</span>
          </div>
          <div className="who">
            <span className="who-email">{email}</span>
            <button
              className="ghost"
              onClick={() => {
                setToken(null);
                setAccounts([]);
                setHistory([]);
              }}
            >
              Logout
            </button>
            <button className="ghost" onClick={deleteAccount}>
              Delete account
            </button>
          </div>
        </header>

        <section className="hero">
          <p className="hero-label">Total balance</p>
          <h1 className="hero-amount">{inr(total)}</h1>
        </section>

        <h2>Wallets</h2>
        <div className="grid">
          {accounts.map((a) => (
            <div className="card wallet" key={a.id}>
              <div>
                <div className="balance">{inr(a.balance)}</div>
                <div className="wallet-id">
                  {a.type} · {a.currency}
                </div>
                <div className="wallet-id mono">{a.id}</div>
              </div>
              <button className="ghost" onClick={() => loadHistory(a.id)}>
                History
              </button>
            </div>
          ))}
        </div>

        <h2>Send money</h2>
        <form className="card form" onSubmit={send}>
          <div className="row">
            <select value={fromId} onChange={(e) => setFromId(e.target.value)}>
              <option value="">from</option>
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.id.slice(0, 8)} ({inr(a.balance)})
                </option>
              ))}
            </select>
            <select value={toId} onChange={(e) => setToId(e.target.value)}>
              <option value="">to</option>
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.id.slice(0, 8)} ({inr(a.balance)})
                </option>
              ))}
            </select>
          </div>
          <div className="row">
            <input placeholder="amount" value={amount} onChange={(e) => setAmount(e.target.value)} />
            <button type="submit">Send</button>
          </div>
          {message && <p className="ok">{message}</p>}
        </form>

        <h2>History</h2>
        <div className="card list">
          {history.map((t) => (
            <div className="tx" key={t.id}>
              <span className={t.amount.startsWith("-") ? "minus" : "plus"}>{inr(t.amount)}</span>
              <span className="tx-date">{new Date(t.createdAt).toLocaleString()}</span>
            </div>
          ))}
          {nextCursor && (
            <button className="ghost" onClick={loadMore} style={{ marginTop: 12 }}>
              Load more
            </button>
          )}
        </div>
      </div>
    );
  }

  // ---- login / register screen ----
  return (
    <div className="shell center">
      <div className="login">
        <div className="logo">
          <span className="logo-mark">F</span>
          <span className="logo-text">FinGuard</span>
        </div>
        <p className="sub">Double-entry ledger and wallet API</p>

        <form className="card form" onSubmit={submit}>
          <input placeholder="email" value={email} onChange={(e) => setEmail(e.target.value)} />
          <input
            placeholder="password (min 8 characters)"
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
          {mode === "register" && <p className="sub">Password: minimum 8 characters</p>}
          <button type="submit">{mode === "login" ? "Login" : "Create account"}</button>
          {error && <p className="err">{error}</p>}
        </form>

        <p className="sub">
          {mode === "login" ? "No account? " : "Already have an account? "}
          <button
            type="button"
            className="ghost"
            onClick={() => setMode(mode === "login" ? "register" : "login")}
          >
            {mode === "login" ? "Register" : "Login"}
          </button>
        </p>
      </div>
    </div>
  );
}
