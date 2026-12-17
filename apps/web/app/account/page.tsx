"use client";
import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import Script from "next/script";
import { ArrowLeft, LockKeyhole, Mail, UserRound } from "lucide-react";

const API = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4000";
const GOOGLE_CLIENT_ID = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID ?? "";
declare global {
  interface Window {
    google?: {
      accounts: {
        id: {
          initialize(config: { client_id: string; callback: (response: { credential?: string }) => void }): void;
          renderButton(element: HTMLElement, options: { theme?: string; size?: string; width?: number; text?: string }): void;
        };
      };
    };
  }
}


export default function AccountPage() {
  const [mode, setMode] = useState<"login" | "register">("register");
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [resending, setResending] = useState(false);
  const [googleReady, setGoogleReady] = useState(false);
  const googleButton = useRef<HTMLDivElement>(null);


  const signInWithGoogle = useCallback(async (credential: string) => {
    setBusy(true); setError(""); setNotice("");
    try {
      const response = await fetch(API + "/v1/auth/google", {
        method: "POST", credentials: "include",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ idToken: credential }),
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.error ?? "Google sign-in failed");
      window.location.assign("/dashboard");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Google sign-in failed");
    } finally { setBusy(false); }
  }, []);

  useEffect(() => {
    if (!googleReady || !GOOGLE_CLIENT_ID || !window.google || !googleButton.current) return;
    window.google.accounts.id.initialize({
      client_id: GOOGLE_CLIENT_ID,
      callback: response => { if (response.credential) void signInWithGoogle(response.credential); },
    });
    window.google.accounts.id.renderButton(googleButton.current, {
      theme: "outline", size: "large", width: 320, text: "continue_with",
    });
  }, [googleReady, signInWithGoogle]);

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
      if (mode === "register") {
        setNotice(data.emailSent
          ? "Your account is created. Check your inbox for the verification link before opening your business workspace."
          : "Your account is created, but email delivery is not configured yet. You can request another verification email after SMTP is configured.");
        setPassword("");
        return;
      }
      const meResponse = await fetch(`${API}/v1/auth/me`, { credentials: "include" });
      const me = await meResponse.json();
      if (!me.user?.emailVerified) {
        setNotice("Your email address is not verified yet. Open the verification link we sent to your inbox.");
        return;
      }
      window.location.assign("/dashboard");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Network error. Check the API service.");
    } finally { setBusy(false); }
  }


  async function resendVerification() {
    setResending(true); setError("");
    try {
      const response = await fetch(`${API}/v1/auth/resend-verification`, {
        method: "POST", credentials: "include", headers: { "Content-Type": "application/json" }, body: "{}",
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.error ?? "Unable to resend verification");
      setNotice(data.message ?? "Verification email sent.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to resend verification"); }
    finally { setResending(false); }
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
        {error && <p className="account-error">{error}</p>}{notice && <div className="account-notice"><p>{notice}</p><button type="button" onClick={resendVerification} disabled={resending}>{resending ? "Sending…" : "Resend verification email"}</button></div>}
        <button className="account-submit" disabled={busy}>{busy ? "Please wait…" : mode === "register" ? "Create account" : "Sign in"}</button>
      </form>
      {mode === "login" && <a className="forgot-link" href="/forgot-password">Forgot your password?</a>}
      {GOOGLE_CLIENT_ID && <div className="google-signin-wrap"><div className="account-divider"><span>OR CONTINUE WITH</span></div><div ref={googleButton} className="google-signin-button"/><Script src="https://accounts.google.com/gsi/client" strategy="afterInteractive" onLoad={() => setGoogleReady(true)} onError={() => setError("Google sign-in could not load. Check your connection.")}/></div>}
      <p className="account-legal">Verify your email address to protect your account and unlock your business workspace.</p>
    </section>
  </main>;
}
