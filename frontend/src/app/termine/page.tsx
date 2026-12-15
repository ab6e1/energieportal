"use client";
import { useCallback, useEffect, useState } from "react";
import { api, type Meeting } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox } from "@/components/ui";
import { MeetingForm } from "@/components/MeetingForm";
import { MeetingList } from "@/components/MeetingList";

export default function Termine() {
  const { user } = useSession();
  const [list, setList] = useState<Meeting[] | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [neu, setNeu] = useState(false);
  const load = useCallback(() => api<Meeting[]>("/meetings").then(setList).catch(setError), []);
  useEffect(() => { void load(); }, [load]);
  return (
    <>
      <h1>Termine</h1>
      <p className="lead">Videobesprechungen über den eigenen Jitsi-Server. Der Raum öffnet 15 Minuten vor Beginn; Zutritt nur mit persönlichem, signiertem Link.</p>
      <ErrorBox error={error} />
      <div className="grid-2">
        <section className="card stack">
          <h3>Anstehend</h3>
          {list && <MeetingList meetings={list} userId={user?.id} onChange={load} />}
        </section>
        {user?.staff && (
          <section className="card stack">
            <div className="row" style={{ justifyContent: "space-between" }}>
              <h3 style={{ margin: 0 }}>Neuer Termin</h3>
              {!neu && <button className="btn small secondary" onClick={() => setNeu(true)}>Planen</button>}
            </div>
            {neu && <MeetingForm onCreated={() => { setNeu(false); void load(); }} />}
          </section>
        )}
      </div>
    </>
  );
}
