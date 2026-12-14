package de.energieportal.catalog;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Entity
@Table(name = "tariff", schema = "catalog")
public class Tariff {
    @Id private UUID id;
    @Column(name = "tarif_key", nullable = false) private UUID tarifKey;
    @Column(nullable = false) private int version;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private TariffStatus status;
    @Column(name = "distribution_id", nullable = false) private UUID distributionId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Kundengruppe kundengruppe;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Sparte sparte;
    private String tarifname;
    @Column(name = "lieferant_name") private String lieferantName;
    @Column(name = "lieferant_anschrift") private String lieferantAnschrift;
    @Column(name = "lieferant_registergericht") private String lieferantRegistergericht;
    @Column(name = "lieferant_register_nr") private String lieferantRegisterNr;
    @Column(name = "lieferant_kontakt") private String lieferantKontakt;
    @Column(name = "arbeitspreis_ct_kwh") private BigDecimal arbeitspreisCtKwh;
    @Column(name = "grundpreis_eur_monat") private BigDecimal grundpreisEurMonat;
    @Column(name = "laufzeit_monate") private Integer laufzeitMonate;
    private String verlaengerung;
    private String kuendigungsfrist;
    private String preisgarantie;
    private String preisanpassung;
    private String bonus;
    private String zahlungsweisen;
    private String haftung;
    private String schlichtungsstelle;
    @Column(name = "wechsel_hinweis") private String wechselHinweis;
    @Column(name = "neueinzug_erlaubt") private boolean neueinzugErlaubt;
    @Column(name = "plz_praefixe") private String plzPraefixe;
    @Column(name = "agb_version") private String agbVersion;
    @Column(name = "gueltig_ab") private LocalDate gueltigAb;
    @Column(name = "gueltig_bis") private LocalDate gueltigBis;
    @Column(name = "erstellt_von", nullable = false) private UUID erstelltVon;
    @Column(name = "freigegeben_von") private UUID freigegebenVon;
    @Column(name = "freigegeben_am") private Instant freigegebenAm;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected Tariff() {}

    static Tariff draft(UUID tarifKey, int version, TariffData d, UUID erstelltVon) {
        Tariff t = new Tariff();
        t.id = UUID.randomUUID();
        t.tarifKey = tarifKey;
        t.version = version;
        t.status = TariffStatus.ENTWURF;
        t.erstelltVon = erstelltVon;
        t.createdAt = Instant.now();
        t.apply(d);
        return t;
    }

    void apply(TariffData d) {
        if (status != TariffStatus.ENTWURF) throw new IllegalStateException("Nur Entwürfe sind änderbar.");
        if (d.distributionId() == null || d.kundengruppe() == null || d.sparte() == null)
            throw new IllegalArgumentException("Distribution, Kundengruppe und Sparte sind erforderlich.");
        distributionId = d.distributionId();
        kundengruppe = d.kundengruppe();
        sparte = d.sparte();
        tarifname = d.tarifname();
        lieferantName = d.lieferantName();
        lieferantAnschrift = d.lieferantAnschrift();
        lieferantRegistergericht = d.lieferantRegistergericht();
        lieferantRegisterNr = d.lieferantRegisterNr();
        lieferantKontakt = d.lieferantKontakt();
        arbeitspreisCtKwh = d.arbeitspreisCtKwh();
        grundpreisEurMonat = d.grundpreisEurMonat();
        laufzeitMonate = d.laufzeitMonate();
        verlaengerung = d.verlaengerung();
        kuendigungsfrist = d.kuendigungsfrist();
        preisgarantie = d.preisgarantie();
        preisanpassung = d.preisanpassung();
        bonus = d.bonus();
        zahlungsweisen = d.zahlungsweisen();
        haftung = d.haftung();
        schlichtungsstelle = d.schlichtungsstelle();
        wechselHinweis = d.wechselHinweis();
        neueinzugErlaubt = Boolean.TRUE.equals(d.neueinzugErlaubt());
        plzPraefixe = d.plzPraefixe();
        agbVersion = d.agbVersion();
        gueltigAb = d.gueltigAb();
        gueltigBis = d.gueltigBis();
    }

    TariffData toData() {
        return new TariffData(distributionId, kundengruppe, sparte, tarifname, lieferantName, lieferantAnschrift,
                lieferantRegistergericht, lieferantRegisterNr, lieferantKontakt, arbeitspreisCtKwh, grundpreisEurMonat,
                laufzeitMonate, verlaengerung, kuendigungsfrist, preisgarantie, preisanpassung, bonus, zahlungsweisen,
                haftung, schlichtungsstelle, wechselHinweis, neueinzugErlaubt, plzPraefixe, agbVersion, gueltigAb, gueltigBis);
    }

