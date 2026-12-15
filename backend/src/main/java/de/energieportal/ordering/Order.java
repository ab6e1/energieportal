package de.energieportal.ordering;

import de.energieportal.ordering.Enums.*;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "auftrag", schema = "ordering")
public class Order {
    @Id private UUID id;
    @Column(name = "kunde_user_id", nullable = false) private UUID kundeUserId;
    @Column(name = "erfasst_von_user_id", nullable = false) private UUID erfasstVonUserId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private OrderStatus status;
    @Column(name = "tariff_id", nullable = false) private UUID tariffId;
    @Column(name = "tariff_version", nullable = false) private int tariffVersion;
    @Column(name = "distribution_id", nullable = false) private UUID distributionId;
    @Column(nullable = false) private String sparte;
    @Column(name = "jahresverbrauch_kwh", nullable = false) private int jahresverbrauchKwh;
    @Column(name = "jahreskosten_eur") private BigDecimal jahreskostenEur;
    @Column(name = "abschlag_eur") private BigDecimal abschlagEur;

    private String anrede, titel, vorname, nachname, firma;
    private LocalDate geburtsdatum;
    private String land, plz, ort, strasse, hausnummer;
    @Column(name = "telefon_festnetz") private String telefonFestnetz;
    @Column(name = "telefon_mobil") private String telefonMobil;
    private String fax, email;

    @Enumerated(EnumType.STRING) private Zahlungsart zahlungsart;
    private String kontoinhaber;
    @Convert(converter = IbanCryptoConverter.class) @Column(name = "iban_enc") private String iban;
    private String bic;
    @Column(name = "rechnungsadresse_abweichend") private String rechnungsadresseAbweichend;

    @Enumerated(EnumType.STRING) private Wechselart wechselart;
    private LocalDate wunschtermin;
    private String zaehlernummer;
    @Column(name = "malo_id") private String maloId;
    @Column(name = "melo_id") private String meloId;
    private String messstellenbetreiber, vorversorger;
    @Column(name = "vorversorger_kundennr") private String vorversorgerKundennr;
    @Column(name = "altvertrag_gekuendigt_zum") private LocalDate altvertragGekuendigtZum;

