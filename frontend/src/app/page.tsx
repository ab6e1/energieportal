import { TariffFinder } from "@/components/TariffFinder";

export default function Home() {
  return (
    <>
      <h1>Strom und Gas.<br />Einfach wechseln.</h1>
      <p className="lead">Tarife vergleichen, alle Vertragsdetails vorab einsehen und online abschließen. Gewerbekunden erhalten ein individuelles Angebot im persönlichen Beratungstermin.</p>
      <TariffFinder />
    </>
  );
}
