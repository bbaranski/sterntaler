package de.foerderverein.kasse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import de.foerderverein.kasse.domain.Buchung;
import de.foerderverein.kasse.domain.BuchungsQuelle;
import de.foerderverein.kasse.domain.Konto;
import de.foerderverein.kasse.domain.Spendenbescheinigung;
import de.foerderverein.kasse.domain.Verein;
import de.foerderverein.kasse.persistence.BuchungRepository;
import de.foerderverein.kasse.persistence.Database;
import de.foerderverein.kasse.persistence.KontoRepository;
import de.foerderverein.kasse.persistence.SpendenbescheinigungRepository;
import de.foerderverein.kasse.persistence.TestDatabase;
import de.foerderverein.kasse.persistence.VereinRepository;

/** Der Vordruck 034122 ist amtlich: Wortlaut und Reihenfolge seiner Textpassagen muessen erhalten
 * bleiben. Diese Tests lesen das erzeugte PDF und vergleichen es Passage fuer Passage - eine
 * umformulierte Zeile faellt damit auf, bevor sie beim Finanzamt auffaellt. */
class SpendenbescheinigungServiceTest {

    private Database database;
    private VereinRepository vereinRepository;
    private SpendenbescheinigungRepository bescheinigungRepository;
    private SpendenbescheinigungService service;
    private Buchung buchung;

    @BeforeEach
    void setUp() {
        database = TestDatabase.create();
        vereinRepository = new VereinRepository(database);
        bescheinigungRepository = new SpendenbescheinigungRepository(database);
        service = new SpendenbescheinigungService(vereinRepository, bescheinigungRepository);

        vereinRepository.save(vereinMitSteuerangaben());

        Konto konto = new Konto();
        konto.setBezeichnung("Vereinskonto");
        konto.setIban("DE02120300000000202051");
        konto = new KontoRepository(database).save(konto);

        buchung = new Buchung();
        buchung.setKontoId(konto.getId());
        buchung.setBuchungsdatum(LocalDate.of(2026, 3, 1));
        buchung.setBetragEuro(new BigDecimal("150.00"));
        buchung.setVerwendungszweck("Spende Sommerfest");
        buchung.setQuelle(BuchungsQuelle.MANUELL);
        new BuchungRepository(database).insert(buchung);
    }

    @Test
    void dasPdfTraegtDenWortlautDesVordrucks() throws IOException {
        Path ziel = ziel("wortlaut.pdf");

        service.erstelle(ziel, angaben(false, false));

        String text = pdfText(ziel);
        for (String passage : new String[] {
                "Bestätigung über Geldzuwendungen/Mitgliedsbeitrag",
                "im Sinne des § 10b des Einkommensteuergesetzes an eine der in § 5 Abs. 1 Nr. 9 des",
                "Aussteller (Bezeichnung und Anschrift der steuerbegünstigten Einrichtung)",
                "Name und Anschrift des Zuwendenden",
                "Betrag der Zuwendung - in Ziffern -",
                "- in Buchstaben -",
                "Tag der Zuwendung:",
                "Es handelt sich um den Verzicht auf Erstattung von Aufwendungen",
                "Wir sind wegen Förderung (Angabe des begünstigten Zwecks / der begünstigten Zwecke)",
                "nach dem Freistellungsbescheid bzw. nach der Anlage zum Körperschaftsteuerbescheid des Finanzamtes",
                "Die Einhaltung der satzungsmäßigen Voraussetzungen nach den §§ 51, 59, 60 und 61 AO",
                "Es wird bestätigt, dass die Zuwendung nur zur Förderung",
                "Nur für steuerbegünstigte Einrichtungen, bei denen die Mitgliedsbeiträge steuerlich nicht",
                "Es wird bestätigt, dass es sich nicht um einen Mitgliedsbeitrag handelt, dessen Abzug nach",
                "(Ort, Datum und Unterschrift des Zuwendungsempfängers)",
                "Wer vorsätzlich oder grob fahrlässig eine unrichtige Zuwendungsbestätigung erstellt",
                "Diese Bestätigung wird nicht als Nachweis für die steuerliche Berücksichtigung",
                "034122 Bestätigung über Geldzuwendung / steuerbegünstigte Einrichtung / Verein (2013)"}) {
            assertTrue(text.contains(passage), "Passage fehlt oder ist umformuliert: \"" + passage + "\"\n" + text);
        }
    }

