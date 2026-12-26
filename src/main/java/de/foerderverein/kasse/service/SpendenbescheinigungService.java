package de.foerderverein.kasse.service;

import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

import de.foerderverein.kasse.domain.BetragInWorten;
import de.foerderverein.kasse.domain.Buchung;
import de.foerderverein.kasse.domain.Spendenbescheinigung;
import de.foerderverein.kasse.domain.Verein;
import de.foerderverein.kasse.persistence.SpendenbescheinigungRepository;
import de.foerderverein.kasse.persistence.VereinRepository;

/** Erzeugt eine Zuwendungsbestaetigung ("Spendenbescheinigung") als PDF nach dem amtlichen
 * Vordruck 034122 (Fassung 2013) und vermerkt die Ausstellung.
 *
 * <p>Wortlaut und Reihenfolge der Textpassagen sind dem Vordruck woertlich entnommen und duerfen
 * nicht umformuliert werden - erlaubt ist allein eine eigene Gestaltung (Schrift, Kaesten).
 * Deshalb steht der gesamte Text hier als Konstanten beieinander und nicht verstreut im
 * Aufbaucode: So laesst er sich gegen den Vordruck Zeile fuer Zeile vergleichen.
 *
 * <p>Die Anwendung prueft nicht, ob der Verein die Voraussetzungen erfuellt oder ob der
 * Mitgliedsbeitrag abziehbar ist - sie fuellt den Vordruck mit den gepflegten Angaben. Die
 * Verantwortung fuer den Inhalt bleibt beim Verein (siehe Handbuch, "Lizenz und
 * Gewaehrleistung").
 *
 * <p>Bewusst nicht Teil von BerichtService: Eine Formularseite hat mit den dortigen Berichten
 * (Briefkopf, Seitenzahlen, Kategorietabellen) nichts gemeinsam. */
public class SpendenbescheinigungService {

    private static final DateTimeFormatter DATUM_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final NumberFormat BETRAG_FORMAT = NumberFormat.getNumberInstance(Locale.GERMANY);

    static {
        BETRAG_FORMAT.setMinimumFractionDigits(2);
        BETRAG_FORMAT.setMaximumFractionDigits(2);
    }

