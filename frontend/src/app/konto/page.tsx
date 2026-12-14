"use client";
import Link from "next/link";
import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { api, dateTime, eur, statusLabel, type OrderView } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox } from "@/components/ui";

export default function Konto() {
  const { user } = useSession();
  const router = useRouter();
  const [orders, setOrders] = useState<OrderView[] | null>(null);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => {
    if (user === null) router.replace("/anmelden?next=/konto");
    if (user) api<OrderView[]>("/orders").then(setOrders).catch(setError);
  }, [user, router]);

  if (!user) return <p className="muted">Lädt …</p>;
  return (
    <>
      <h1>Hallo {user.vorname}</h1>
      <p className="lead">Ihre Aufträge und deren Status.</p>
      <ErrorBox error={error} />
      {orders && orders.length === 0 && <div className="card">Noch keine Aufträge. <Link href="/tarife">Tarife vergleichen</Link></div>}
      {orders && orders.length > 0 && (
        <div className="group">
          {orders.map((o) => (
            <div key={o.id} className="item" style={{ alignItems: "center" }}>
              <span>
                <strong style={{ color: "var(--text)" }}>{o.sparte === "STROM" ? "Strom" : "Gas"}</strong> · {o.plz} {o.ort}
                <br /><span className="small">angelegt {dateTime(o.createdAt)}</span>
              </span>
              <span>
                <span className={`badge ${o.status === "ANGENOMMEN" ? "ok" : o.status === "ABGELEHNT" ? "err" : o.status === "ENTWURF" ? "warn" : ""}`}>{statusLabel[o.status]}</span>
                <br /><span className="small muted">{o.abschlagEur ? `${eur(o.abschlagEur)}/Monat` : ""}</span>
                {o.status === "ENTWURF" && <><br /><Link className="small" href={`/bestellen?auftrag=${o.id}`}>Weiter bearbeiten</Link></>}
              </span>
            </div>
          ))}
        </div>
      )}
    </>
  );
}
