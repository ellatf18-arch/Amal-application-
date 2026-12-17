"use client";

import { useState, type FormEvent } from "react";
import { ArrowLeft, Mail } from "lucide-react";

const API = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4000";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true); setError(""); setMessage("");
    try {
      const response = await fetch(API + "/v1/auth/forgot-password", {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email }),
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.error ?? "Unable to request password reset");
      setMessage(data.message ?? "If an account exists, reset instructions will be sent.");
    } catch (e) { setError(e instanceof Error ? e.message : "Network error"); }
    finally { setBusy(false); }
  }

  return <main className="account-shell"><section className="account-card">
    <a href="/account" className="account-back"><ArrowLeft size={16}/> Back to sign in</a>
    <a href="/" className="brand"><span className="brand-mark">أ</span><span>AMAL<small>HOPE FOR BUSINESS</small></span></a>
    <span className="section-kicker">ACCOUNT RECOVERY</span><h1>Forgot your password?</h1>
    <p className="account-subtitle">Enter your account email. If it exists, we will send a secure reset link.</p>
    <form onSubmit={submit}><label>Email address<div className="account-input"><Mail size={17}/><input type="email" required autoComplete="email" value={email} onChange={e=>setEmail(e.target.value)} placeholder="you@example.com"/></div></label>
      {error && <p className="account-error">{error}</p>}{message && <div className="account-notice"><p>{message}</p></div>}
      <button className="account-submit" disabled={busy}>{busy ? "Sending…" : "Send reset link"}</button>
    </form>
  </section></main>;
}
