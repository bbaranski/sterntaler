package de.foerderverein.kasse.doc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;

import de.foerderverein.kasse.service.MitgelieferteVorlagen;
import de.foerderverein.kasse.service.MitgelieferteVorlagen.Vorlage;
import de.foerderverein.kasse.service.SerienbriefService;

/** Waechter fuer die mitgelieferten Serienbriefvorlagen. Erzeugt werden sie von Hand
 * ({@code mvn -o compile exec:java@vorlagen}) und eingecheckt - vergisst jemand das Erzeugen oder
 * den <resources>-Weg ins Jar, faellt es erst beim Anwender auf. Eine Byte-Pruefsumme wie beim
 * Handbuch-PDF hilft hier nicht: Ein .docx ist ein ZIP mit Zeitstempeln und auch nach dem
 * Speichern aus Word heraus anders, ohne dass sich am Text etwas geaendert hat. Geprueft wird
 * deshalb, dass die Dateien da, lesbar und inhaltlich brauchbar sind. */
class BeispielvorlagenTest {

    /** Dieselbe Erkennung wie im SerienbriefService, hier zum Nachsehen, was in den Dateien
     * steht. */
    private static final Pattern PLATZHALTER = Pattern.compile("\\{\\{\\s*(\\w+)\\s*\\}\\}");

    /** Fest erwartete Anzahl: Kommt eine Vorlage hinzu, soll das eine bewusste Entscheidung sein
     * und nicht unbemerkt durchrutschen. */
    @Test
    void esSindGenauDreiVorlagen() {
        assertEquals(3, MitgelieferteVorlagen.ALLE.size());
    }

    @Test
    void jedeVorlageLiegtAlsWordDateiImKlassenpfad() throws Exception {
        for (Vorlage vorlage : MitgelieferteVorlagen.ALLE) {
            byte[] inhalt = bytes(vorlage);
            // "PK" ist die Kennung eines ZIP-Archivs, und ein .docx ist eines - dieselbe Art
            // Pruefung wie die auf "%PDF" beim Handbuch.
            assertTrue(inhalt.length > 2 && inhalt[0] == 'P' && inhalt[1] == 'K',
                    "Keine .docx-Datei: " + vorlage.ressource());
        }
    }

    /** Die wichtigste Prüfung: Eine Vorlage mit falsch geschriebenem Platzhalter wird vom
     * Programm nicht ersetzt, und im fertigen Brief stehen dann sichtbar die Klammern. */
    @Test
    void jedeVorlageBenutztNurBekanntePlatzhalter() throws Exception {
        for (Vorlage vorlage : MitgelieferteVorlagen.ALLE) {
            Set<String> gefunden = platzhalter(vorlage);
            List<String> unbekannt = new ArrayList<>(gefunden);
            unbekannt.removeAll(SerienbriefService.BEKANNTE_PLATZHALTER);
            assertTrue(unbekannt.isEmpty(),
                    "Unbekannte Platzhalter in " + vorlage.dateiname() + ": " + unbekannt);
        }
    }

    /** Ohne diese drei ist eine Vorlage kein Brief: Anrede, der eigentliche Text und die
     * Unterschrift. */
    @Test
    void jedeVorlageHatAnredeBrieftextUndSignatur() throws Exception {
        for (Vorlage vorlage : MitgelieferteVorlagen.ALLE) {
            Set<String> gefunden = platzhalter(vorlage);
            for (String erwartet : List.of("Briefanrede", "Brieftext", "SignaturName")) {
                assertTrue(gefunden.contains(erwartet),
                        "{{" + erwartet + "}} fehlt in " + vorlage.dateiname() + ", gefunden: " + gefunden);
            }
        }
    }

    /** Der Brieftext gehoert an die Vorlage in der Datenbank, nicht in die Word-Datei - im
     * Dokument steht dafuer {{Brieftext}}. */
    @Test
    void betreffUndBrieftextStehenAnDerVorlage() {
        for (Vorlage vorlage : MitgelieferteVorlagen.ALLE) {
            assertFalse(vorlage.betreff().isBlank(), "Betreff fehlt: " + vorlage.name());
            assertFalse(vorlage.brieftext().isBlank(), "Brieftext fehlt: " + vorlage.name());
            assertFalse(vorlage.brieftext().contains("{{"),
                    "Der Brieftext soll keine Platzhalter enthalten: " + vorlage.name());
        }
    }

    private Set<String> platzhalter(Vorlage vorlage) throws Exception {
        Set<String> gefunden = new LinkedHashSet<>();
        try (XWPFDocument dokument = new XWPFDocument(stream(vorlage))) {
            for (XWPFParagraph absatz : dokument.getParagraphs()) {
                String text = absatz.getText();
                if (text == null) {
                    continue;
                }
                Matcher treffer = PLATZHALTER.matcher(text);
                while (treffer.find()) {
                    gefunden.add(treffer.group(1));
                }
            }
        }
        return gefunden;
    }

    private byte[] bytes(Vorlage vorlage) throws Exception {
        try (InputStream quelle = stream(vorlage)) {
            return quelle.readAllBytes();
        }
    }

    private InputStream stream(Vorlage vorlage) {
        InputStream quelle = getClass().getResourceAsStream(vorlage.ressource());
        assertNotNull(quelle, "Nicht im Klassenpfad: " + vorlage.ressource()
                + " - erzeugen mit \"mvn -o compile exec:java@vorlagen\"");
        return quelle;
    }
}
