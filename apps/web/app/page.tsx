import { ArrowUpRight, BarChart3, ChefHat, ClipboardList, QrCode, ShieldCheck, Smartphone, Utensils } from "lucide-react";

const features = [
  { icon: QrCode, title: "Real QR menus", detail: "Give every business a QR code that opens its menu instantly." },
  { icon: Smartphone, title: "Mobile-first experience", detail: "Customers browse on their phones. No app download or account." },
  { icon: Utensils, title: "Simple menu control", detail: "Organize categories, products, prices and availability." },
  { icon: ShieldCheck, title: "Built for business privacy", detail: "Tenant-aware data architecture from the foundation." },
];

const sampleItems = [
  { name: "እንጀራ በጥብስ", detail: "Traditional Ethiopian breakfast", price: "ETB 180" },
  { name: "Macchiato", detail: "Freshly brewed Ethiopian coffee", price: "ETB 65" },
  { name: "Fresh Mango Juice", detail: "Made fresh to order", price: "ETB 120" },
];

export default function Home() {
  return (
    <main>
      <nav className="nav wrap">
        <a className="brand" href="#"><span className="brand-mark">أ</span><span>AMAL<small>HOPE FOR BUSINESS</small></span></a>
        <div className="nav-links"><a href="#features">Features</a><a href="#preview">Menu preview</a><a href="/qr">QR Studio</a><a className="nav-cta" href="/account">Business login <ArrowUpRight size={16}/></a></div>
      </nav>
      <section className="hero wrap">
        <div className="hero-copy">
          <div className="eyebrow"><span/> BUILT FOR JIMMA. READY FOR EVERYWHERE.</div>
          <h1>Your menu.<br/><em>One scan away.</em></h1>
          <p className="lead">A smarter digital presence for restaurants, cafés and hospitality businesses. Create your menu, share your QR code, and let customers explore.</p>
          <div className="hero-actions"><a className="primary" href="#start">Explore AMAL <ArrowUpRight size={17}/></a><a className="text-link" href="#preview">See menu preview</a></div>
          <div className="proof"><span><ShieldCheck size={16}/> No app required</span><span><Smartphone size={16}/> Made for mobile</span></div>
        </div>
        <div className="hero-visual">
          <div className="orb orb-one"/><div className="orb orb-two"/>
          <div className="phone">
            <div className="phone-top"><span>9:41</span><span>● ● ●</span></div>
            <div className="menu-cover"><span>JIMMA • ETHIOPIA</span><b> buna house</b><small>COFFEE · BREAKFAST · JUICE</small></div>
            <div className="menu-body"><div className="menu-title">Our menu <span>EN · አማ</span></div><div className="menu-tabs"><b>Popular</b><span>Breakfast</span><span>Drinks</span></div>{sampleItems.map((item)=><div className="food" key={item.name}><div className="food-thumb"><ChefHat size={20}/></div><div className="food-info"><b>{item.name}</b><small>{item.detail}</small><strong>{item.price}</strong></div></div>)}</div>
          </div>
          <div className="scan-card"><QrCode size={25}/><div><b>Scan. Browse. Enjoy.</b><small>Your menu is always open.</small></div></div>
        </div>
      </section>
      <section className="metrics wrap"><div><strong>01</strong><span>Scan to open</span></div><div><strong>02</strong><span>Browse the menu</span></div><div><strong>03</strong><span>Choose with confidence</span></div><div className="metric-note">ONE PLATFORM.<br/><b>INFINITE POSSIBILITIES.</b></div></section>
      <section className="features-section" id="features"><div className="wrap"><div className="section-kicker">THE AMAL FOUNDATION</div><h2>Everything customers need.<br/><em>Nothing they don't.</em></h2><div className="feature-grid">{features.map(({icon:Icon,title,detail},i)=><article className="feature" key={title}><div className="feature-icon"><Icon size={22}/></div><span className="feature-number">0{i+1}</span><h3>{title}</h3><p>{detail}</p></article>)}</div></div></section>
      <section className="preview-section wrap" id="preview"><div><div className="section-kicker">A BETTER FIRST IMPRESSION</div><h2>Your business,<br/><em>beautifully presented.</em></h2><p>Every business gets a clean, mobile-friendly menu page designed to make browsing simple and fast—even on slower connections.</p><ul><li>Clear categories and product details</li><li>Prices displayed in Ethiopian Birr</li><li>Available items shown to customers</li></ul></div><div className="preview-card"><div className="preview-head"><span>LIVE MENU PREVIEW</span><span className="live-dot">● SAMPLE</span></div><div className="preview-brand"><div className="round-logo">b.</div><div><b>Buna House</b><small>Jimma, Ethiopia</small></div></div>{sampleItems.map(item=><div className="preview-row" key={item.name}><div><b>{item.name}</b><small>{item.detail}</small></div><strong>{item.price}</strong></div>)}<div className="preview-foot"><QrCode size={19}/> amal.et/m/buna-house</div></div></section>
      <section className="start-section" id="start"><div className="wrap start-inner"><div><div className="section-kicker">START WITH AMAL</div><h2>Bring your menu<br/>into the <em>digital world.</em></h2><p>We are building the first release around the needs of Jimma's food and hospitality businesses.</p></div><div className="start-card"><BarChart3 size={26}/><h3>Digital Menu + QR</h3><p>The first AMAL product. Focused, practical and built to grow.</p><span>FOUNDATION RELEASE</span></div></div></section>
      <footer className="footer wrap"><a className="brand" href="#"><span className="brand-mark">أ</span><span>AMAL<small>ONE PLATFORM. INFINITE POSSIBILITIES.</small></span></a><span>© {new Date().getFullYear()} AMAL. Built with purpose in Jimma, Ethiopia.</span></footer>
    </main>
  );
}
