package de.foerderverein.kasse.doc;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;

import de.foerderverein.kasse.service.MitgelieferteVorlagen;
import de.foerderverein.kasse.service.MitgelieferteVorlagen.Vorlage;

/** Erzeugt die mitgelieferten Serienbriefvorlagen als Word-Dateien unter
 * src/main/resources/de/foerderverein/kasse/vorlagen. Aufruf:
 * {@code mvn -o compile exec:java@vorlagen}.
 *
 * <p>Dasselbe Verfahren wie beim Handbuch-PDF (siehe HandbuchPdf): von Hand erzeugt, eingecheckt
 * und von einem Test bewacht - bewusst kein Schritt des normalen Builds. Ein .docx ist ein ZIP
 * mit Zeitstempeln und waere nach jedem Build geaendert, ohne dass sich am Inhalt etwas getan
 * haette.
 *
 * <p>Was die Vorlagen unterscheidet (Betreff, vorgeschlagener Brieftext), steht in
 * MitgelieferteVorlagen; hier steht der Briefrahmen, der fuer alle gleich ist. Er benutzt
 * ausschliesslich Platzhalter aus SerienbriefService.BEKANNTE_PLATZHALTER und stellt alle
 * mitgliederbezogenen davon in den Textkoerper - in einer Word-Kopfzeile wuerden sie nur einmal
 * ersetzt (siehe Klassenkommentar von SerienbriefService). */
public final class Beispielvorlagen {

    private static final Path ZIELORDNER =
            Path.of("src", "main", "resources", "de", "foerderverein", "kasse", "vorlagen");

    /** Briefkopf und Fusszeile sind kleiner gesetzt als der Brieftext. */
    private static final int SCHRIFT_KLEIN = 8;

    private Beispielvorlagen() {
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(ZIELORDNER);
        for (Vorlage vorlage : MitgelieferteVorlagen.ALLE) {
            Path ziel = ZIELORDNER.resolve(vorlage.dateiname());
            schreibe(vorlage, ziel);
            System.out.println(ziel + " erzeugt (" + Files.size(ziel) / 1024 + " kB)");
        }
    }

    private static void schreibe(Vorlage vorlage, Path ziel) throws Exception {
        try (XWPFDocument dokument = new XWPFDocument();
             OutputStream aus = Files.newOutputStream(ziel)) {

            klein(dokument, "{{VereinsName}}");
            klein(dokument, "{{VereinsStrasse}} · {{VereinsPlz}} {{VereinsOrt}}");
            leerzeile(dokument);
            leerzeile(dokument);

            // Adressfeld nach deutscher Briefgewohnheit: die Anrede in eigener Zeile. Fehlt sie
            // beim Mitglied, bleibt die Zeile leer - in Word mit einem Griff zu aendern.
            absatz(dokument, "{{Anrede}}");
            absatz(dokument, "{{Vorname}} {{Nachname}}");
            absatz(dokument, "{{Strasse}}");
            absatz(dokument, "{{Plz}} {{Ort}}");
            leerzeile(dokument);
            leerzeile(dokument);

            rechts(dokument, "{{VereinsOrt}}, {{Datum}}");
            leerzeile(dokument);

            fett(dokument, vorlage.betreff());
            leerzeile(dokument);

            absatz(dokument, "{{Briefanrede}}");
            leerzeile(dokument);
            // Der Brieftext kommt aus der Vorlage in der Datenbank und darf mehrere Absaetze
            // haben; SerienbriefService macht aus den Zeilenumbruechen echte Word-Umbrueche.
            absatz(dokument, "{{Brieftext}}");
            leerzeile(dokument);

            absatz(dokument, "Mit freundlichen Grüßen");
            leerzeile(dokument);
            leerzeile(dokument);
            absatz(dokument, "{{SignaturName}}");
            absatz(dokument, "{{SignaturRolle}}");
            leerzeile(dokument);

            klein(dokument, "{{VereinsName}} · Telefon {{VereinsTelefon}} · {{VereinsEmail}}");
            if (vorlage.mitBankverbindung()) {
                klein(dokument, "{{Bankverbindung}}");
            }

            dokument.write(aus);
        }
    }

    private static void absatz(XWPFDocument dokument, String text) {
        dokument.createParagraph().createRun().setText(text);
    }

    private static void leerzeile(XWPFDocument dokument) {
        dokument.createParagraph();
    }

    private static void fett(XWPFDocument dokument, String text) {
        XWPFRun lauf = dokument.createParagraph().createRun();
        lauf.setBold(true);
        lauf.setText(text);
    }

    private static void klein(XWPFDocument dokument, String text) {
        XWPFRun lauf = dokument.createParagraph().createRun();
        lauf.setFontSize(SCHRIFT_KLEIN);
        lauf.setText(text);
    }

    private static void rechts(XWPFDocument dokument, String text) {
        XWPFParagraph absatz = dokument.createParagraph();
        absatz.setAlignment(ParagraphAlignment.RIGHT);
        absatz.createRun().setText(text);
    }
}
