package de.foerderverein.kasse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import de.foerderverein.kasse.domain.Anrede;
import de.foerderverein.kasse.domain.Mitglied;
import de.foerderverein.kasse.domain.MitgliedStatus;
import de.foerderverein.kasse.persistence.AuditLogRepository;
import de.foerderverein.kasse.persistence.Database;
import de.foerderverein.kasse.persistence.MitgliedRepository;
import de.foerderverein.kasse.persistence.TestDatabase;

/** Export und Import der Mitgliederliste. Die Tests lagen bis Fassung 1.1.0 im
 * BerichtServiceTest - zusammen mit dem Code, den sie pruefen, sind sie hierher gewandert. */
class MitgliederlisteServiceTest {

    /** Waechter gegen vergessene Spalten: zu jedem Feld von Mitglied muss es eine Spalte im
     * Export geben, und zu jeder Spalte ein Feld. Schlaegt fehl, sobald Mitglied erweitert wird,
     * ohne den Export nachzuziehen. Die Zuordnung steht bewusst ausgeschrieben: ein Abgleich
     * "Anzahl == Anzahl" wuerde ein entferntes gegen ein neues Feld aufrechnen. */
    @Test
    void jedesFeldVonMitgliedHatEineSpalteImExport() throws Exception {
        Map<String, String> spalteJeFeld = new LinkedHashMap<>();
        spalteJeFeld.put("id", "Id");
        spalteJeFeld.put("anrede", "Anrede");
        spalteJeFeld.put("vorname", "Vorname");
        spalteJeFeld.put("nachname", "Nachname");
        spalteJeFeld.put("strasse", "Straße");
        spalteJeFeld.put("plz", "PLZ");
        spalteJeFeld.put("ort", "Ort");
        spalteJeFeld.put("telefon", "Telefon");
        spalteJeFeld.put("email", "E-Mail");
        spalteJeFeld.put("eintrittsdatum", "Eintrittsdatum");
        spalteJeFeld.put("austrittsdatum", "Austrittsdatum");
        spalteJeFeld.put("status", "Status");
        spalteJeFeld.put("jahresbeitragCent", "Jahresbeitrag");
        spalteJeFeld.put("iban", "IBAN");
        spalteJeFeld.put("bic", "BIC");
        spalteJeFeld.put("mandatsreferenz", "Mandatsreferenz");
        spalteJeFeld.put("sammellastschrift", "Sammellastschrift");
        spalteJeFeld.put("notiz", "Notiz");

        List<String> felder = java.util.Arrays.stream(Mitglied.class.getDeclaredFields())
                .filter(f -> !java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .map(java.lang.reflect.Field::getName)
                .sorted()
                .toList();
        assertEquals(felder, spalteJeFeld.keySet().stream().sorted().toList(),
                "Mitglied und Exportspalten laufen auseinander");

        Database database = TestDatabase.create();
        MitgliedRepository mitgliedRepository = new MitgliedRepository(database);
        Path ziel = Files.createTempDirectory("kasse-mitglieder-spalten").resolve("mitglieder.xlsx");
        listenService(database, mitgliedRepository).exportiereMitgliederliste(ziel);

        try (XSSFWorkbook workbook = new XSSFWorkbook(ziel.toFile())) {
            Row kopfzeile = workbook.getSheetAt(0).getRow(0);
            List<String> kopf = new ArrayList<>();
            for (int i = 0; i < kopfzeile.getLastCellNum(); i++) {
                kopf.add(kopfzeile.getCell(i).getStringCellValue());
            }
            assertEquals(spalteJeFeld.values().stream().sorted().toList(), kopf.stream().sorted().toList(),
                    "Kopfzeile der Exportdatei weicht von der Zuordnung ab");
        }
    }

    @Test
    void erstelltMitgliederlisteAlsExcel() throws Exception {
        Database database = TestDatabase.create();
        MitgliedRepository mitgliedRepository = new MitgliedRepository(database);
        MitgliederlisteService dienst = listenService(database, mitgliedRepository);

        Mitglied mitglied = new Mitglied();
        mitglied.setVorname("Erika");
        mitglied.setNachname("Musterfrau");
        mitglied.setTelefon("02841 908103");
        mitglied.setEmail("erika@example.org");
        mitglied.setEintrittsdatum("01.01.2020");
        mitglied.setIban("DE02120300000000202051");
        mitglied.setBic("BYLADEM1001");
        mitglied.setJahresbeitragEuro(new BigDecimal("24.00"));
        mitglied.setNotiz("Gruendungsmitglied");
        mitglied.setAnrede(Anrede.FRAU);
        mitglied.setMandatsreferenz(1001L);
        mitglied.setSammellastschrift("Sammler-2026-03");
        mitgliedRepository.save(mitglied);

        Path ziel = Files.createTempDirectory("kasse-mitgliederliste-test").resolve("mitglieder.xlsx");
        dienst.exportiereMitgliederliste(ziel);

        assertTrue(Files.exists(ziel));
        try (XSSFWorkbook workbook = new XSSFWorkbook(ziel.toFile())) {
            Sheet sheet = workbook.getSheet("Mitglieder");
            Row kopfzeile = sheet.getRow(0);
            assertEquals("Id", kopfzeile.getCell(0).getStringCellValue());
            assertEquals("Anrede", kopfzeile.getCell(1).getStringCellValue());
            assertEquals("Vorname", kopfzeile.getCell(2).getStringCellValue());
            assertEquals("Nachname", kopfzeile.getCell(3).getStringCellValue());
            assertEquals("Telefon", kopfzeile.getCell(7).getStringCellValue());
            assertEquals("E-Mail", kopfzeile.getCell(8).getStringCellValue());
            assertEquals("Jahresbeitrag", kopfzeile.getCell(12).getStringCellValue());
            assertEquals("IBAN", kopfzeile.getCell(13).getStringCellValue());
            assertEquals("BIC", kopfzeile.getCell(14).getStringCellValue());
            assertEquals("Mandatsreferenz", kopfzeile.getCell(15).getStringCellValue());
            assertEquals("Sammellastschrift", kopfzeile.getCell(16).getStringCellValue());
            assertEquals("Notiz", kopfzeile.getCell(17).getStringCellValue());

            Row datenzeile = sheet.getRow(1);
            assertEquals(String.valueOf(mitglied.getId()), datenzeile.getCell(0).getStringCellValue());
            assertEquals("FRAU", datenzeile.getCell(1).getStringCellValue());
            assertEquals("Erika", datenzeile.getCell(2).getStringCellValue());
            assertEquals("02841 908103", datenzeile.getCell(7).getStringCellValue());
            assertEquals("erika@example.org", datenzeile.getCell(8).getStringCellValue());
            assertEquals("01.01.2020", datenzeile.getCell(9).getStringCellValue());
            assertEquals("24,00", datenzeile.getCell(12).getStringCellValue());
            assertEquals("DE02120300000000202051", datenzeile.getCell(13).getStringCellValue());
            assertEquals("BYLADEM1001", datenzeile.getCell(14).getStringCellValue());
            assertEquals("1001", datenzeile.getCell(15).getStringCellValue());
            assertEquals("Sammler-2026-03", datenzeile.getCell(16).getStringCellValue());
            assertEquals("Gruendungsmitglied", datenzeile.getCell(17).getStringCellValue());
        }
    }

    /** Eintritts- und Austrittsdatum sind als Text gespeichert, und aus fremden Importen kann
     * dort jede Schreibweise stehen. Die Exportdatei zeigt sie wie die Anwendung. */
    @Test
    void mitgliederexportSchreibtDieDatenInDeutscherSchreibweise() throws Exception {
        Database database = TestDatabase.create();
        MitgliedRepository mitgliedRepository = new MitgliedRepository(database);
        MitgliederlisteService dienst = listenService(database, mitgliedRepository);

        Mitglied mitglied = new Mitglied();
        mitglied.setVorname("Erika");
        mitglied.setNachname("Musterfrau");
        // So liefert es der Mitgliederimport aus einer US-formatierten Datei.
        mitglied.setEintrittsdatum("9/26/26");
        mitglied.setAustrittsdatum("Frühjahr 2019");
        mitgliedRepository.save(mitglied);

        Path ziel = Files.createTempDirectory("kasse-mitgliederliste-format").resolve("mitglieder.xlsx");
        dienst.exportiereMitgliederliste(ziel);

        try (XSSFWorkbook workbook = new XSSFWorkbook(ziel.toFile())) {
            Row datenzeile = workbook.getSheet("Mitglieder").getRow(1);
            assertEquals("26.09.2026", datenzeile.getCell(9).getStringCellValue());
            assertEquals("Frühjahr 2019", datenzeile.getCell(10).getStringCellValue(),
                    "Unlesbares bleibt stehen, statt aus der Datei zu verschwinden");
        }
    }

    @Test
    void importiertMitgliederlisteImExportFormat() throws Exception {
        Database database = TestDatabase.create();
        MitgliedRepository mitgliedRepository = new MitgliedRepository(database);
        MitgliederlisteService dienst = listenService(database, mitgliedRepository);

        Mitglied mitglied = new Mitglied();
        mitglied.setVorname("Erika");
        mitglied.setNachname("Musterfrau");
        mitglied.setTelefon("02841 908103");
        mitglied.setEmail("erika@example.org");
        mitglied.setEintrittsdatum("01.01.2020");
        mitglied.setIban("DE02120300000000202051");
        mitglied.setBic("BYLADEM1001");
        mitglied.setJahresbeitragEuro(new BigDecimal("24.00"));
        mitglied.setNotiz("Gruendungsmitglied");
        mitglied.setAnrede(Anrede.HERR);
        mitglied.setMandatsreferenz(1002L);
        mitglied.setSammellastschrift("Sammler-2026-04");
        mitgliedRepository.save(mitglied);

        Path exportiert = Files.createTempDirectory("kasse-mitgliederliste-roundtrip").resolve("mitglieder.xlsx");
        dienst.exportiereMitgliederliste(exportiert);

        // Frische Datenbank simuliert den Import auf einem anderen Rechner/einer anderen Installation.
        Database zielDatenbank = TestDatabase.create();
        MitgliedRepository zielRepository = new MitgliedRepository(zielDatenbank);
        MitgliederlisteService zielService = listenService(zielDatenbank, zielRepository);

        MitgliederImportErgebnis ergebnis = zielService.importiereMitgliederliste(exportiert);

        assertEquals(1, ergebnis.importiert());
        assertTrue(ergebnis.fehler().isEmpty());
        Mitglied importiert = zielRepository.findAll().get(0);
        assertEquals("Erika", importiert.getVorname());
        assertEquals("Musterfrau", importiert.getNachname());
        assertEquals("02841 908103", importiert.getTelefon());
        assertEquals("erika@example.org", importiert.getEmail());
        assertEquals("01.01.2020", importiert.getEintrittsdatum());
        assertEquals("DE02120300000000202051", importiert.getIban());
        assertEquals("BYLADEM1001", importiert.getBic());
        assertEquals(0, new BigDecimal("24.00").compareTo(importiert.getJahresbeitragEuro()));
        assertEquals("Gruendungsmitglied", importiert.getNotiz());
        assertEquals(Anrede.HERR, importiert.getAnrede());
        assertEquals(1002L, importiert.getMandatsreferenz());
        assertEquals("Sammler-2026-04", importiert.getSammellastschrift());
    }

    /** Ganz oder gar nicht: eine einzige beanstandete Zeile verhindert den gesamten Import, die
     * Zieldatenbank bleibt leer. Vorher wurden die gueltigen Zeilen geschrieben und nur die
     * fehlerhaften gemeldet - ein korrigierter zweiter Versuch legte sie dann doppelt an. */
    @Test
    void importLehntDateiMitFehlerhaftenZeilenKomplettAb() throws Exception {
        Database quellDatenbank = TestDatabase.create();
        MitgliedRepository quellRepository = new MitgliedRepository(quellDatenbank);
        MitgliederlisteService quellService = listenService(quellDatenbank, quellRepository);

        quellRepository.save(neuesMitglied("Erika", "Musterfrau"));
        quellRepository.save(neuesMitglied("Max", "Mustermann"));
        // Umgeht die Service-Pruefung und erzeugt so eine Zeile, die beim Import auffaellt.
        quellRepository.save(neuesMitglied("Ohne Nachname", " "));

        Path exportiert = Files.createTempDirectory("kasse-import-abbruch").resolve("mitglieder.xlsx");
        quellService.exportiereMitgliederliste(exportiert);

        Database zielDatenbank = TestDatabase.create();
        MitgliedRepository zielRepository = new MitgliedRepository(zielDatenbank);
        MitgliederImportErgebnis ergebnis =
                listenService(zielDatenbank, zielRepository).importiereMitgliederliste(exportiert);

        assertEquals(0, ergebnis.importiert());
        assertEquals(1, ergebnis.fehler().size());
        assertTrue(zielRepository.findAll().isEmpty(),
                "Datenbank muss unberuehrt bleiben, enthielt aber " + zielRepository.findAll().size() + " Mitglieder");
    }

    @Test
    void importSchreibtAlleZeilenWennDateiFehlerfrei() throws Exception {
        Database quellDatenbank = TestDatabase.create();
        MitgliedRepository quellRepository = new MitgliedRepository(quellDatenbank);
        MitgliederlisteService quellService = listenService(quellDatenbank, quellRepository);
        quellRepository.save(neuesMitglied("Erika", "Musterfrau"));
        quellRepository.save(neuesMitglied("Max", "Mustermann"));
        quellRepository.save(neuesMitglied("Anna", "Beispiel"));

        Path exportiert = Files.createTempDirectory("kasse-import-vollstaendig").resolve("mitglieder.xlsx");
        quellService.exportiereMitgliederliste(exportiert);

        Database zielDatenbank = TestDatabase.create();
        MitgliedRepository zielRepository = new MitgliedRepository(zielDatenbank);
        AuditLogRepository zielAuditLog = new AuditLogRepository(zielDatenbank);
        MitgliedService zielMitgliedService = new MitgliedService(zielRepository, zielAuditLog);
        MitgliederlisteService zielService = new MitgliederlisteService(zielMitgliedService);

        MitgliederImportErgebnis ergebnis = zielService.importiereMitgliederliste(exportiert);

        assertEquals(3, ergebnis.importiert());
        assertTrue(ergebnis.fehler().isEmpty());
        assertEquals(3, zielRepository.findAll().size());
        // Lueckenlose ids ab 1 und je ein Verlaufseintrag - das Protokollieren laeuft nach dem
        // Commit und darf dabei nicht uebersprungen werden.
        assertEquals(List.of(1L, 2L, 3L),
                zielRepository.findAll().stream().map(Mitglied::getId).sorted().toList());
        for (Mitglied m : zielRepository.findAll()) {
            assertEquals(1, zielMitgliedService.findVerlauf(m.getId()).size());
        }
    }

    /** Alle Beanstandungen einer Zeile auf einmal, damit eine Korrekturrunde genuegt. */
    @Test
    void importMeldetAlleFehlerEinerZeileAufEinmal() throws Exception {
        Database quellDatenbank = TestDatabase.create();
        MitgliedRepository quellRepository = new MitgliedRepository(quellDatenbank);
        quellRepository.save(neuesMitglied("Erika", "Musterfrau"));
        Path exportiert = Files.createTempDirectory("kasse-import-mehrfachfehler").resolve("mitglieder.xlsx");
        listenService(quellDatenbank, quellRepository).exportiereMitgliederliste(exportiert);

        // Spalte 3 = Nachname, Spalte 11 = Status, Spalte 15 = Mandatsreferenz (MITGLIEDER_SPALTEN).
        setzeZellen(exportiert, 1, Map.of(3, "", 11, "Passiv", 15, "abc"));

        Database zielDatenbank = TestDatabase.create();
        MitgliedRepository zielRepository = new MitgliedRepository(zielDatenbank);
        MitgliederImportErgebnis ergebnis =
                listenService(zielDatenbank, zielRepository).importiereMitgliederliste(exportiert);

        assertEquals(0, ergebnis.importiert());
        assertEquals(3, ergebnis.fehler().size(), "erwartet: Nachname, Status und Mandatsreferenz, war: "
                + ergebnis.fehler());
        assertTrue(ergebnis.fehler().stream().allMatch(f -> f.startsWith("Zeile 2:")), ergebnis.fehler().toString());
        assertTrue(zielRepository.findAll().isEmpty());
    }

    @Test
    void importLehntDateiOhneDatenzeilenAb() throws Exception {
        Database quellDatenbank = TestDatabase.create();
        MitgliedRepository quellRepository = new MitgliedRepository(quellDatenbank);
        Path exportiert = Files.createTempDirectory("kasse-import-leer").resolve("mitglieder.xlsx");
        listenService(quellDatenbank, quellRepository).exportiereMitgliederliste(exportiert);

        Database zielDatenbank = TestDatabase.create();
        MitgliedRepository zielRepository = new MitgliedRepository(zielDatenbank);
        MitgliederImportErgebnis ergebnis =
                listenService(zielDatenbank, zielRepository).importiereMitgliederliste(exportiert);

        assertEquals(0, ergebnis.importiert());
        assertEquals(1, ergebnis.fehler().size());
        assertTrue(ergebnis.fehler().get(0).contains("keine Datenzeilen"), ergebnis.fehler().toString());
    }

    @Test
    void importLehntDateiMitFalscherKopfzeileAb() throws Exception {
        Database database = TestDatabase.create();
        MitgliederlisteService dienst = listenService(database, new MitgliedRepository(database));

        Path falscheDatei = Files.createTempDirectory("kasse-mitgliederliste-falsch").resolve("falsch.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Blatt");
            sheet.createRow(0).createCell(0).setCellValue("Irgendwas");
            try (var out = new java.io.FileOutputStream(falscheDatei.toFile())) {
                workbook.write(out);
            }
        }

        assertThrows(IOException.class, () -> dienst.importiereMitgliederliste(falscheDatei));
    }
    private MitgliederlisteService listenService(Database database, MitgliedRepository mitgliedRepository) {
        return new MitgliederlisteService(
                new MitgliedService(mitgliedRepository, new AuditLogRepository(database)));
    }

    private Mitglied neuesMitglied(String vorname, String nachname) {
        Mitglied mitglied = new Mitglied();
        mitglied.setVorname(vorname);
        mitglied.setNachname(nachname);
        return mitglied;
    }

    /** Schreibt einzelne Zellen einer exportierten Datei um - so entstehen Werte, die der Export
     * selbst nie erzeugen koennte (unbekannter Status, nichtnumerische Mandatsreferenz). */
    private void setzeZellen(Path xlsx, int zeilenIndex, Map<Integer, String> werte) throws Exception {
        byte[] inhalt = Files.readAllBytes(xlsx);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new java.io.ByteArrayInputStream(inhalt))) {
            Row zeile = workbook.getSheetAt(0).getRow(zeilenIndex);
            werte.forEach((spalte, wert) -> {
                Cell zelle = zeile.getCell(spalte);
                if (zelle == null) {
                    zelle = zeile.createCell(spalte);
                }
                zelle.setCellValue(wert);
            });
            try (java.io.OutputStream out = Files.newOutputStream(xlsx)) {
                workbook.write(out);
            }
        }
    }
}