    /**
     * R1: Pflichtangaben nach § 41 Abs. 1 EnWG. Ein Tarif mit fehlenden Angaben ist nicht freigebbar und nicht buchbar.
     * Liefert die Liste der fehlenden Felder (leer = vollständig).
     */
    public List<String> missingMandatoryFields() {
        List<String> m = new ArrayList<>();
        req(m, tarifname, "Tarifname");
        req(m, lieferantName, "Lieferant: Name");
        req(m, lieferantAnschrift, "Lieferant: Anschrift");
        req(m, lieferantRegistergericht, "Lieferant: Registergericht");
        req(m, lieferantRegisterNr, "Lieferant: Registernummer");
        req(m, lieferantKontakt, "Lieferant: Kontaktdaten (Telefon, E-Mail)");
        if (arbeitspreisCtKwh == null || arbeitspreisCtKwh.signum() <= 0) m.add("Arbeitspreis");
        if (grundpreisEurMonat == null || grundpreisEurMonat.signum() < 0) m.add("Grundpreis");
        if (laufzeitMonate == null || laufzeitMonate < 0) m.add("Vertragslaufzeit");
        req(m, verlaengerung, "Bedingungen der Verlängerung");
        req(m, kuendigungsfrist, "Kündigungsfrist und -bedingungen");
        req(m, preisgarantie, "Preisgarantie (oder 'keine')");
        req(m, preisanpassung, "Preisanpassung");
        req(m, zahlungsweisen, "Zahlungsweisen");
        req(m, haftung, "Haftungs- und Entschädigungsregelungen");
        req(m, schlichtungsstelle, "Schlichtungsstelle / Verbraucherservice BNetzA");
        req(m, wechselHinweis, "Hinweis auf unentgeltlichen, zügigen Lieferantenwechsel");
        req(m, agbVersion, "AGB-Version");
        if (gueltigAb == null) m.add("Gültig ab");
        if (zahlungsweisen != null && Arrays.stream(zahlungsweisen.split(",")).filter(s -> !s.isBlank()).count() < 2)
            m.add("Mindestens zwei Zahlungsweisen (§ 41 Abs. 2 EnWG)");
        return m;
    }

    private static void req(List<String> m, String v, String label) {
        if (v == null || v.isBlank()) m.add(label);
    }

    void release(UUID approver) {
        if (status != TariffStatus.ENTWURF) throw new IllegalStateException("Nur Entwürfe können freigegeben werden.");
        status = TariffStatus.FREIGEGEBEN;
        freigegebenVon = approver;
        freigegebenAm = Instant.now();
    }

    void archive() { status = TariffStatus.ARCHIVIERT; }

    public boolean isBookableAt(LocalDate day) {
        return status == TariffStatus.FREIGEGEBEN
                && missingMandatoryFields().isEmpty()
                && gueltigAb != null && !day.isBefore(gueltigAb)
                && (gueltigBis == null || !day.isAfter(gueltigBis));
    }

    public boolean servesPlz(String plz) {
        if (plzPraefixe == null || plzPraefixe.isBlank()) return true;
        if (plz == null) return false;
        return Arrays.stream(plzPraefixe.split(",")).map(String::trim).filter(s -> !s.isEmpty()).anyMatch(plz::startsWith);
    }

    public UUID getId() { return id; }
    public UUID getTarifKey() { return tarifKey; }
    public int getVersion() { return version; }
    public TariffStatus getStatus() { return status; }
    public UUID getDistributionId() { return distributionId; }
    public Kundengruppe getKundengruppe() { return kundengruppe; }
    public Sparte getSparte() { return sparte; }
    public String getTarifname() { return tarifname; }
    public String getLieferantName() { return lieferantName; }
    public String getLieferantAnschrift() { return lieferantAnschrift; }
    public String getLieferantRegistergericht() { return lieferantRegistergericht; }
    public String getLieferantRegisterNr() { return lieferantRegisterNr; }
    public String getLieferantKontakt() { return lieferantKontakt; }
    public BigDecimal getArbeitspreisCtKwh() { return arbeitspreisCtKwh; }
    public BigDecimal getGrundpreisEurMonat() { return grundpreisEurMonat; }
    public Integer getLaufzeitMonate() { return laufzeitMonate; }
    public String getVerlaengerung() { return verlaengerung; }
    public String getKuendigungsfrist() { return kuendigungsfrist; }
    public String getPreisgarantie() { return preisgarantie; }
    public String getPreisanpassung() { return preisanpassung; }
    public String getBonus() { return bonus; }
    public String getZahlungsweisen() { return zahlungsweisen; }
    public String getHaftung() { return haftung; }
    public String getSchlichtungsstelle() { return schlichtungsstelle; }
    public String getWechselHinweis() { return wechselHinweis; }
    public boolean isNeueinzugErlaubt() { return neueinzugErlaubt; }
    public String getPlzPraefixe() { return plzPraefixe; }
    public String getAgbVersion() { return agbVersion; }
    public LocalDate getGueltigAb() { return gueltigAb; }
    public LocalDate getGueltigBis() { return gueltigBis; }
    public UUID getErstelltVon() { return erstelltVon; }
    public UUID getFreigegebenVon() { return freigegebenVon; }
    public Instant getFreigegebenAm() { return freigegebenAm; }
}