    // --- Woertlich aus dem Vordruck 034122 (2013) -------------------------------------------
    private static final String TITEL = "Bestätigung über Geldzuwendungen/Mitgliedsbeitrag";
    private static final String UNTERTITEL =
            "im Sinne des § 10b des Einkommensteuergesetzes an eine der in § 5 Abs. 1 Nr. 9 des "
                    + "Körperschaftsteuergesetzes bezeichneten Körperschaften, Personenvereinigungen oder "
                    + "Vermögensmassen";
    private static final String AUSSTELLER = "Aussteller (Bezeichnung und Anschrift der steuerbegünstigten Einrichtung)";
    private static final String ZUWENDENDER = "Name und Anschrift des Zuwendenden";
    private static final String BETRAG_ZIFFERN = "Betrag der Zuwendung - in Ziffern -";
    private static final String BETRAG_BUCHSTABEN = "- in Buchstaben -";
    private static final String TAG_DER_ZUWENDUNG = "Tag der Zuwendung:";
    private static final String AUFWENDUNGEN = "Es handelt sich um den Verzicht auf Erstattung von Aufwendungen";
    private static final String ZWECK_ANGABE = "(Angabe des begünstigten Zwecks / der begünstigten Zwecke)";
    private static final String FOERDERUNG_WEGEN = "Wir sind wegen Förderung " + ZWECK_ANGABE;
    private static final String FREISTELLUNG_1 =
            "nach dem Freistellungsbescheid bzw. nach der Anlage zum Körperschaftsteuerbescheid des Finanzamtes";
    private static final String FREISTELLUNG_2 = "für den letzten Veranlagungszeitraum nach § 5 Abs. 1 Nr. 9 des "
            + "Körperschaftsteuergesetzes von der Körperschaftsteuer und nach § 3 Nr. 6 des "
            + "Gewerbesteuergesetzes von der Gewerbesteuer befreit.";
    private static final String PARAGRAF_60A_1 = "Die Einhaltung der satzungsmäßigen Voraussetzungen nach den "
            + "§§ 51, 59, 60 und 61 AO wurde vom Finanzamt";
    private static final String PARAGRAF_60A_2 = "nach § 60a AO gesondert festgestellt. Wir fördern nach unserer "
            + "Satzung " + ZWECK_ANGABE;
    private static final String VERWENDUNG = "Es wird bestätigt, dass die Zuwendung nur zur Förderung " + ZWECK_ANGABE;
    private static final String VERWENDUNG_ENDE = "verwendet wird.";
    private static final String NUR_FUER = "Nur für steuerbegünstigte Einrichtungen, bei denen die "
            + "Mitgliedsbeiträge steuerlich nicht abziehbar sind";
    private static final String KEIN_MITGLIEDSBEITRAG = "Es wird bestätigt, dass es sich nicht um einen "
            + "Mitgliedsbeitrag handelt, dessen Abzug nach § 10b Abs. 1 des Einkommensteuergesetzes "
            + "ausgeschlossen ist.";
    private static final String UNTERSCHRIFT = "(Ort, Datum und Unterschrift des Zuwendungsempfängers)";
    private static final String HINWEIS_1 = "Wer vorsätzlich oder grob fahrlässig eine unrichtige "
            + "Zuwendungsbestätigung erstellt oder veranlasst, dass Zuwendungen nicht zu den in der "
            + "Zuwendungsbestätigung angegebenen steuerbegünstigten Zwecken verwendet werden, haftet für die "
            + "entgangene Steuer (§ 10b Abs. 4 EStG, § 9 Abs. 3 KStG, § 9 Nr. 5 GewStG).";
    private static final String HINWEIS_2 = "Diese Bestätigung wird nicht als Nachweis für die steuerliche "
            + "Berücksichtigung der Zuwendung anerkannt, wenn das Datum des Freistellungsbescheides länger als "
            + "5 Jahre bzw. das Datum der Feststellung der Einhaltung der satzungsmäßigen Voraussetzungen nach "
            + "§ 60a Abs. 1 AO länger als 3 Jahre seit Ausstellung des Bescheides zurückliegt (§ 63 Abs. 5 AO).";
    private static final String FUSSZEILE =
            "034122 Bestätigung über Geldzuwendung / steuerbegünstigte Einrichtung / Verein (2013)";
    // ----------------------------------------------------------------------------------------

    private final VereinRepository vereinRepository;
    private final SpendenbescheinigungRepository repository;

    public SpendenbescheinigungService(VereinRepository vereinRepository,
                                        SpendenbescheinigungRepository repository) {
        this.vereinRepository = vereinRepository;
        this.repository = repository;
    }

    /** Was im Dialog zusammengetragen wird. Betrag und Buchung kommen aus der Buchungsuebersicht,
     * alles andere ist vorbelegt und vom Nutzer aenderbar. */
    public record Angaben(Buchung buchung, String name, String strasse, String plzOrt,
                           LocalDate tagDerZuwendung, boolean aufwandsverzicht,
                           boolean keinMitgliedsbeitrag, String zweck) {
    }

    /** Frueher ausgestellte Bescheinigungen zu dieser Buchung, die juengste zuerst. */
    public List<Spendenbescheinigung> bereitsAusgestellt(long buchungId) {
        return repository.findeZuBuchung(buchungId);
    }

