"use client";

import { useState, type FormEvent } from "react";
import { ArrowLeft, LockKeyhole } from "lucide-react";

const API = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4000";

export default function ResetPasswordPage() {
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setError(""); setMessage("");
    if (password !== confirm) { setError("The passwords do not match."); return; }
    const token = new URLSearchParams(window.location.search).get("token");
    if (!token) { setError("The reset link is missing its token."); return; }
    setBusy(true);
    try {
      const response = await fetch(API + "/v1/auth/reset-password", {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ token, password }),
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.error ?? "Unable to reset password");
      setMessage(data.message ?? "Password updated. Sign in with your new password.");
      setPassword(""); setConfirm("");
    } catch (e) { setError(e instanceof Error ? e.message : "Network error"); }
    finally { setBusy(false); }
  }

  return <main className="account-shell"><section className="account-card">
    <a href="/account" className="account-back"><ArrowLeft size={16}/> Back to sign in</a>
    <a href="/" className="brand"><span className="brand-mark">أ</span><span>AMAL<small>HOPE FOR BUSINESS</small></span></a>
    <span className="section-kicker">SECURE ACCOUNT RECOVERY</span><h1>Choose a new password</h1>
    <p className="account-subtitle">Use at least 10 characters. Your existing sessions will be signed out.</p>
    <form onSubmit={submit}><label>New password<div className="account-input"><LockKeyhole size={17}/><input type="password" required minLength={10} maxLength={72} autoComplete="new-password" value={password} onChange={e=>setPassword(e.target.value)}/></div></label>
      <label>Confirm new password<div className="account-input"><LockKeyhole size={17}/><input type="password" required minLength={10} maxLength={72} autoComplete="new-password" value={confirm} onChange={e=>setConfirm(e.target.value)}/></div></label>
      {error && <p className="account-error">{error}</p>}{message && <div className="account-notice"><p>{message}</p><a href="/account">Go to sign in</a></div>}
      <button className="account-submit" disabled={busy}>{busy ? "Updating…" : "Update password"}</button>
    </form>
  </section></main>;
}
