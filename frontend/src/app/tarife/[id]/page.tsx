"use client";
import Link from "next/link";
import { Suspense, use, useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { api, type TariffView } from "@/lib/api";
import { TariffDetails } from "@/components/TariffDetails";
import { ErrorBox } from "@/components/ui";

export default function TariffPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  return <Suspense><TariffInner id={id} /></Suspense>;
}

function TariffInner({ id }: { id: string }) {
  const kwh = useSearchParams().get("kwh");
  const [t, setT] = useState<TariffView | null>(null);
  const [error, setError] = useState<unknown>(null);
  useEffect(() => {
    api<TariffView>(`/tariffs/${id}${kwh ? `?verbrauchKwh=${kwh}` : ""}`).then(setT).catch(setError);
  }, [id, kwh]);
  if (error) return <ErrorBox error={error} />;
  if (!t) return <p className="muted">Lädt …</p>;
  return (
    <>
      <h1>{t.tarifname}</h1>
      <p className="lead">{t.lieferantName}</p>
      <TariffDetails t={t} />
      <div className="row" style={{ marginTop: 28 }}>
        <Link className="btn" href={`/bestellen?tarif=${t.id}&kwh=${kwh ?? ""}`}>Diesen Tarif wählen</Link>
        <Link className="btn plain" href="/tarife">Zurück zum Vergleich</Link>
      </div>
    </>
  );
}
