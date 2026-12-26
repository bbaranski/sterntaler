package de.foerderverein.kasse.domain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class BuchungTest {

    @Test
    void ausgabeMitGegenkontoOhneRechnungsnummerFehlt() {
        assertTrue(ausgabeMitGegenkonto().fehlendeRechnungsnummer(null));
    }

    @Test
    void ausgabeMitGegenkontoUndRechnungsnummerIstVollstaendig() {
        Buchung b = ausgabeMitGegenkonto();
        b.setRechnungsnummer("2026-017");

        assertFalse(b.fehlendeRechnungsnummer(null));
    }

    /** Leerzeichen sind keine Angabe - sonst liesse sich die Markierung durch ein Blank umgehen. */
    @Test
    void nurLeerzeichenGiltNichtAlsRechnungsnummer() {
        Buchung b = ausgabeMitGegenkonto();
        b.setRechnungsnummer("   ");

        assertTrue(b.fehlendeRechnungsnummer(null));
    }

    @Test
    void einnahmeWirdNichtGeprueft() {
        Buchung b = ausgabeMitGegenkonto();
        b.setBetragEuro(new BigDecimal("25.00"));

        assertFalse(b.fehlendeRechnungsnummer(null));
    }

    @Test
    void betragNullWirdNichtGeprueft() {
        Buchung b = ausgabeMitGegenkonto();
        b.setBetragCent(0);

        assertFalse(b.fehlendeRechnungsnummer(null));
    }

    /** Das Gegenkonto spielt keine Rolle mehr. Frueher waren Zahlungen ohne Gegenpartei
     * ausgenommen, was Bankgebuehren betraf - die blieben dadurch ungefaerbt, obwohl ihre
     * Kategorie einen Nachweis verlangte. Darueber entscheidet jetzt allein die Kategorie. */
    @Test
    void ausgabeOhneGegenkontoWirdEbenfallsGeprueft() {
        Buchung b = ausgabeMitGegenkonto();
        b.setGegenkontoName(null);
        b.setGegenkontoIban(null);

        assertTrue(b.fehlendeRechnungsnummer(null));
    }

    /** Der Fall aus der Praxis: Kontofuehrungsgebuehren bucht die Bank ohne Gegenpartei. */
    @Test
    void bankgebuehrOhneGegenparteiWirdAngemahnt() {
        Buchung b = new Buchung();
        b.setBetragEuro(new BigDecimal("-4.90"));
        b.setVerwendungszweck("Kontoführungsentgelt");

        assertTrue(b.fehlendeRechnungsnummer(kategorie(true)),
                "Eine Gebuehr in einer nachweispflichtigen Kategorie muss angemahnt werden");
    }

    /** ... und bleibt ungefaerbt, sobald ihre Kategorie keinen Nachweis verlangt - dort und nur
     * dort wird das jetzt entschieden. */
    @Test
    void bankgebuehrBleibtUngefaerbtWennDieKategorieKeinenNachweisVerlangt() {
        Buchung b = new Buchung();
        b.setBetragEuro(new BigDecimal("-4.90"));
        b.setVerwendungszweck("Kontoführungsentgelt");

        assertFalse(b.fehlendeRechnungsnummer(kategorie(false)));
    }

    @Test
    void leeresGegenkontoFeldAendertNichts() {
        Buchung b = ausgabeMitGegenkonto();
        b.setGegenkontoName("  ");
        b.setGegenkontoIban("");

        assertTrue(b.fehlendeRechnungsnummer(null));
    }

    /** Stornierte Buchungen sind nicht mehr aenderbar - die Angabe liesse sich nicht nachtragen. */
    @Test
    void stornierteBuchungWirdNichtGeprueft() {
        Buchung b = ausgabeMitGegenkonto();
        b.setStorniert(true);

        assertFalse(b.fehlendeRechnungsnummer(null));
    }

    /** Verlangt die Kategorie keinen Rechnungsnachweis, wird nichts angemahnt - obwohl alle
     * uebrigen Bedingungen zutreffen. Welche Kategorie das ist, entscheidet allein diese
     * Einstellung; am Namen haengt nichts mehr. */
    @Test
    void ausgabeInKategorieOhneNachweispflichtWirdNichtGeprueft() {
        assertFalse(ausgabeMitGegenkonto().fehlendeRechnungsnummer(kategorie(false)));
    }

    @Test
    void ausgabeInKategorieMitNachweispflichtWirdGeprueft() {
        assertTrue(ausgabeMitGegenkonto().fehlendeRechnungsnummer(kategorie(true)));
    }

    /** Der Name der Kategorie spielt keine Rolle mehr - auch nicht der, der frueher fest
     * verdrahtet ausgenommen war. */
    @Test
    void derNameDerKategorieAendertNichts() {
        Kategorie mitNachweis = kategorie(true);
        mitNachweis.setName("Mitgliedsbeiträge");

        assertTrue(ausgabeMitGegenkonto().fehlendeRechnungsnummer(mitNachweis));
    }

    /** Eine neu angelegte Kategorie verlangt den Nachweis, solange niemand es abwaehlt. */
    @Test
    void neueKategorieVerlangtDenNachweis() {
        assertTrue(new Kategorie().isRechnungsnachweisErforderlich());
    }

    /** Die Einstellung hebelt die uebrigen Bedingungen nicht aus: Eine erfasste Rechnungsnummer
     * bleibt auch ohne Nachweispflicht unbeanstandet. */
    @Test
    void kategorieOhneNachweispflichtMitRechnungsnummerBleibtUnbeanstandet() {
        Buchung b = ausgabeMitGegenkonto();
        b.setRechnungsnummer("2026-017");

        assertFalse(b.fehlendeRechnungsnummer(kategorie(false)));
    }

    private Kategorie kategorie(boolean rechnungsnachweisErforderlich) {
        Kategorie k = new Kategorie();
        k.setRechnungsnachweisErforderlich(rechnungsnachweisErforderlich);
        return k;
    }

    private Buchung ausgabeMitGegenkonto() {
        Buchung b = new Buchung();
        b.setBetragEuro(new BigDecimal("-42.50"));
        b.setGegenkontoName("Musterverlag GmbH");
        b.setGegenkontoIban("DE02120300000000202051");
        return b;
    }
}
