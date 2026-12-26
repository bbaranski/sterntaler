package de.foerderverein.kasse.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Prueft die Regel hinter der Liste der zuletzt verwendeten Datenbanken im Startfenster.
 * Geprueft wird nur die reine Listenlogik - an die Preferences des Nutzers ruehrt der Test
 * bewusst nicht, sie sind echter Benutzerzustand und kein Testgegenstand. */
class DatenbankAuswahlDialogTest {

    @Test
    void neuerPfadStehtVorn() {
        List<String> ergebnis = DatenbankAuswahlDialog.mitNeuemPfadVorn(
                "/neu/kasse.db", List.of("/alt/kasse.db"), 10);

        assertEquals(List.of("/neu/kasse.db", "/alt/kasse.db"), ergebnis);
    }

    @Test
    void bekannterPfadWandertNachVornStattSichZuWiederholen() {
        List<String> ergebnis = DatenbankAuswahlDialog.mitNeuemPfadVorn(
                "/b.db", List.of("/a.db", "/b.db", "/c.db"), 10);

        assertEquals(List.of("/b.db", "/a.db", "/c.db"), ergebnis);
    }

    @Test
    void aeltesterEintragFaelltBeimUeberlaufHeraus() {
        List<String> bisher = List.of("/1.db", "/2.db", "/3.db", "/4.db", "/5.db",
                "/6.db", "/7.db", "/8.db", "/9.db", "/10.db");

        List<String> ergebnis = DatenbankAuswahlDialog.mitNeuemPfadVorn("/neu.db", bisher, 10);

        assertEquals(10, ergebnis.size(), "Die Liste darf nicht ueber die Hoechstzahl wachsen");
        assertEquals("/neu.db", ergebnis.get(0));
        assertEquals("/9.db", ergebnis.get(9), "Der juengere Rest muss vollstaendig nachruecken");
        assertEquals(List.of("/neu.db", "/1.db", "/2.db", "/3.db", "/4.db",
                "/5.db", "/6.db", "/7.db", "/8.db", "/9.db"), ergebnis);
    }

    @Test
    void zehnterEintragBleibtErhaltenWennDerNeueSchonBekanntIst() {
        List<String> bisher = List.of("/1.db", "/2.db", "/3.db", "/4.db", "/5.db",
                "/6.db", "/7.db", "/8.db", "/9.db", "/10.db");

        List<String> ergebnis = DatenbankAuswahlDialog.mitNeuemPfadVorn("/10.db", bisher, 10);

        assertEquals(10, ergebnis.size());
        assertEquals(List.of("/10.db", "/1.db", "/2.db", "/3.db", "/4.db",
                "/5.db", "/6.db", "/7.db", "/8.db", "/9.db"), ergebnis);
    }
}
