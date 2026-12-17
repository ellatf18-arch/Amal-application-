"use client";

import { useEffect, useState } from "react";
import { CheckCircle2, MailCheck } from "lucide-react";

const API = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4000";

export default function VerifyEmailPage() {
  const [state, setState] = useState<"loading" | "success" | "error">("loading");
  const [message, setMessage] = useState("Verifying your email address…");

  useEffect(() => {
    const token = new URLSearchParams(window.location.search).get("token");
    if (!token) { setState("error"); setMessage("The verification link is missing its token."); return; }
    fetch(API + "/v1/auth/verify-email", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token }),
    }).then(async response => {
      const data = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(data.error ?? "This link is invalid or expired.");
      setState("success"); setMessage(data.message ?? "Your email is verified.");
    }).catch(error => {
      setState("error"); setMessage(error instanceof Error ? error.message : "Unable to verify email.");
    });
  }, []);

  return <main className="account-shell"><section className="account-card verification-card">
    <a href="/" className="brand"><span className="brand-mark">أ</span><span>AMAL<small>HOPE FOR BUSINESS</small></span></a>
    <div className={state === "success" ? "verification-icon success" : "verification-icon"}>{state === "success" ? <CheckCircle2 size={30}/> : <MailCheck size={30}/>}</div>
    <span className="section-kicker">EMAIL VERIFICATION</span>
    <h1>{state === "success" ? "Email verified" : state === "error" ? "Verification issue" : "Confirming your email"}</h1>
    <p className="account-subtitle">{message}</p>
    {state !== "loading" && <a className="account-submit account-submit-link" href="/account">Continue to AMAL sign in</a>}
  </section></main>;
}
