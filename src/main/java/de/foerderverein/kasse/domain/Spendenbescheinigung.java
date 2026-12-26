package de.foerderverein.kasse.domain;

import java.time.LocalDate;

/** Der Nachweis, dass fuer eine Buchung eine Zuwendungsbestaetigung ausgestellt wurde - nicht die
 * Bescheinigung selbst, die als PDF beim Nutzer liegt.
 *
 * <p>Zwei Gruende fuer diesen Eintrag: Ein Verein muss ein Doppel jeder Zuwendungsbestaetigung
 * aufbewahren, und eine zweite Bescheinigung ueber dieselbe Zahlung waere steuerlich ein Problem.
 * Vor einer solchen Zweitschrift warnt die Anwendung anhand dieser Eintraege - verhindert wird
 * sie nicht, denn eine verlorene Bescheinigung muss sich neu ausstellen lassen. */
public class Spendenbescheinigung {

    private Long id;
    private long buchungId;
    private LocalDate ausgestelltAm;
    private String zuwendender;
    private long betragCent;
    private LocalDate tagDerZuwendung;
    private String erstelltVon;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public long getBuchungId() {
        return buchungId;
    }

    public void setBuchungId(long buchungId) {
        this.buchungId = buchungId;
    }

    public LocalDate getAusgestelltAm() {
        return ausgestelltAm;
    }

    public void setAusgestelltAm(LocalDate ausgestelltAm) {
        this.ausgestelltAm = ausgestelltAm;
    }

    public String getZuwendender() {
        return zuwendender;
    }

    public void setZuwendender(String zuwendender) {
        this.zuwendender = zuwendender;
    }

    public long getBetragCent() {
        return betragCent;
    }

    public void setBetragCent(long betragCent) {
        this.betragCent = betragCent;
    }

    public LocalDate getTagDerZuwendung() {
        return tagDerZuwendung;
    }

    public void setTagDerZuwendung(LocalDate tagDerZuwendung) {
        this.tagDerZuwendung = tagDerZuwendung;
    }

    public String getErstelltVon() {
        return erstelltVon;
    }

    public void setErstelltVon(String erstelltVon) {
        this.erstelltVon = erstelltVon;
    }
}
