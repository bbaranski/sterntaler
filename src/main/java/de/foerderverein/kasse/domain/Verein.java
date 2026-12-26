package de.foerderverein.kasse.domain;

/** Stammdaten des Vereins selbst (nicht zu verwechseln mit Konto, das ein einzelnes Bankkonto fuer
 * Buchungen/HBCI abbildet) - genau ein Datensatz, fuer den Briefkopf der erzeugten Berichte.
 *
 * <p>Die vier Steuerangaben am Ende braucht allein die Zuwendungsbestaetigung (siehe
 * SpendenbescheinigungService): Sie stehen so im amtlichen Vordruck und aendern sich nur mit
 * einem neuen Freistellungsbescheid. Ohne sie laesst sich keine Bescheinigung ausstellen. */
public class Verein {

    private Long id;
    private String name;
    private String strasse;
    private String plz;
    private String ort;
    private String telefon;
    private String email;
    private String homepage;
    private String iban;
    private String bic;
    private String bankname;
    private String finanzamt;
    private String steuernummer;
    /** Datum des Freistellungsbescheids als Text in deutscher Schreibweise, siehe Datumstext. */
    private String freistellungDatum;
    private String beguenstigteZwecke;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getStrasse() {
        return strasse;
    }

    public void setStrasse(String strasse) {
        this.strasse = strasse;
    }

    public String getPlz() {
        return plz;
    }

    public void setPlz(String plz) {
        this.plz = plz;
    }

    public String getOrt() {
        return ort;
    }

    public void setOrt(String ort) {
        this.ort = ort;
    }

    public String getTelefon() {
        return telefon;
    }

    public void setTelefon(String telefon) {
        this.telefon = telefon;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getHomepage() {
        return homepage;
    }

    public void setHomepage(String homepage) {
        this.homepage = homepage;
    }

    public String getIban() {
        return iban;
    }

    public void setIban(String iban) {
        this.iban = iban;
    }

    public String getBic() {
        return bic;
    }

    public void setBic(String bic) {
        this.bic = bic;
    }

    public String getBankname() {
        return bankname;
    }

    public void setBankname(String bankname) {
        this.bankname = bankname;
    }

    public String getFinanzamt() {
        return finanzamt;
    }

    public void setFinanzamt(String finanzamt) {
        this.finanzamt = finanzamt;
    }

    public String getSteuernummer() {
        return steuernummer;
    }

    public void setSteuernummer(String steuernummer) {
        this.steuernummer = steuernummer;
    }

    public String getFreistellungDatum() {
        return freistellungDatum;
    }

    public void setFreistellungDatum(String freistellungDatum) {
        this.freistellungDatum = freistellungDatum;
    }

    public String getBeguenstigteZwecke() {
        return beguenstigteZwecke;
    }

    public void setBeguenstigteZwecke(String beguenstigteZwecke) {
        this.beguenstigteZwecke = beguenstigteZwecke;
    }

    /** Sind alle Angaben da, die der Vordruck der Zuwendungsbestaetigung verlangt? */
    public boolean hatSteuerangaben() {
        return gefuellt(finanzamt) && gefuellt(steuernummer) && gefuellt(freistellungDatum)
                && gefuellt(beguenstigteZwecke);
    }

    private static boolean gefuellt(String wert) {
        return wert != null && !wert.isBlank();
    }

    @Override
    public String toString() {
        return name;
    }
}