    /** Schreibt die Bescheinigung und vermerkt sie. Der Vermerk entsteht erst nach dem PDF:
     * Scheitert das Schreiben, soll keine Ausstellung in den Buechern stehen, die es nicht
     * gibt. */
    public void erstelle(Path ziel, Angaben angaben) throws IOException {
        Verein verein = vereinRepository.find()
                .orElseThrow(() -> new IllegalStateException("Es sind noch keine Vereinsdaten hinterlegt."));
        if (!verein.hatSteuerangaben()) {
            throw new IllegalStateException("Die Steuerangaben des Vereins fehlen - bitte unter "
                    + "\"Einstellungen → Vereinsdaten…\" Finanzamt, Steuernummer, Datum des "
                    + "Freistellungsbescheids und die begünstigten Zwecke eintragen.");
        }
        schreibePdf(ziel, angaben, verein);

        Spendenbescheinigung vermerk = new Spendenbescheinigung();
        vermerk.setBuchungId(angaben.buchung().getId());
        vermerk.setAusgestelltAm(LocalDate.now());
        vermerk.setZuwendender(angaben.name());
        vermerk.setBetragCent(angaben.buchung().getBetragCent());
        vermerk.setTagDerZuwendung(angaben.tagDerZuwendung());
        vermerk.setErstelltVon(System.getProperty("user.name"));
        repository.insert(vermerk);
    }

    private void schreibePdf(Path ziel, Angaben angaben, Verein verein) throws IOException {
        Files.createDirectories(ziel.getParent() != null ? ziel.getParent() : ziel);
        Document document = new Document(PageSize.A4, 40, 40, 40, 40);
        try (FileOutputStream out = new FileOutputStream(ziel.toFile())) {
            PdfWriter.getInstance(document, out);
            document.open();

            Font klein = new Font(Font.HELVETICA, 7, Font.NORMAL);
            Font text = new Font(Font.HELVETICA, 9, Font.NORMAL);
            Font fett = new Font(Font.HELVETICA, 9, Font.BOLD);
            Font titel = new Font(Font.HELVETICA, 12, Font.BOLD);

            document.add(kasten(AUSSTELLER, klein, anschrift(verein), text, 60));
            document.add(abstand(10));

            document.add(new Paragraph(TITEL, titel));
            document.add(new Paragraph(UNTERTITEL, klein));
            document.add(abstand(8));

            document.add(kasten(ZUWENDENDER, klein,
                    String.join("\n", angaben.name(), angaben.strasse(), angaben.plzOrt()), text, 60));
            document.add(abstand(8));

            document.add(betragZeile(angaben, klein, text));
            document.add(abstand(10));

            document.add(aufwandsverzichtZeile(angaben.aufwandsverzicht(), text));
            document.add(abstand(10));

            document.add(ankreuzAbsatz(true, FOERDERUNG_WEGEN + "\n" + verein.getBeguenstigteZwecke(), text));
            document.add(abstand(4));
            document.add(einzug(FREISTELLUNG_1, text));
            // Die Reihenfolge der Felder wie im Vordruck: Finanzamt, StNr., Datum. Der Name des
            // Finanzamts steht so, wie er in den Vereinsdaten gepflegt ist - der Vordruck fuehrt
            // das Wort "Finanzamt" schon in der Zeile darueber.
            document.add(einzug(verein.getFinanzamt() + "          StNr. " + verein.getSteuernummer()
                    + "          vom " + verein.getFreistellungDatum(), text));
            document.add(einzug(FREISTELLUNG_2, text));
            document.add(abstand(8));

            // Der Block zur Feststellung nach § 60a AO gehoert zum Vordruck und bleibt deshalb
            // stehen - leer und nicht angekreuzt, weil die Anwendung den Freistellungsbescheid
            // fuehrt.
            document.add(ankreuzAbsatz(false, PARAGRAF_60A_1 + " ____________________ StNr. ____________________ "
                    + "mit Bescheid vom ____________ " + PARAGRAF_60A_2, text));
            document.add(abstand(10));

            document.add(verwendungKasten(angaben, text, fett, klein));
            document.add(abstand(16));

            document.add(new Paragraph(verein.getOrt() + ", " + LocalDate.now().format(DATUM_FORMAT), text));
            document.add(abstand(24));
            document.add(linie());
            document.add(new Paragraph(UNTERSCHRIFT, klein));
            document.add(abstand(10));

            document.add(new Paragraph("Hinweis:", fett));
            document.add(new Paragraph(HINWEIS_1, klein));
            document.add(abstand(6));
            document.add(new Paragraph(HINWEIS_2, klein));
            document.add(abstand(10));
            document.add(new Paragraph(FUSSZEILE, klein));

            // Muss vor dem Schliessen des OutputStreams passieren: document.close() schreibt noch
            // Trailer und Xref-Tabelle in den Stream.
            document.close();
        } catch (DocumentException e) {
            throw new IOException("Spendenbescheinigung konnte nicht erzeugt werden", e);
        }
    }

