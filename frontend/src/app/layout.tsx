import type { Metadata } from "next";
import "./globals.css";
import { SessionProvider } from "@/lib/session";
import { Nav } from "@/components/Nav";

export const metadata: Metadata = {
  title: "Energieportal – Strom und Gas vergleichen und wechseln",
  description: "Tarife für Strom und Gas vergleichen, online abschließen und Verträge verwalten.",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="de">
      <body>
        <a className="skip" href="#inhalt">Zum Inhalt springen</a>
        <SessionProvider>
          <Nav />
          <main id="inhalt">{children}</main>
          <footer>
            <div className="row" style={{ marginBottom: 16 }}>
              <a className="btn secondary small" href="/kuendigen">Verträge hier kündigen</a>
              <a className="btn secondary small" href="/widerrufen">Vertrag widerrufen</a>
            </div>
            <a href="/impressum">Impressum</a><a href="/datenschutz">Datenschutz</a><a href="/barrierefreiheit">Barrierefreiheit</a>
            <span>Vermittlung von Energielieferverträgen. Vertragspartner ist der jeweils genannte Lieferant.</span>
          </footer>
        </SessionProvider>
      </body>
    </html>
  );
}
