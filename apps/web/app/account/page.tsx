"use client";
import { useState, type FormEvent } from "react";
import { ArrowLeft, LockKeyhole, Mail, UserRound } from "lucide-react";

const API = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4000";

export default function AccountPage() {
  const [mode, setMode] = useState<"login" | "register">("register");
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const response = await fetch(`${API}/v1/auth/${mode}`, {
        method: "POST",
        credentials: "include",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(mode === "register" ? { displayName, email, password } : { email, password }),
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.error ?? "Unable to sign in");
      window.location.assign("/dashboard");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Network error. Check the API service.");
    } finally { setBusy(false); }
  }

  return <main className="account-shell">
    <a href="/" className="account-back"><ArrowLeft size={16}/> Back to AMAL</a>
    <section className="account-card">
      <a href="/" className="brand"><span className="brand-mark">أ</span><span>AMAL<small>HOPE FOR BUSINESS</small></span></a>
      <span className="section-kicker">YOUR BUSINESS STARTS HERE</span>
      <h1>{mode === "register" ? "Create your account" : "Welcome back"}</h1>
      <p className="account-subtitle">Manage your digital menu and business presence in one place.</p>
      <div className="account-tabs"><button className={mode === "register" ? "active" : ""} onClick={() => {setMode("register");setError("");}}>Create account</button><button className={mode === "login" ? "active" : ""} onClick={() => {setMode("login");setError("");}}>Sign in</button></div>
      <form onSubmit={submit}>
        {mode === "register" && <label>Your name<div className="account-input"><UserRound size={17}/><input required minLength={2} maxLength={160} value={displayName} onChange={e=>setDisplayName(e.target.value)} placeholder="Your full name"/></div></label>}
        <label>Email address<div className="account-input"><Mail size={17}/><input required type="email" autoComplete="email" value={email} onChange={e=>setEmail(e.target.value)} placeholder="you@example.com"/></div></label>
        <label>Password<div className="account-input"><LockKeyhole size={17}/><input required type="password" minLength={10} maxLength={72} autoComplete={mode === "register" ? "new-password" : "current-password"} value={password} onChange={e=>setPassword(e.target.value)} placeholder="At least 10 characters"/></div></label>
        {error && <p className="account-error">{error}</p>}
        <button className="account-submit" disabled={busy}>{busy ? "Please wait…" : mode === "register" ? "Create account" : "Sign in"}</button>
      </form>
      <p className="account-legal">By continuing, you agree to use AMAL responsibly. Email verification and password recovery will be added before public commercial launch.</p>
    </section>
  </main>;
}
