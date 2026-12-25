package de.foerderverein.kasse.service;

import java.util.List;

/** Die Serienbriefvorlagen, die Sterntaler mitbringt - eine Stelle fuer beides: fuer die
 * .docx-Dateien, die Beispielvorlagen daraus erzeugt (und die eingecheckt im Jar mitreisen),
 * und fuer die Datenbankzeilen, die BriefvorlageService.legeMitgelieferteVorlagenAn daraus
 * anlegt.
 *
 * <p>Der Briefrahmen (Briefkopf, Adressfeld, Grussformel) ist in allen Vorlagen derselbe und
 * steht deshalb nicht hier, sondern in Beispielvorlagen. Hier steht, was die Vorlagen
 * unterscheidet: Betreff und der vorgeschlagene Brieftext. Der Brieftext landet nicht in der
 * Word-Datei, sondern an der Vorlage in der Datenbank; im Dokument steht dafuer
 * {{Brieftext}}, und im Versanddialog laesst er sich vor jedem Versand anpassen.
 *
 * <p>Der Brieftext beginnt klein geschrieben: Er folgt im Brief direkt auf {{Briefanrede}}
 * ("Sehr geehrte Frau Musterfrau,"). Spitze Klammern wie &lt;Datum, Uhrzeit&gt; sind Luecken zum
 * Ausfuellen - bewusst keine doppelten geschweiften Klammern, die wie ein Platzhalter des
 * Programms aussehen wuerden. */
public final class MitgelieferteVorlagen {

    /** Ordner der .docx-Dateien im Klassenpfad; dieselbe Form wie HANDBUCH_RESSOURCE. */
    public static final String RESSOURCEN_ORDNER = "/de/foerderverein/kasse/vorlagen/";

    /** mitBankverbindung: Nur wo es um Geld geht, steht die Bankverbindung des Vereins in der
     * Fusszeile des Briefes. */
    public record Vorlage(String name, String dateiname, String betreff, String brieftext,
                           boolean mitBankverbindung) {

        public String ressource() {
            return RESSOURCEN_ORDNER + dateiname;
        }
    }

    public static final List<Vorlage> ALLE = List.of(
            new Vorlage("Anschreiben neue Mitglieder",
                    "anschreiben-neue-mitglieder.docx",
                    "Willkommen im Förderverein",
                    """
                    wir freuen uns, Sie als neues Mitglied in unserem Förderverein begrüßen zu \
                    dürfen. Mit Ihrem Beitrag unterstützen Sie die Arbeit an unserer Schule ganz \
                    unmittelbar - von Projekten im Unterricht bis zu Anschaffungen, für die sonst \
                    kein Geld da wäre.

                    Ihren Jahresbeitrag buchen wir wie vereinbart von Ihrem Konto ab. Über \
                    Projekte und Veranstaltungen halten wir Sie auf dem Laufenden.

                    Wenn Sie Fragen haben oder selbst mitwirken möchten, sprechen Sie uns gern an.""",
                    true),

            new Vorlage("Anschreiben nach Austritt",
                    "anschreiben-nach-austritt.docx",
                    "Ihre Mitgliedschaft im Förderverein",
                    """
                    Ihren Austritt aus dem Förderverein haben wir erhalten und zum genannten \
                    Termin vermerkt. Beiträge buchen wir ab diesem Zeitpunkt nicht mehr ab.

                    Für Ihre Unterstützung in der vergangenen Zeit bedanken wir uns herzlich - sie \
                    ist der Schule und damit den Kindern zugutegekommen.

                    Sollten Sie uns später wieder begleiten wollen, sind Sie jederzeit \
                    willkommen.""",
                    false),

            new Vorlage("Einladung zur Mitgliederversammlung",
                    "einladung-mitgliederversammlung.docx",
                    "Einladung zur Mitgliederversammlung",
                    """
                    hiermit laden wir Sie herzlich zur diesjährigen Mitgliederversammlung ein:

                    Termin: <Datum, Uhrzeit>
                    Ort: <Ort>

                    Tagesordnung:
                    1. Begrüßung und Feststellung der Beschlussfähigkeit
                    2. Bericht des Vorstands
                    3. Kassenbericht und Bericht der Kassenprüfung
                    4. Entlastung des Vorstands
                    5. Verschiedenes

                    Anträge zur Tagesordnung richten Sie bitte bis <Frist> an den Vorstand.

                    Über Ihr Kommen freuen wir uns.""",
                    false));

    private MitgelieferteVorlagen() {
    }
}