    private String anschrift(Verein verein) {
        return String.join("\n", wert(verein.getName()), wert(verein.getStrasse()),
                (wert(verein.getPlz()) + " " + wert(verein.getOrt())).trim());
    }

    /** Ein umrandeter Kasten des Vordrucks: kleine Beschriftung oben, darunter der Inhalt. */
    private PdfPTable kasten(String beschriftung, Font klein, String inhalt, Font text, float hoehe) {
        PdfPTable tabelle = new PdfPTable(1);
        tabelle.setWidthPercentage(100);
        PdfPCell zelle = new PdfPCell();
        zelle.setMinimumHeight(hoehe);
        zelle.setPadding(4);
        zelle.addElement(new Paragraph(beschriftung, klein));
        zelle.addElement(new Paragraph(inhalt, text));
        tabelle.addCell(zelle);
        return tabelle;
    }

    /** Die dreigeteilte Zeile mit Betrag in Ziffern, Betrag in Buchstaben und Tag der Zuwendung. */
    private PdfPTable betragZeile(Angaben angaben, Font klein, Font text) throws DocumentException {
        PdfPTable tabelle = new PdfPTable(3);
        tabelle.setWidthPercentage(100);
        tabelle.setWidths(new float[] {30, 45, 25});
        long cent = angaben.buchung().getBetragCent();
        tabelle.addCell(feld(BETRAG_ZIFFERN, BETRAG_FORMAT.format(BigDecimal.valueOf(cent, 2)) + " Euro", klein, text));
        tabelle.addCell(feld(BETRAG_BUCHSTABEN, BetragInWorten.text(cent), klein, text));
        tabelle.addCell(feld(TAG_DER_ZUWENDUNG, angaben.tagDerZuwendung().format(DATUM_FORMAT), klein, text));
        return tabelle;
    }

    private PdfPCell feld(String beschriftung, String inhalt, Font klein, Font text) {
        PdfPCell zelle = new PdfPCell();
        zelle.setMinimumHeight(38);
        zelle.setPadding(4);
        zelle.addElement(new Paragraph(beschriftung, klein));
        zelle.addElement(new Paragraph(inhalt, text));
        return zelle;
    }

    /** "Es handelt sich um den Verzicht auf Erstattung von Aufwendungen   Ja [ ]   Nein [X]" */
    private PdfPTable aufwandsverzichtZeile(boolean aufwandsverzicht, Font text) throws DocumentException {
        PdfPTable tabelle = new PdfPTable(6);
        tabelle.setWidthPercentage(100);
        tabelle.setWidths(new float[] {62, 4, 4, 6, 4, 20});
        tabelle.addCell(ohneRahmen(new Phrase(AUFWENDUNGEN, text)));
        tabelle.addCell(ohneRahmen(new Phrase("Ja", text)));
        tabelle.addCell(ankreuzkaestchen(aufwandsverzicht, text));
        tabelle.addCell(ohneRahmen(new Phrase("Nein", text)));
        tabelle.addCell(ankreuzkaestchen(!aufwandsverzicht, text));
        tabelle.addCell(ohneRahmen(new Phrase(" ", text)));
        return tabelle;
    }

