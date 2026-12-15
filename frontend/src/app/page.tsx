import Link from "next/link";
import { TariffFinder } from "@/components/TariffFinder";

export default function Home() {
  return (
    <>
      <h1>Strom und Gas.<br />Einfach wechseln.</h1>
      <p className="lead">Tarife vergleichen, alle Vertragsdetails vorab einsehen und online abschließen. Gewerbekunden erhalten ein individuelles Angebot im persönlichen Beratungstermin.</p>
      <p><Link className="btn secondary" href="/gewerbe">Angebot für Gewerbekunden anfragen</Link></p>
      <TariffFinder />
    </>
  );
}
