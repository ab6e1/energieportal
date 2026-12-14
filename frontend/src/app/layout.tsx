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
            <a href="#">Impressum</a><a href="#">Datenschutz</a><a href="#">Barrierefreiheit</a>
            <span>Vermittlung von Energielieferverträgen. Vertragspartner ist der jeweils genannte Lieferant.</span>
          </footer>
        </SessionProvider>
      </body>
    </html>
  );
}
