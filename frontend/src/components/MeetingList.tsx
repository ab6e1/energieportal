"use client";
import { useState } from "react";
import { api, dateTime, type Join, type Meeting } from "@/lib/api";
import { ErrorBox } from "@/components/ui";

export function MeetingList({ meetings, userId, onChange }: { meetings: Meeting[]; userId?: string; onChange: () => void }) {
  const [error, setError] = useState<unknown>(null);
  async function join(id: string) {
    setError(null);
    try { const j = await api<Join>(`/meetings/${id}/join`, { method: "POST" }); window.open(j.url, "_blank", "noopener,noreferrer"); }
    catch (e) { setError(e); }
  }
  async function cancel(id: string) {
    setError(null);
    try { await api(`/meetings/${id}/cancel`, { method: "POST" }); onChange(); } catch (e) { setError(e); }
  }
  if (meetings.length === 0) return <p className="muted">Keine anstehenden Termine.</p>;
  return (
    <div className="stack">
      <ErrorBox error={error} />
      {meetings.map((m) => (
        <div key={m.id} className="group">
          <div className="item"><span><strong>{m.titel}</strong><div className="small muted">{m.typ === "TEAMMEETING" ? "Teammeeting" : "Kundentermin"} · {m.teilnehmer.map((t) => t.name).join(", ")}</div></span>
            <span className="row">
              <span className="small">{dateTime(m.beginn)}</span>
              {m.status === "ABGESAGT" ? <span className="badge err">abgesagt</span> : <>
                <button className="btn small" onClick={() => join(m.id)}>Beitreten</button>
                {m.organisatorUserId === userId && <button className="btn small plain" onClick={() => cancel(m.id)}>Absagen</button>}
              </>}
            </span>
          </div>
        </div>
      ))}
    </div>
  );
}
