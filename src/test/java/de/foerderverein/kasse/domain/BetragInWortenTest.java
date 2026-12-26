package de.foerderverein.kasse.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Der ausgeschriebene Betrag steht so auf der Zuwendungsbestaetigung - ein falsches Zahlwort
 * faellt dort unangenehm auf und macht die Bescheinigung angreifbar. */
class BetragInWortenTest {

    @Test
    void volleEuroBetraegeOhneCentTeil() {
        assertEquals("Einhundertfünfzig Euro", BetragInWorten.text(15000));
        assertEquals("Fünfundzwanzig Euro", BetragInWorten.text(2500));
        assertEquals("Eintausend Euro", BetragInWorten.text(100000));
    }

    /** "ein Euro", nicht "eins Euro" - vor einem Hauptwort wird aus eins ein. */
    @Test
    void dieEinsBeugtSichVorDemHauptwort() {
        assertEquals("Ein Euro", BetragInWorten.text(100));
        assertEquals("Einhundertein Euro", BetragInWorten.text(10100));
        assertEquals("Zwei Euro und ein Cent", BetragInWorten.text(201));
        // Zusammengesetzt bleibt es "ein": einundzwanzig, nicht einsundzwanzig.
        assertEquals("Einundzwanzig Euro", BetragInWorten.text(2100));
    }

    @Test
    void centWerdenAngehaengt() {
        assertEquals("Einhundertfünfzig Euro und fünfzig Cent", BetragInWorten.text(15050));
        assertEquals("Null Euro und neunundneunzig Cent", BetragInWorten.text(99));
        assertEquals("Neun Euro und fünf Cent", BetragInWorten.text(905));
    }

    @Test
    void zusammengesetzteZahlwoerterOhneLeerzeichen() {
        assertEquals("Eintausendzweihundertvierunddreißig Euro", BetragInWorten.text(123400));
        assertEquals("Zweihundertdreißig Euro", BetragInWorten.text(23000));
        assertEquals("Neunhundertneunundneunzigtausendneunhundertneunundneunzig Euro",
                BetragInWorten.text(99999900));
    }

    /** Die Million ist ein eigenes Wort und wird gebeugt, anders als hundert und tausend. */
    @Test
    void millionenStehenAlsEigenesWort() {
        assertEquals("Eine Million Euro", BetragInWorten.text(100_000_000L));
        assertEquals("Zwei Millionen fünfhunderttausend Euro", BetragInWorten.text(250_000_000L));
    }

    @Test
    void nullUndGrenzen() {
        assertEquals("Null Euro", BetragInWorten.text(0));
        assertThrows(IllegalArgumentException.class, () -> BetragInWorten.text(-1));
        assertThrows(IllegalArgumentException.class, () -> BetragInWorten.text(1_000_000_000_00L));
    }
}
