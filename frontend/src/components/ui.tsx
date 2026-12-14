"use client";
import { useState, type InputHTMLAttributes, type ReactNode } from "react";
import { ApiError } from "@/lib/api";

export function Field({ label, hint, ...props }: { label: string; hint?: string } & InputHTMLAttributes<HTMLInputElement>) {
  return (
    <label className="field">
      <span>{label}{props.required && <span aria-hidden> *</span>}</span>
      <input {...props} />
      {hint && <span className="hint">{hint}</span>}
    </label>
  );
}

export function Select({ label, value, onChange, options, required }: {
  label: string; value: string | undefined; onChange: (v: string) => void; options: [string, string][]; required?: boolean;
}) {
  return (
    <label className="field">
      <span>{label}{required && <span aria-hidden> *</span>}</span>
      <select value={value ?? ""} onChange={(e) => onChange(e.target.value)} required={required}>
        <option value="">Bitte wählen</option>
        {options.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
      </select>
    </label>
  );
}

export function Segmented<T extends string>({ value, onChange, options, label }: {
  value: T; onChange: (v: T) => void; options: [T, string][]; label: string;
}) {
  return (
    <div className="segmented" role="group" aria-label={label}>
      {options.map(([v, l]) => (
        <button key={v} type="button" aria-pressed={value === v} onClick={() => onChange(v)}>{l}</button>
      ))}
    </div>
  );
}

export function ErrorBox({ error }: { error: unknown }) {
  if (!error) return null;
  const e = error instanceof ApiError ? error : null;
  return (
    <div className="alert err" role="alert" aria-live="assertive">
      <strong>{e ? e.message : String(error)}</strong>
      {e && e.errors.length > 0 && <ul>{e.errors.map((x) => <li key={x}>{x}</li>)}</ul>}
    </div>
  );
}

export function Item({ k, children }: { k: string; children: ReactNode }) {
  return <div className="item"><span>{k}</span><span>{children}</span></div>;
}

export function CopyButton({ value }: { value: string }) {
  const [done, setDone] = useState(false);
  return (
    <button type="button" className="btn small secondary" disabled={!value}
      aria-label="In Zwischenablage kopieren"
      onClick={async () => { await navigator.clipboard.writeText(value); setDone(true); setTimeout(() => setDone(false), 1200); }}>
      {done ? "Kopiert" : "Kopieren"}
    </button>
  );
}
