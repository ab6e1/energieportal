"use client";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useSession } from "@/lib/session";

export function Nav() {
  const { user, logout } = useSession();
  const path = usePathname();
  const router = useRouter();
  const has = (...r: string[]) => !!user && user.roles.some((x) => r.includes(x));
  const link = (href: string, label: string) => (
    <Link href={href} className={path === href || path.startsWith(href + "/") ? "active" : ""}>{label}</Link>
  );
  return (
    <nav className="nav" aria-label="Hauptnavigation">
      <div className="nav-inner">
        <Link href="/" className="brand"><span className="brand-mark" aria-hidden />Energieportal</Link>
        {link("/tarife", "Tarife")}
        {user && link("/konto", "Meine Aufträge")}
        {has("BACKOFFICE", "ADMIN") && link("/backoffice", "Back-Office")}
        {has("ADMIN") && link("/admin/tarife", "Tarifpflege")}
        {user === null && link("/anmelden", "Anmelden")}
        {user && (
          <button className="btn plain small" onClick={async () => { await logout(); router.push("/"); }}>
            Abmelden
          </button>
        )}
      </div>
    </nav>
  );
}
