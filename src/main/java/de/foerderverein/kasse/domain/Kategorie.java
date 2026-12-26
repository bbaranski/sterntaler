package de.foerderverein.kasse.domain;

public class Kategorie {

    private Long id;
    private String name;
    private Bereich bereich = Bereich.IDEELLER_BEREICH;
    private boolean aktiv = true;

    /** Ob eine Ausgabe in dieser Kategorie einen Rechnungsnachweis braucht - siehe
     * {@link Buchung#fehlendeRechnungsnummer(Kategorie)}. Voreingestellt ja: Wer eine neue
     * Kategorie anlegt, erwartet eher die Erinnerung als deren Fehlen. */
    private boolean rechnungsnachweisErforderlich = true;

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

    public Bereich getBereich() {
        return bereich;
    }

    public void setBereich(Bereich bereich) {
        this.bereich = bereich;
    }

    public boolean isAktiv() {
        return aktiv;
    }

    public void setAktiv(boolean aktiv) {
        this.aktiv = aktiv;
    }

    public boolean isRechnungsnachweisErforderlich() {
        return rechnungsnachweisErforderlich;
    }

    public void setRechnungsnachweisErforderlich(boolean rechnungsnachweisErforderlich) {
        this.rechnungsnachweisErforderlich = rechnungsnachweisErforderlich;
    }

    @Override
    public String toString() {
        return name;
    }
}
