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
    <Link href={href} className={path === href ? "active" : ""}>{label}</Link>
  );
  return (
    <nav className="nav" aria-label="Hauptnavigation">
      <div className="nav-inner">
        <Link href="/" className="brand"><span className="brand-mark" aria-hidden />Energieportal</Link>
        {!user?.staff && link("/tarife", "Tarife")}
        {!user?.staff && link("/gewerbe", "Gewerbe")}
        {has("VERTRIEB", "ADMIN") && link("/vertrieb", "Anfragen")}
        {has("VERTRIEB", "ADMIN") && link("/vertrieb/auftraege", "Aufträge")}
        {user?.staff && link("/termine", "Termine")}
        {has("VERTRIEB", "ADMIN") && link("/provisionen", "Provisionen")}
        {user && !user.staff && link("/konto", "Mein Konto")}
        {has("BACKOFFICE", "ADMIN") && link("/backoffice", "Übergaben")}
        {has("BACKOFFICE", "ADMIN") && link("/backoffice/erklaerungen", "Erklärungen")}
        {has("BACKOFFICE", "ADMIN") && link("/backoffice/nachrichten", "Nachrichten")}
        {has("ADMIN") && link("/admin/tarife", "Tarife pflegen")}
        {has("ADMIN") && link("/admin/benutzer", "Benutzer")}
        {has("ADMIN") && link("/admin/provisionen", "Regeln")}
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
