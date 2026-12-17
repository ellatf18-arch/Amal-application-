"use client";

export default function MenuError({ reset }: { error: Error; reset: () => void }) {
  return <main className="public-menu">
    <div className="public-menu-content">
      <h1>Menu temporarily unavailable</h1>
      <p>We couldn't load this menu right now. Please try again.</p>
      <button type="button" onClick={reset}>Try again</button>
    </div>
  </main>;
}
