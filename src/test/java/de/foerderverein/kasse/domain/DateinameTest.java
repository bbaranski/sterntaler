package de.foerderverein.kasse.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DateinameTest {

    @Test
    void ersetztDieVonWindowsVerbotenenZeichen() {
        assertEquals("Geschaeftsjahr_2026", Dateiname.sicher("Geschaeftsjahr/2026"));
        assertEquals("RE_2026_042", Dateiname.sicher("RE:2026*042"));
        assertEquals("a_b_c_d_e_f", Dateiname.sicher("a\\b?c\"d<e>f"));
        assertEquals("Konto_Giro_", Dateiname.sicher("Konto|Giro|"));
    }

    @Test
    void schneidetLeerzeichenAmRandAb() {
        // Windows nimmt Namen mit Leerzeichen am Rand nicht an, und in Ordnerlisten sieht man sie
        // nicht - genau deshalb lief die Ersetzung frueher an fuenf Stellen ohne trim() schief.
        assertEquals("Kassenbericht", Dateiname.sicher("  Kassenbericht  "));
        assertEquals("Mitglied _ Beitrag", Dateiname.sicher(" Mitglied / Beitrag "));
    }

    @Test
    void laesstUmlauteUndBindestricheStehen() {
        // Nur die wirklich verbotenen Zeichen werden ersetzt: Dateinamen sollen lesbar bleiben.
        assertEquals("Einnahmen-Überschuss-Rechnung", Dateiname.sicher("Einnahmen-Überschuss-Rechnung"));
        assertEquals("Müller, Erika", Dateiname.sicher("Müller, Erika"));
    }

    @Test
    void verkraftetFehlendenWert() {
        assertEquals("", Dateiname.sicher(null));
        assertEquals("", Dateiname.sicher("   "));
    }
}
