"use client";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { ArrowUpRight, ChefHat, CirclePlus, LogOut, Menu as MenuIcon, Pencil, Plus, QrCode, ShieldCheck, Store, Trash2, Utensils } from "lucide-react";

const API = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:4000";
type User = { id: string; email: string; displayName: string; isPlatformAdmin?: boolean };
type Business = { id: string; name: string; slug: string; status: string; currency: string; role: string; description?: string | null; phone?: string | null; address?: string | null; logo_url?: string | null; cover_url?: string | null };
type Category = { id: string; name: string; description: string | null; is_visible: boolean };
type Product = { id: string; category_id: string; name: string; description: string | null; price_minor: number; image_url: string | null; is_available: boolean };
type MenuData = { categories: Category[]; products: Product[] };

async function api(path: string, init: RequestInit = {}) {
  const response = await fetch(API + path, { ...init, credentials: "include", headers: { "Content-Type": "application/json", ...init.headers } });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.error ?? "Request failed");
  return data;
}

export default function DashboardPage() {
  const [user, setUser] = useState<User | null>(null);
  const [businesses, setBusinesses] = useState<Business[]>([]);
  const [selected, setSelected] = useState("");
  const [menu, setMenu] = useState<MenuData>({ categories: [], products: [] });
  const [businessName, setBusinessName] = useState("");
  const [profileName, setProfileName] = useState("");
  const [profileDescription, setProfileDescription] = useState("");
  const [profilePhone, setProfilePhone] = useState("");
  const [profileAddress, setProfileAddress] = useState("");
  const [profileLogoUrl, setProfileLogoUrl] = useState("");
  const [profileCoverUrl, setProfileCoverUrl] = useState("");
  const [slug, setSlug] = useState("");
  const [categoryName, setCategoryName] = useState("");
  const [productName, setProductName] = useState("");
  const [productPrice, setProductPrice] = useState("");
  const [productImageUrl, setProductImageUrl] = useState("");
  const [productCategory, setProductCategory] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  const loadBusinesses = useCallback(async () => {
    const result = await api("/v1/owner/businesses");
    setBusinesses(result.businesses);
    setSelected(current => current || result.businesses[0]?.id || "");
  }, []);

  const loadMenu = useCallback(async (businessId: string) => {
    if (!businessId) { setMenu({ categories: [], products: [] }); return; }
    const result = await api(`/v1/owner/businesses/${businessId}/menu`);
    setMenu(result);
    setProductCategory(current => current || result.categories[0]?.id || "");
  }, []);

  useEffect(() => {
    let alive = true;
    (async () => {
      try {
        const auth = await api("/v1/auth/me");
        if (!alive) return;
        setUser(auth.user);
        await loadBusinesses();
      } catch { window.location.replace("/account"); }
      finally { if (alive) setLoading(false); }
    })();
    return () => { alive = false; };
  }, [loadBusinesses]);

  useEffect(() => { if (selected) loadMenu(selected).catch(e=>setError(e.message)); }, [selected, loadMenu]);

  useEffect(() => {
    const business = businesses.find(item => item.id === selected);
    if (!business) return;
    setProfileName(business.name);
    setProfileDescription(business.description ?? "");
    setProfilePhone(business.phone ?? "");
    setProfileAddress(business.address ?? "");
    setProfileLogoUrl(business.logo_url ?? "");
    setProfileCoverUrl(business.cover_url ?? "");
  }, [selected, businesses]);

  async function createBusiness(event: React.FormEvent) {
    event.preventDefault(); setError(""); setMessage("");
    try {
      const result = await api("/v1/owner/businesses", { method: "POST", body: JSON.stringify({ name: businessName, slug }) });
      setBusinesses(old => [result.business, ...old]); setSelected(result.business.id);
      setBusinessName(""); setSlug(""); setMessage("Business registered. It is pending platform approval before its public menu can be published.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to register business"); }
  }


  async function saveBusinessProfile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (!selected) return;
    setError(""); setMessage("");
    try {
      const result = await api(`/v1/owner/businesses/${selected}`, {
        method: "PATCH",
        body: JSON.stringify({
          name: profileName, description: profileDescription || null,
          phone: profilePhone || null, address: profileAddress || null,
          logoUrl: profileLogoUrl || null, coverUrl: profileCoverUrl || null,
        }),
      });
      setBusinesses(old => old.map(item => item.id === selected ? { ...item, ...result.business } : item));
      setMessage("Business profile saved.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to save business profile"); }
  }

  async function addCategory(event: React.FormEvent) {
    event.preventDefault(); if (!selected) return;
    setError(""); setMessage("");
    try {
      await api(`/v1/owner/businesses/${selected}/categories`, { method: "POST", body: JSON.stringify({ name: categoryName }) });
      setCategoryName(""); await loadMenu(selected); setMessage("Menu category added.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to add category"); }
  }

  async function addProduct(event: React.FormEvent) {
    event.preventDefault(); if (!selected || !productCategory) return;
    const amount = Number(productPrice);
    if (!Number.isFinite(amount) || amount < 0) { setError("Enter a valid price."); return; }
    setError(""); setMessage("");
    try {
      await api(`/v1/owner/businesses/${selected}/products`, { method: "POST", body: JSON.stringify({ categoryId: productCategory, name: productName, priceMinor: Math.round(amount * 100), imageUrl: productImageUrl || undefined }) });
      setProductName(""); setProductPrice(""); setProductImageUrl(""); await loadMenu(selected); setMessage("Menu item added.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to add product"); }
  }

  async function toggleProduct(product: Product) {
    if (!selected) return;
    try {
      await api(`/v1/owner/businesses/${selected}/products/${product.id}`, { method: "PATCH", body: JSON.stringify({ isAvailable: !product.is_available }) });
      await loadMenu(selected);
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to update item"); }
  }


  async function editCategory(category: Category) {
    const name = window.prompt("Edit category name", category.name);
    if (name === null || !name.trim()) return;
    setError(""); setMessage("");
    try {
      await api(`/v1/owner/businesses/${selected}/categories/${category.id}`, {
        method: "PATCH", body: JSON.stringify({ name: name.trim() }),
      });
      await loadMenu(selected); setMessage("Category updated.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to update category"); }
  }


  async function toggleCategoryVisibility(category: Category) {
    setError(""); setMessage("");
    try {
      await api(`/v1/owner/businesses/${selected}/categories/${category.id}`, {
        method: "PATCH", body: JSON.stringify({ isVisible: !category.is_visible }),
      });
      await loadMenu(selected);
      setMessage(category.is_visible ? "Category hidden from the public menu." : "Category shown on the public menu.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to update category visibility"); }
  }

  async function deleteCategory(category: Category) {
    if (!window.confirm(`Delete "${category.name}" and all products inside it? This cannot be undone.`)) return;
    setError(""); setMessage("");
    try {
      await api(`/v1/owner/businesses/${selected}/categories/${category.id}`, { method: "DELETE" });
      await loadMenu(selected); setMessage("Category and its products deleted.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to delete category"); }
  }

  async function editProduct(product: Product) {
    const name = window.prompt("Edit item name", product.name);
    if (name === null || !name.trim()) return;
    const priceText = window.prompt("Price in ETB", (product.price_minor / 100).toFixed(2));
    if (priceText === null) return;
    const imageUrl = window.prompt("Product image URL (leave empty to remove)", product.image_url ?? "");
    if (imageUrl === null) return;
    const amount = Number(priceText);
    if (!Number.isFinite(amount) || amount < 0 || amount > 20_000_000) {
      setError("Enter a valid price between 0 and 20,000,000 ETB."); return;
    }
    setError(""); setMessage("");
    try {
      await api(`/v1/owner/businesses/${selected}/products/${product.id}`, {
        method: "PATCH", body: JSON.stringify({ name: name.trim(), priceMinor: Math.round(amount * 100), imageUrl: imageUrl.trim() || null }),
      });
      await loadMenu(selected); setMessage("Menu item updated.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to update item"); }
  }

  async function deleteProduct(product: Product) {
    if (!window.confirm(`Delete "${product.name}" from this menu?`)) return;
    setError(""); setMessage("");
    try {
      await api(`/v1/owner/businesses/${selected}/products/${product.id}`, { method: "DELETE" });
      await loadMenu(selected); setMessage("Menu item deleted.");
    } catch (e) { setError(e instanceof Error ? e.message : "Unable to delete item"); }
  }

  async function logout() {
    try { await api("/v1/auth/logout", { method: "POST", body: "{}" }); } finally { window.location.assign("/"); }
  }

  if (loading) return <main className="dashboard-loading">Loading your AMAL workspace…</main>;

  return <main className="dashboard-shell">
    <aside className="dashboard-sidebar"><a href="/" className="brand"><span className="brand-mark">أ</span><span>AMAL<small>BUSINESS WORKSPACE</small></span></a><div className="sidebar-label">WORKSPACE</div><a className="sidebar-link active" href="/dashboard"><Store size={17}/> My businesses</a><a className="sidebar-link" href="/qr"><QrCode size={17}/> QR Studio</a>{user?.isPlatformAdmin && <a className="sidebar-link" href="/admin"><ShieldCheck size={17}/> Platform admin</a>}<div className="sidebar-bottom"><div className="user-chip"><div className="user-avatar">{user?.displayName.slice(0,1).toUpperCase()}</div><div><b>{user?.displayName}</b><small>{user?.email}</small></div></div><button className="logout-button" onClick={logout}><LogOut size={16}/> Sign out</button></div></aside>
    <section className="dashboard-main">
      <header className="dashboard-header"><div><span className="section-kicker">BUSINESS MANAGEMENT</span><h1>Your workspace</h1><p>Manage your business profile and digital menu.</p></div><a className="dashboard-public-link" href="/">View AMAL website <ArrowUpRight size={15}/></a></header>
      {error && <div className="dashboard-alert error">{error}</div>}{message && <div className="dashboard-alert">{message}</div>}
      <section className="dashboard-panel">
        <div className="panel-heading"><div><span className="panel-kicker">01 / BUSINESS PROFILE</span><h2>Your businesses</h2></div><span className="panel-count">{businesses.length} registered</span></div>
        {businesses.length > 0 && <div className="business-select-row"><label htmlFor="business-select">Selected business</label><select id="business-select" value={selected} onChange={e=>setSelected(e.target.value)}>{businesses.map(b=><option key={b.id} value={b.id}>{b.name} · {b.status}</option>)}</select></div>}

        {selected && <form className="business-create-form profile-edit-form" onSubmit={saveBusinessProfile}>
          <h3><Store size={17}/> Edit selected business profile</h3>
          <div className="form-grid">
            <label>Business name<input required minLength={2} maxLength={160} value={profileName} onChange={e=>setProfileName(e.target.value)}/></label>
            <label>Phone number<input maxLength={40} value={profilePhone} onChange={e=>setProfilePhone(e.target.value)} placeholder="+251…"/></label>
            <label>Address<input maxLength={300} value={profileAddress} onChange={e=>setProfileAddress(e.target.value)} placeholder="Jimma, Ethiopia"/></label>
            <label>Short description<input maxLength={2000} value={profileDescription} onChange={e=>setProfileDescription(e.target.value)} placeholder="Tell customers about your business"/></label><label>Logo image URL<input type="url" maxLength={2048} value={profileLogoUrl} onChange={e=>setProfileLogoUrl(e.target.value)} placeholder="https://…"/></label><label>Cover image URL<input type="url" maxLength={2048} value={profileCoverUrl} onChange={e=>setProfileCoverUrl(e.target.value)} placeholder="https://…"/></label>
          </div>
          <button className="dark-action">Save business profile</button>
        </form>}
        <form className="business-create-form" onSubmit={createBusiness}><h3><CirclePlus size={17}/> Register a business</h3><div className="form-grid"><label>Business name<input required minLength={2} maxLength={160} value={businessName} onChange={e=>{setBusinessName(e.target.value);setSlug(e.target.value.toLowerCase().trim().replace(/[^a-z0-9]+/g,"-").replace(/^-|-$/g,""));}} placeholder="e.g. Buna House"/></label><label>Menu address<input required pattern="[a-z0-9]+(-[a-z0-9]+)*" value={slug} onChange={e=>setSlug(e.target.value.toLowerCase())} placeholder="buna-house"/><small>amal.et/m/{slug || "your-business"}</small></label></div><button className="dark-action"><Plus size={16}/> Register business</button></form>
      </section>
      {selected && <section className="dashboard-panel">
        <div className="panel-heading"><div><span className="panel-kicker">02 / DIGITAL MENU</span><h2>Menu editor</h2></div><div className="row-actions"><a className="qr-small-link" href={"/qr?slug=" + encodeURIComponent(businesses.find(item => item.id === selected)?.slug ?? "")}><QrCode size={16}/> Create QR</a>{businesses.find(item => item.id === selected)?.status === "active" && <a className="qr-small-link" href={"/m/" + encodeURIComponent(businesses.find(item => item.id === selected)!.slug)} target="_blank" rel="noreferrer"><ArrowUpRight size={16}/> View live menu</a>}</div></div>
        <div className="menu-editor-grid"><form className="editor-form" onSubmit={addCategory}><h3><MenuIcon size={17}/> Add category</h3><label>Category name<input required maxLength={100} value={categoryName} onChange={e=>setCategoryName(e.target.value)} placeholder="Breakfast, Drinks…"/></label><button className="dark-action"><Plus size={15}/> Add category</button></form>
        <form className="editor-form" onSubmit={addProduct}><h3><ChefHat size={17}/> Add menu item</h3><label>Item name<input required maxLength={160} value={productName} onChange={e=>setProductName(e.target.value)} placeholder="e.g. Macchiato"/></label><label>Category<select required value={productCategory} onChange={e=>setProductCategory(e.target.value)}><option value="">Choose category</option>{menu.categories.map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</select></label><label>Price (ETB)<input required type="number" min="0" step="0.01" value={productPrice} onChange={e=>setProductPrice(e.target.value)} placeholder="65.00"/></label><label>Product image URL<input type="url" maxLength={2048} value={productImageUrl} onChange={e=>setProductImageUrl(e.target.value)} placeholder="https://…"/></label><button className="dark-action" disabled={!menu.categories.length}><Plus size={15}/> Add item</button></form></div>
        <div className="menu-list-heading"><h3>Menu items</h3><span>{menu.products.length} items · {menu.categories.length} categories</span></div>
        {menu.categories.length === 0 && <div className="dashboard-empty"><Utensils size={25}/><b>Your menu is empty</b><span>Create a category, then add your first item.</span></div>}
        {menu.categories.map(category=><div className="menu-category-list" key={category.id}><div className="category-heading"><h4>{category.name}</h4><div className="row-actions"><button className={category.is_visible ? "availability on" : "availability off"} onClick={()=>toggleCategoryVisibility(category)}>{category.is_visible ? "Visible" : "Hidden"}</button><button className="icon-action" aria-label={"Edit " + category.name} onClick={()=>editCategory(category)}><Pencil size={13}/></button><button className="icon-action danger" aria-label={"Delete " + category.name} onClick={()=>deleteCategory(category)}><Trash2 size={13}/></button></div></div>{menu.products.filter(p=>p.category_id===category.id).map(product=><div className="owner-product-row" key={product.id}><div><b>{product.name}</b><small>{(product.price_minor/100).toLocaleString("en-ET",{style:"currency",currency:"ETB"})}</small></div><div className="row-actions"><button className="icon-action" aria-label={"Edit " + product.name} onClick={()=>editProduct(product)}><Pencil size={13}/></button><button className="icon-action danger" aria-label={"Delete " + product.name} onClick={()=>deleteProduct(product)}><Trash2 size={13}/></button><button className={product.is_available ? "availability on" : "availability off"} onClick={()=>toggleProduct(product)}>{product.is_available ? "Available" : "Unavailable"}</button></div></div>)}</div>)}
      </section>}
      <footer className="dashboard-footer">AMAL · Digital Menu + QR · Jimma, Ethiopia</footer>
    </section>
  </main>;
}
