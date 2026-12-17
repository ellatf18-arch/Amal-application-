"use client";
import { useEffect, useMemo, useState } from "react";
import QRCode from "qrcode";
import { ArrowDownToLine, QrCode } from "lucide-react";

export default function QrGeneratorPage() {
  const [slug, setSlug] = useState("");
  const [origin, setOrigin] = useState("https://amal.et");
  useEffect(() => {
    const requestedSlug = new URLSearchParams(window.location.search).get("slug");
    if (requestedSlug) setSlug(requestedSlug.toLowerCase().replace(/[^a-z0-9-]/g, "").replace(/-+/g, "-").replace(/^-|-$/g, ""));
  }, []);
  const [size, setSize] = useState("1024");
  const cleanSlug = slug.trim().toLowerCase().replace(/[^a-z0-9-]/g, "").replace(/-+/g, "-").replace(/^-|-$/g, "");
  const menuUrl = useMemo(() => cleanSlug ? `${origin.replace(/\/$/, "")}/m/${cleanSlug}` : "", [cleanSlug, origin]);
  const [qrData, setQrData] = useState("");
  const [error, setError] = useState("");

  async function generate() {
    setError("");
    if (!cleanSlug) { setError("Enter a valid business menu slug."); return; }
    let parsedOrigin: URL;
    try { parsedOrigin = new URL(origin); }
    catch { setError("Enter a valid website domain, including https://."); return; }
    const localDevelopment = ["localhost", "127.0.0.1"].includes(parsedOrigin.hostname);
    if (!["https:", ...(localDevelopment ? ["http:"] : [])].includes(parsedOrigin.protocol) || parsedOrigin.username || parsedOrigin.password || parsedOrigin.pathname !== "/" || parsedOrigin.search || parsedOrigin.hash) {
      setError("Use a secure HTTPS website domain without a path, query or login details.");
      return;
    }
    try {
      const image = await QRCode.toDataURL(menuUrl, { width: Number(size), margin: 2, errorCorrectionLevel: "H", color: { dark: "#08261B", light: "#FFFFFF" } });
      setQrData(image);
    } catch { setError("QR generation failed. Please try again."); }
  }

  return <main className="qr-page"><a href="/" className="qr-back">← Back to AMAL</a><div className="qr-panel">
    <div className="qr-icon"><QrCode size={27}/></div><span className="section-kicker">AMAL QR STUDIO</span><h1>Create your menu QR code</h1><p>Generate a printable QR code that opens your business menu directly in a customer's browser.</p>
    <label>Business menu address</label><div className="qr-input-row"><span>{origin}/m/</span><input value={slug} onChange={e=>{setSlug(e.target.value);setQrData("");}} placeholder="your-business-name" /></div>
    <label>Website domain</label><input className="qr-full-input" value={origin} onChange={e=>{setOrigin(e.target.value);setQrData("");}} placeholder="https://amal.et"/>
    <label>Image quality</label><select className="qr-full-input" value={size} onChange={e=>setSize(e.target.value)}><option value="512">512 × 512 — Digital</option><option value="1024">1024 × 1024 — Print</option><option value="2048">2048 × 2048 — High quality print</option></select>
    <button className="qr-generate" onClick={generate}>Generate QR code <QrCode size={17}/></button>
    {error && <p className="qr-error">{error}</p>}
    {qrData && <div className="qr-result"><img src={qrData} alt="Generated QR code"/><b>Scan to open your menu</b><small>{menuUrl}</small><a className="qr-download" href={qrData} download={`amal-${cleanSlug}-qr.png`}><ArrowDownToLine size={17}/> Download PNG</a></div>}
    <div className="qr-note">Note: this tool creates a QR code for the address you enter. The menu page must exist and be published for customers to see it.</div>
  </div></main>;
}
