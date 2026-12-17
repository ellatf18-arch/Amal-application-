"use client";

import { useCallback, useEffect, useState } from "react";
import { ArrowLeft, CheckCircle2, Clock3, LogOut, ShieldCheck, Store, XCircle } from "lucide-react";

const API = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4000";
type Business = {
  id: string; name: string; slug: string; status: string;
  phone: string | null; address: string | null; description: string | null;
  owner_email: string; owner_name: string; created_at: string;
};
type User = { id: string; email: string; displayName: string; isPlatformAdmin: boolean };

export default function AdminPage() {
  const [user, setUser] = useState<User | null>(null);
  const [businesses, setBusinesses] = useState<Business[]>([]);
  const [status, setStatus] = useState<"pending" | "active" | "suspended" | "archived">("pending");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  const api = useCallback(async (path: string, init: RequestInit = {}) => {
    const headers = new Headers(init.headers);
    if (init.body && !headers.has("Content-Type")) headers.set("Content-Type", "application/json");
    const response = await fetch(API + path, { ...init, credentials: "include", headers });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(data.error ?? "Request failed");
    return data;
  }, []);

  const load = useCallback(async () => {
    setError("");
    const me = await api("/v1/auth/me");
    setUser(me.user);
    if (!me.user.isPlatformAdmin) throw new Error("This account is not a platform administrator.");
    const result = await api("/v1/platform/businesses?status=" + status);
    setBusinesses(result.businesses);
  }, [api, status]);

  useEffect(() => {
    let alive = true;
    (async () => {
      try { await load(); }
      catch (e) { if (alive) setError(e instanceof Error ? e.message : "Unable to load admin workspace"); }
      finally { if (alive) setLoading(false); }
    })();
    return () => { alive = false; };
  }, [load]);

  async function changeStatus(business: Business, next: "active" | "suspended" | "archived") {
    const action = next === "active" ? "approve and publish" : next === "archived" ? "reject and archive" : "suspend";
    if (!window.confirm(`Are you sure you want to ${action} ${business.name}?`)) return;
    setBusy(business.id); setError(""); setMessage("");
    try {
      await api(`/v1/platform/businesses/${business.id}/status`, {
        method: "PATCH", body: JSON.stringify({ status: next }),
      });
      setMessage(`${business.name} updated: ${next}.`);
      await load();
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to update business"); }
    finally { setBusy(""); }
  }

  async function logout() {
    try { await api("/v1/auth/logout", { method: "POST", body: "{}" }); }
    finally { window.location.assign("/"); }
  }

  if (loading) return <main className="admin-shell"><p>Loading platform workspace…</p></main>;
  return <main className="admin-shell">
    <header className="admin-header">
      <a href="/" className="brand"><span className="brand-mark">أ</span><span>AMAL<small>PLATFORM CONTROL</small></span></a>
      <div className="admin-user"><span><ShieldCheck size={16}/> {user?.email}</span><button onClick={logout}><LogOut size={15}/> Sign out</button></div>
    </header>
    <section className="admin-content">
      <a className="account-back" href="/dashboard"><ArrowLeft size={16}/> Business workspace</a>
      <div className="admin-title"><div><span className="section-kicker">PLATFORM OPERATIONS</span><h1>Business approvals</h1><p>Review business registrations and control public menu publication.</p></div><div className="admin-icon"><ShieldCheck size={27}/></div></div>
      {error && <div className="dashboard-alert error">{error}</div>}
      {message && <div className="dashboard-alert">{message}</div>}
      {user?.isPlatformAdmin ? <>
        <div className="admin-filter">
          <label htmlFor="admin-status">Business status</label>
          <select id="admin-status" value={status} onChange={e=>setStatus(e.target.value as typeof status)}>
            <option value="pending">Pending review</option><option value="active">Active</option><option value="suspended">Suspended</option><option value="archived">Archived</option>
          </select>
          <span><Clock3 size={15}/> {businesses.length} businesses</span>
        </div>
        {businesses.length === 0 ? <div className="dashboard-empty"><Store size={26}/><b>No {status} businesses</b><span>New business registrations will appear here.</span></div> :
          <div className="admin-business-list">{businesses.map(business=><article className="admin-business-card" key={business.id}>
            <div className="admin-business-main"><div className="admin-business-mark"><Store size={20}/></div><div><h2>{business.name}</h2><a href={`/m/${business.slug}`}>/{business.slug}</a><p>{business.description || "No business description provided."}</p></div></div>
            <dl><div><dt>Owner</dt><dd>{business.owner_name} · {business.owner_email}</dd></div><div><dt>Phone</dt><dd>{business.phone || "Not provided"}</dd></div><div><dt>Address</dt><dd>{business.address || "Not provided"}</dd></div><div><dt>Submitted</dt><dd>{new Date(business.created_at).toLocaleString()}</dd></div></dl>
            <div className="admin-card-actions">
              {business.status !== "active" && <button disabled={busy===business.id} className="admin-approve" onClick={()=>changeStatus(business,"active")}><CheckCircle2 size={16}/> Approve & publish</button>}
              {business.status !== "suspended" && business.status !== "archived" && <button disabled={busy===business.id} className="admin-reject" onClick={()=>changeStatus(business,business.status==="pending"?"archived":"suspended")}><XCircle size={16}/> {business.status==="pending"?"Reject":"Suspend"}</button>}
              {business.status === "suspended" && <button disabled={busy===business.id} className="admin-approve" onClick={()=>changeStatus(business,"active")}><CheckCircle2 size={16}/> Reactivate</button>}
            </div>
          </article>)}</div>}
      </> : <div className="dashboard-alert error">Administrator permission is required. Contact the platform owner.</div>}
    </section>
  </main>;
}