    @Test
    void dasPdfTraegtDieAngabenAusBuchungVereinUndDialog() throws IOException {
        Path ziel = ziel("angaben.pdf");

        service.erstelle(ziel, angaben(false, false));

        String text = pdfText(ziel);
        assertTrue(text.contains("150,00 Euro"), text);
        assertTrue(text.contains("Einhundertfünfzig Euro"), text);
        assertTrue(text.contains("01.03.2026"), text);
        assertTrue(text.contains("Erika Musterfrau"), text);
        assertTrue(text.contains("Seminarstr. 6a"), text);
        assertTrue(text.contains("47441 Moers"), text);
        assertTrue(text.contains("Förderverein Musterschule e. V."), text);
        // Finanzamt, Steuernummer und Bescheiddatum in der Reihenfolge des Vordrucks.
        assertTrue(text.contains("Moers          StNr. 119/5775/1234          vom 15.04.2024"), text);
        assertTrue(text.contains("der Erziehung und Bildung"), text);
        // Ort und Datum der Ausstellung stammen vom Verein und vom heutigen Tag.
        assertTrue(text.contains("Moers, " + LocalDate.now().format(
                java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))), text);
    }

    /** Die Ankreuzfelder sind der Teil, den man am ehesten falsch herum einbaut. */
    @Test
    void ankreuzfelderFolgenDenAngaben() throws IOException {
        Path ohne = ziel("ohne.pdf");
        service.erstelle(ohne, angaben(false, false));
        String textOhne = pdfText(ohne);
        // Die Zellen der Ankreuzzeile stehen im ausgelesenen Text direkt hintereinander, das
        // leere Kaestchen steuert nichts bei: "...AufwendungenJaNeinX".
        assertTrue(textOhne.contains("JaNeinX"), "Ohne Aufwandsverzicht gehört das X hinter Nein:\n" + textOhne);

        Path mit = ziel("mit.pdf");
        service.erstelle(mit, angaben(true, true));
        String textMit = pdfText(mit);
        assertTrue(textMit.contains("JaXNein"), "Mit Aufwandsverzicht gehört das X hinter Ja:\n" + textMit);
        assertTrue(mitgliedsbeitragAngekreuzt(textMit),
                "Das Mitgliedsbeitrags-Kästchen gehört angekreuzt:\n" + textMit);
        assertFalse(mitgliedsbeitragAngekreuzt(textOhne),
                "Ohne Angabe bleibt das Mitgliedsbeitrags-Kästchen leer:\n" + textOhne);
    }

    @Test
    void dieAusstellungWirdVermerkt() throws IOException {
        assertTrue(service.bereitsAusgestellt(buchung.getId()).isEmpty());

        service.erstelle(ziel("vermerk.pdf"), angaben(false, false));

        var vermerke = service.bereitsAusgestellt(buchung.getId());
        assertEquals(1, vermerke.size());
        Spendenbescheinigung vermerk = vermerke.get(0);
        assertEquals("Erika Musterfrau", vermerk.getZuwendender());
        assertEquals(15000L, vermerk.getBetragCent());
        assertEquals(LocalDate.of(2026, 3, 1), vermerk.getTagDerZuwendung());
        assertEquals(LocalDate.now(), vermerk.getAusgestelltAm());

        // Eine Zweitschrift bleibt moeglich und wird als eigene Ausstellung sichtbar.
        service.erstelle(ziel("zweitschrift.pdf"), angaben(false, false));
        assertEquals(2, service.bereitsAusgestellt(buchung.getId()).size());
    }

    /** Ohne Steuerangaben darf keine Bescheinigung entstehen - sie waere unbrauchbar. */
    @Test
    void ohneSteuerangabenDesVereinsGibtEsKeineBescheinigung() throws IOException {
        Verein ohneAngaben = vereinRepository.find().orElseThrow();
        ohneAngaben.setFinanzamt(null);
        vereinRepository.save(ohneAngaben);
        Path ziel = ziel("leer.pdf");

        IllegalStateException fehler = assertThrows(IllegalStateException.class,
                () -> service.erstelle(ziel, angaben(false, false)));

        assertTrue(fehler.getMessage().contains("Steuerangaben"), fehler.getMessage());
        assertFalse(Files.exists(ziel), "Ohne Steuerangaben darf keine Datei entstehen");
        assertTrue(service.bereitsAusgestellt(buchung.getId()).isEmpty(), "und kein Vermerk");
    }

    /** Das Kaestchen steht im ausgelesenen Text als eigene Zeile zwischen der fetten
     * Ueberschrift und dem Satz - leer steuert es nichts bei. */
    private boolean mitgliedsbeitragAngekreuzt(String text) {
        return text.matches("(?s).*abziehbar sind\\s+X\\s+Es wird bestätigt, dass es sich nicht um einen "
                + "Mitgliedsbeitrag.*");
    }

    private SpendenbescheinigungService.Angaben angaben(boolean aufwandsverzicht, boolean keinMitgliedsbeitrag) {
        return new SpendenbescheinigungService.Angaben(buchung, "Erika Musterfrau", "Seminarstr. 6a",
                "47441 Moers", buchung.getBuchungsdatum(), aufwandsverzicht, keinMitgliedsbeitrag,
                "der Erziehung und Bildung");
    }

    private Verein vereinMitSteuerangaben() {
        Verein verein = new Verein();
        verein.setName("Förderverein Musterschule e. V.");
        verein.setStrasse("Schulstr. 1");
        verein.setPlz("47441");
        verein.setOrt("Moers");
        verein.setFinanzamt("Moers");
        verein.setSteuernummer("119/5775/1234");
        verein.setFreistellungDatum("15.04.2024");
        verein.setBeguenstigteZwecke("der Erziehung und Bildung");
        return verein;
    }

    private Path ziel(String name) throws IOException {
        return Files.createTempDirectory("kasse-spendenbescheinigung").resolve(name);
    }

    private String pdfText(Path pdf) throws IOException {
        PdfReader reader = new PdfReader(pdf.toString());
        try {
            StringBuilder text = new StringBuilder();
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int seite = 1; seite <= reader.getNumberOfPages(); seite++) {
                text.append(extractor.getTextFromPage(seite)).append('\n');
            }
            return text.toString();
        } finally {
            reader.close();
        }
    }
}