    @Column(name = "rechnung_per_post") private boolean rechnungPerPost;
    @Enumerated(EnumType.STRING) private Signaturweg signaturweg;
    @Column(name = "unterschrift_name") private String unterschriftName;
    @Column(name = "unterschrift_am") private Instant unterschriftAm;
    @Column(name = "eingereicht_ip") private String eingereichtIp;
    @Column(name = "idempotency_key") private String idempotencyKey;
    @Column(name = "portal_auftragsnummer") private String portalAuftragsnummer;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "eingereicht_am") private Instant eingereichtAm;
    @Column(name = "vertragskennung") private String vertragskennung;
    @Column(name = "entschieden_am") private Instant entschiedenAm;
    @Column(name = "unterschrift_dokument_id") private UUID unterschriftDokumentId;

    protected Order() {}

    static Order draft(UUID kunde, UUID erfasstVon) {
        Order o = new Order();
        o.id = UUID.randomUUID();
        o.kundeUserId = kunde;
        o.erfasstVonUserId = erfasstVon;
        o.status = OrderStatus.ENTWURF;
        o.createdAt = o.updatedAt = Instant.now();
        return o;
    }

    void apply(OrderData d, UUID tariffId, int tariffVersion, UUID distributionId, String sparte) {
        requireStatus(OrderStatus.ENTWURF);
        this.tariffId = tariffId;
        this.tariffVersion = tariffVersion;
        this.distributionId = distributionId;
        this.sparte = sparte;
        this.jahresverbrauchKwh = d.jahresverbrauchKwh() == null ? 0 : d.jahresverbrauchKwh();
        anrede = d.anrede(); titel = d.titel(); vorname = trim(d.vorname()); nachname = trim(d.nachname());
        firma = d.firma(); geburtsdatum = d.geburtsdatum();
        land = d.land() == null ? "DE" : d.land(); plz = trim(d.plz()); ort = trim(d.ort());
        strasse = trim(d.strasse()); hausnummer = trim(d.hausnummer());
        telefonFestnetz = d.telefonFestnetz(); telefonMobil = d.telefonMobil(); fax = d.fax(); email = trim(d.email());
        zahlungsart = d.zahlungsart(); kontoinhaber = d.kontoinhaber();
        iban = Validators.normalizeIban(d.iban());
        bic = d.bic(); rechnungsadresseAbweichend = d.rechnungsadresseAbweichend();
        wechselart = d.wechselart(); wunschtermin = d.wunschtermin(); zaehlernummer = trim(d.zaehlernummer());
        maloId = trim(d.maloId()); meloId = trim(d.meloId()); messstellenbetreiber = d.messstellenbetreiber();
        vorversorger = d.vorversorger(); vorversorgerKundennr = d.vorversorgerKundennr();
        altvertragGekuendigtZum = d.altvertragGekuendigtZum();
        rechnungPerPost = Boolean.TRUE.equals(d.rechnungPerPost());
        updatedAt = Instant.now();
    }

    void submit(String unterschriftName, String ip, String idempotencyKey, BigDecimal jahreskosten, BigDecimal abschlag,
                String vertragskennung) {
        requireStatus(OrderStatus.ENTWURF);
        this.vertragskennung = vertragskennung;
        this.status = OrderStatus.EINGEREICHT;
        this.signaturweg = Signaturweg.ONLINE_CHECKOUT;
        this.unterschriftName = unterschriftName;
        this.unterschriftAm = Instant.now();
        this.eingereichtAm = this.unterschriftAm;
        this.eingereichtIp = ip;
        this.idempotencyKey = idempotencyKey;
        this.jahreskostenEur = jahreskosten;
        this.abschlagEur = abschlag;
        this.updatedAt = Instant.now();
    }

    /** Offline-Abschluss: vom Kunden auf Papier unterschrieben, vom Vertrieb mit Scan erfasst (Textform/Schriftform). */
    void submitOffline(String unterschriftName, Instant unterschriebenAm, UUID dokumentId, BigDecimal jahreskosten,
                       BigDecimal abschlag, String vertragskennung, String idempotencyKey) {
        requireStatus(OrderStatus.ENTWURF);
        this.vertragskennung = vertragskennung;
        this.status = OrderStatus.EINGEREICHT;
        this.signaturweg = Signaturweg.OFFLINE;
        this.unterschriftName = unterschriftName;
        this.unterschriftAm = unterschriebenAm;
        this.eingereichtAm = Instant.now();
        this.unterschriftDokumentId = dokumentId;
        this.idempotencyKey = idempotencyKey;
        this.jahreskostenEur = jahreskosten;
        this.abschlagEur = abschlag;
        this.updatedAt = Instant.now();
    }

    void markHandedOver(String portalNr) {
        requireStatus(OrderStatus.EINGEREICHT);
        this.portalAuftragsnummer = portalNr;
        this.status = OrderStatus.UEBERGEBEN;
        this.updatedAt = Instant.now();
    }

    void decide(OrderStatus decision) {
        if (decision != OrderStatus.ANGENOMMEN && decision != OrderStatus.ABGELEHNT)
            throw new IllegalArgumentException("Nur ANGENOMMEN oder ABGELEHNT erlaubt.");
        requireStatus(OrderStatus.UEBERGEBEN);
        this.status = decision;
        this.entschiedenAm = Instant.now();
        this.updatedAt = Instant.now();
    }

    /** Widerruf oder Kündigung nach Bearbeitung durch das Back-Office übernehmen. */
    void close(OrderStatus to) {
        if (to != OrderStatus.WIDERRUFEN && to != OrderStatus.GEKUENDIGT) throw new IllegalArgumentException("Ungültiger Zielstatus.");
        if (status != OrderStatus.EINGEREICHT && status != OrderStatus.UEBERGEBEN && status != OrderStatus.ANGENOMMEN)
            throw new IllegalStateException("Auftrag im Status " + status + " kann nicht beendet werden.");
        if (to == OrderStatus.GEKUENDIGT && status != OrderStatus.ANGENOMMEN)
            throw new IllegalStateException("Kündigen lässt sich nur ein angenommener Vertrag; vorher gilt der Widerruf.");
        this.status = to;
        this.updatedAt = Instant.now();
    }

    /**
     * Ende der Widerrufsfrist (14 Tage, § 355 Abs. 2 BGB). Fristbeginn ist der Vertragsschluss; solange die
     * Annahme des Lieferanten aussteht, rechnen wir verbraucherfreundlich ab Annahme bzw. lassen den Widerruf offen.
     */
    public Instant widerrufBis() {
        if (status == OrderStatus.ENTWURF || eingereichtAm == null) return null;
        Instant start = entschiedenAm != null ? entschiedenAm : Instant.now();
        return start.plus(java.time.Duration.ofDays(14)).truncatedTo(java.time.temporal.ChronoUnit.DAYS).plus(java.time.Duration.ofDays(1)).minusSeconds(1);
    }

    public boolean isRevocable() {
        boolean st = status == OrderStatus.EINGEREICHT || status == OrderStatus.UEBERGEBEN || status == OrderStatus.ANGENOMMEN;
        return st && widerrufBis() != null && Instant.now().isBefore(widerrufBis());
    }

    private void requireStatus(OrderStatus s) {
        if (status != s) throw new IllegalStateException("Auftrag ist im Status " + status + ", erwartet " + s + ".");
    }

    private static String trim(String s) { return s == null ? null : s.trim(); }

    public UUID getId() { return id; }
    public UUID getKundeUserId() { return kundeUserId; }
    public UUID getErfasstVonUserId() { return erfasstVonUserId; }
    public OrderStatus getStatus() { return status; }
    public UUID getTariffId() { return tariffId; }
    public int getTariffVersion() { return tariffVersion; }
    public UUID getDistributionId() { return distributionId; }
    public String getSparte() { return sparte; }
    public int getJahresverbrauchKwh() { return jahresverbrauchKwh; }
    public BigDecimal getJahreskostenEur() { return jahreskostenEur; }
    public BigDecimal getAbschlagEur() { return abschlagEur; }
    public String getAnrede() { return anrede; }
    public String getTitel() { return titel; }
    public String getVorname() { return vorname; }
    public String getNachname() { return nachname; }
    public String getFirma() { return firma; }
    public LocalDate getGeburtsdatum() { return geburtsdatum; }
    public String getLand() { return land; }
    public String getPlz() { return plz; }
    public String getOrt() { return ort; }
    public String getStrasse() { return strasse; }
    public String getHausnummer() { return hausnummer; }
    public String getTelefonFestnetz() { return telefonFestnetz; }
    public String getTelefonMobil() { return telefonMobil; }
    public String getFax() { return fax; }
    public String getEmail() { return email; }
    public Zahlungsart getZahlungsart() { return zahlungsart; }
    public String getKontoinhaber() { return kontoinhaber; }
    public String getIban() { return iban; }
    public String getBic() { return bic; }
    public String getRechnungsadresseAbweichend() { return rechnungsadresseAbweichend; }
    public Wechselart getWechselart() { return wechselart; }
    public LocalDate getWunschtermin() { return wunschtermin; }
    public String getZaehlernummer() { return zaehlernummer; }
    public String getMaloId() { return maloId; }
    public String getMeloId() { return meloId; }
    public String getMessstellenbetreiber() { return messstellenbetreiber; }
    public String getVorversorger() { return vorversorger; }
    public String getVorversorgerKundennr() { return vorversorgerKundennr; }
    public LocalDate getAltvertragGekuendigtZum() { return altvertragGekuendigtZum; }
    public boolean isRechnungPerPost() { return rechnungPerPost; }
    public Signaturweg getSignaturweg() { return signaturweg; }
    public String getUnterschriftName() { return unterschriftName; }
    public Instant getUnterschriftAm() { return unterschriftAm; }
    public String getEingereichtIp() { return eingereichtIp; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getPortalAuftragsnummer() { return portalAuftragsnummer; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getEingereichtAm() { return eingereichtAm; }
    public String getVertragskennung() { return vertragskennung; }
    public Instant getEntschiedenAm() { return entschiedenAm; }
    public UUID getUnterschriftDokumentId() { return unterschriftDokumentId; }
    public boolean isErfasstDurchVertrieb() { return !erfasstVonUserId.equals(kundeUserId); }
}
