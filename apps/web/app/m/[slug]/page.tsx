import { notFound } from "next/navigation";
import type { Metadata } from "next";
import { MapPin, Phone, Utensils } from "lucide-react";

type Product = { id: string; name: string; description: string | null; priceMinor: number; imageUrl: string | null };
type Category = { id: string; name: string; products: Product[] };
type MenuResponse = { business: { name: string; description: string | null; logoUrl: string | null; coverUrl: string | null; phone: string | null; address: string | null; currency: string }; categories: Category[] };

async function getMenu(slug: string): Promise<MenuResponse | null> {
  const base = process.env.API_INTERNAL_URL ?? "http://localhost:4000";
  try {
    const response = await fetch(`${base}/v1/public/menus/${encodeURIComponent(slug)}`, { cache: "no-store" });
    if (response.status === 404) return null;
    if (!response.ok) throw new Error("Menu service unavailable");
    return await response.json() as MenuResponse;
  } catch {
    return null;
  }
}

export async function generateMetadata({ params }: { params: Promise<{ slug: string }> }): Promise<Metadata> {
  const { slug } = await params;
  const data = await getMenu(slug);
  if (!data) return { title: "Menu not found | AMAL", robots: { index: false, follow: false } };
  const title = `${data.business.name} | Digital Menu`;
  const description = data.business.description?.slice(0, 160) || `Explore the menu and prices at ${data.business.name}.`;
  const siteUrl = process.env.NEXT_PUBLIC_SITE_URL;
  const canonical = siteUrl ? `${siteUrl.replace(/\\/$/, "")}/m/${encodeURIComponent(slug)}` : undefined;
  return {
    title,
    description,
    alternates: canonical ? { canonical } : undefined,
    openGraph: {
      title, description, type: "website",
      url: canonical,
      images: data.business.coverUrl ? [{ url: data.business.coverUrl }] : undefined,
    },
    twitter: { card: data.business.coverUrl ? "summary_large_image" : "summary", title, description },
  };
}

export default async function PublicMenuPage({ params }: { params: Promise<{ slug: string }> }) {
  const { slug } = await params;
  const data = await getMenu(slug);
  if (!data) notFound();
  const { business, categories } = data;
  const money = (minor: number) => new Intl.NumberFormat("en-ET", { style: "currency", currency: business.currency || "ETB", maximumFractionDigits: 2 }).format(minor / 100);

  return <main className="public-menu">
    <header className="public-menu-cover" style={business.coverUrl ? { backgroundImage: `linear-gradient(90deg,#08261bdc,#08261b55),url("${business.coverUrl}")` } : undefined}>
      <div className="public-menu-top"><a href="/" className="public-menu-logo">AMAL</a><span> DIGITAL MENU</span></div>
      <div className="public-menu-heading">
        <div className="public-business-mark">{business.logoUrl ? <img src={business.logoUrl} alt="" /> : <Utensils size={25}/>}</div>
        <h1>{business.name}</h1>
        {business.description && <p>{business.description}</p>}
        {(business.address || business.phone) && <div className="public-business-meta">{business.address && <span><MapPin size={14}/>{business.address}</span>}{business.phone && <a href={`tel:${business.phone}`}><Phone size={14}/>{business.phone}</a>}</div>}
      </div>
    </header>
    <div className="public-menu-content">
      <div className="public-menu-intro"><span>OUR MENU</span><h2>Made fresh. Shared with care.</h2><p>Explore what we have prepared for you.</p></div>
      {categories.length === 0 ? <div className="public-empty">This menu is being prepared. Please check again soon.</div> : categories.map(category => <section className="public-category" key={category.id}>
        <h3>{category.name}</h3>
        <div className="public-products">{category.products.map(product => <article className="public-product" key={product.id}>
          {product.imageUrl ? <img src={product.imageUrl} alt="" loading="lazy"/> : <div className="public-product-placeholder"><Utensils size={20}/></div>}
          <div className="public-product-details"><h4>{product.name}</h4>{product.description && <p>{product.description}</p>}<strong>{money(product.priceMinor)}</strong></div>
        </article>)}</div>
      </section>)}
    </div>
    <footer className="public-menu-footer">Powered by <b>AMAL</b> · One platform. Infinite possibilities.</footer>
  </main>;
}