    /** Ein Absatz mit vorangestelltem Ankreuzkaestchen, wie die beiden Bescheid-Bloecke. */
    private PdfPTable ankreuzAbsatz(boolean angekreuzt, String inhalt, Font text) throws DocumentException {
        PdfPTable tabelle = new PdfPTable(2);
        tabelle.setWidthPercentage(100);
        tabelle.setWidths(new float[] {4, 96});
        tabelle.addCell(ankreuzkaestchen(angekreuzt, text));
        PdfPCell zelle = ohneRahmen(new Phrase(inhalt, text));
        zelle.setPaddingLeft(6);
        tabelle.addCell(zelle);
        return tabelle;
    }

    /** Der untere Kasten: Verwendungsbestaetigung und der Zusatz zum Mitgliedsbeitrag. */
    private PdfPTable verwendungKasten(Angaben angaben, Font text, Font fett, Font klein)
            throws DocumentException {
        PdfPTable tabelle = new PdfPTable(1);
        tabelle.setWidthPercentage(100);
        PdfPCell zelle = new PdfPCell();
        zelle.setPadding(6);
        zelle.addElement(new Paragraph(VERWENDUNG, text));
        zelle.addElement(new Paragraph(angaben.zweck(), text));
        zelle.addElement(new Paragraph(VERWENDUNG_ENDE, text));
        zelle.addElement(new Paragraph(" ", klein));
        zelle.addElement(new Paragraph(NUR_FUER, fett));
        zelle.addElement(ankreuzAbsatz(angaben.keinMitgliedsbeitrag(), KEIN_MITGLIEDSBEITRAG, text));
        tabelle.addCell(zelle);
        return tabelle;
    }

    /** Gezeichnetes Kaestchen; angekreuzt traegt es ein X, wie es der Vordruck von Hand bekaeme.
     *
     * <p>Das Quadrat steckt in einer eigenen kleinen Tabelle mit fester Breite und Hoehe: Als
     * blosse Zelle wuerde es sich ueber die ganze Zeile ziehen und neben einem dreizeiligen
     * Absatz zu einem hohen Rechteck werden. */
    private PdfPCell ankreuzkaestchen(boolean angekreuzt, Font text) {
        PdfPTable quadrat = new PdfPTable(1);
        quadrat.setTotalWidth(11);
        quadrat.setLockedWidth(true);
        PdfPCell innen = new PdfPCell(new Phrase(angekreuzt ? "X" : " ", text));
        innen.setFixedHeight(11);
        innen.setPadding(0);
        innen.setHorizontalAlignment(Element.ALIGN_CENTER);
        innen.setVerticalAlignment(Element.ALIGN_MIDDLE);
        quadrat.addCell(innen);

        PdfPCell aussen = new PdfPCell(quadrat);
        aussen.setBorder(Rectangle.NO_BORDER);
        aussen.setVerticalAlignment(Element.ALIGN_TOP);
        aussen.setPaddingTop(1);
        return aussen;
    }

    private PdfPCell ohneRahmen(Phrase inhalt) {
        PdfPCell zelle = new PdfPCell(inhalt);
        zelle.setBorder(Rectangle.NO_BORDER);
        zelle.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return zelle;
    }

    /** Fortsetzungszeilen eines Ankreuzabsatzes stehen unter dem Text, nicht unter dem
     * Kaestchen. */
    private Paragraph einzug(String inhalt, Font text) {
        Paragraph absatz = new Paragraph(inhalt, text);
        absatz.setIndentationLeft(28);
        return absatz;
    }

    private Paragraph abstand(float hoehe) {
        Paragraph leer = new Paragraph(" ");
        leer.setLeading(hoehe);
        return leer;
    }

    /** Die Unterschriftenlinie - eine Tabelle mit nur einem oberen Rand. */
    private PdfPTable linie() {
        PdfPTable tabelle = new PdfPTable(1);
        tabelle.setWidthPercentage(100);
        PdfPCell zelle = new PdfPCell(new Phrase(" "));
        zelle.setBorder(Rectangle.TOP);
        tabelle.addCell(zelle);
        return tabelle;
    }

    private String wert(String text) {
        return text != null ? text : "";
    }
}
