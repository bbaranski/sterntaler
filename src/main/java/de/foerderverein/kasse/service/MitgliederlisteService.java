package de.foerderverein.kasse.service;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import de.foerderverein.kasse.domain.Anrede;
import de.foerderverein.kasse.domain.Datumstext;
import de.foerderverein.kasse.domain.Mitglied;
import de.foerderverein.kasse.domain.MitgliedStatus;

/** Mitgliederliste als Excel-Datei: hinaus und wieder herein. Beide Richtungen teilen sich die
 * Spaltendefinition MITGLIEDER_SPALTEN - eine exportierte Datei laesst sich daher nach dem
 * Bearbeiten unveraendert wieder einlesen.
 *
 * <p>Lag bis Fassung 1.1.0 im BerichtService, der damit Berichte, Export und Import zugleich
 * erledigte. Zugeschnitten wie KontobewegungenExportService: ein Dateiformat, eine Aufgabe. */
public class MitgliederlisteService {

    private final MitgliedService mitgliedService;

    public MitgliederlisteService(MitgliedService mitgliedService) {
        this.mitgliedService = mitgliedService;
    }

    private static final String[] MITGLIEDER_SPALTEN = {
            "Id", "Anrede", "Vorname", "Nachname", "Straße", "PLZ", "Ort", "Telefon", "E-Mail", "Eintrittsdatum",
            "Austrittsdatum", "Status", "Jahresbeitrag", "IBAN", "BIC", "Mandatsreferenz", "Sammellastschrift", "Notiz"
    };

    /** Excel-Datei (.xlsx) mit allen Mitgliedern - fuer Weitergabe/Weiterverarbeitung ausserhalb
     * der Anwendung (z. B. Serienbriefe, Abgleich mit anderen Listen). */
    public void exportiereMitgliederliste(Path ziel) throws IOException {
        List<Mitglied> mitglieder = mitgliedService.findAll();
        Files.createDirectories(ziel.getParent() != null ? ziel.getParent() : ziel);

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Mitglieder");

            org.apache.poi.ss.usermodel.Font kopfSchrift = workbook.createFont();
            kopfSchrift.setBold(true);
            CellStyle kopfStil = workbook.createCellStyle();
            kopfStil.setFont(kopfSchrift);

            Row kopfzeile = sheet.createRow(0);
            for (int i = 0; i < MITGLIEDER_SPALTEN.length; i++) {
                Cell zelle = kopfzeile.createCell(i);
                zelle.setCellValue(MITGLIEDER_SPALTEN[i]);
                zelle.setCellStyle(kopfStil);
            }

            int zeilenIndex = 1;
            for (Mitglied m : mitglieder) {
                Row zeile = sheet.createRow(zeilenIndex++);
                zeile.createCell(0).setCellValue(m.getId() != null ? String.valueOf(m.getId()) : "");
                zeile.createCell(1).setCellValue(m.getAnrede() != null ? m.getAnrede().name() : "");
                zeile.createCell(2).setCellValue(wert(m.getVorname()));
                zeile.createCell(3).setCellValue(wert(m.getNachname()));
                zeile.createCell(4).setCellValue(wert(m.getStrasse()));
                zeile.createCell(5).setCellValue(wert(m.getPlz()));
                zeile.createCell(6).setCellValue(wert(m.getOrt()));
                zeile.createCell(7).setCellValue(wert(m.getTelefon()));
                zeile.createCell(8).setCellValue(wert(m.getEmail()));
                // Dieselbe Schreibweise wie in der Anwendung - gespeichert sein kann auch
                // ein Text aus einem fremden Import ("9/26/26"), siehe Datumstext.anzeige.
                zeile.createCell(9).setCellValue(Datumstext.anzeige(wert(m.getEintrittsdatum())));
                zeile.createCell(10).setCellValue(Datumstext.anzeige(wert(m.getAustrittsdatum())));
                zeile.createCell(11).setCellValue(m.getStatus().name());
                zeile.createCell(12).setCellValue(m.getJahresbeitragEuro() != null
                        ? m.getJahresbeitragEuro().toPlainString().replace('.', ',') : "");
                zeile.createCell(13).setCellValue(wert(m.getIban()));
                zeile.createCell(14).setCellValue(wert(m.getBic()));
                zeile.createCell(15).setCellValue(m.getMandatsreferenz() != null
                        ? String.valueOf(m.getMandatsreferenz()) : "");
                zeile.createCell(16).setCellValue(wert(m.getSammellastschrift()));
                zeile.createCell(17).setCellValue(wert(m.getNotiz()));
            }

            for (int i = 0; i < MITGLIEDER_SPALTEN.length; i++) {
                sheet.autoSizeColumn(i);
            }

            try (FileOutputStream out = new FileOutputStream(ziel.toFile())) {
                workbook.write(out);
            }
        }
    }

    /** Importiert die Mitgliederliste ganz oder gar nicht: zuerst wird die komplette Datei
     * geprueft, und nur wenn keine einzige Zeile beanstandet wird, werden alle Mitglieder
     * angelegt. Bei Fehlern bleibt die Datenbank unberuehrt, damit ein korrigierter zweiter
     * Versuch nicht auf einem halb importierten Bestand aufsetzt (und Zeilen doppelt anlegt).
     * Die Zeilennummern in den Meldungen sind die der Tabelle, also 1-basiert inkl. Kopfzeile. */
    public MitgliederImportErgebnis importiereMitgliederliste(Path quelle) throws IOException {
        List<Mitglied> zuImportieren = new ArrayList<>();
        List<String> fehler = new ArrayList<>();

        try (FileInputStream in = new FileInputStream(quelle.toFile());
             XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            pruefeKopfzeile(sheet);

            DataFormatter formatter = new DataFormatter();
            for (int zeilenIndex = 1; zeilenIndex <= sheet.getLastRowNum(); zeilenIndex++) {
                Row zeile = sheet.getRow(zeilenIndex);
                if (zeile == null
                        || (zellenwert(formatter, zeile, 2).isBlank() && zellenwert(formatter, zeile, 3).isBlank())) {
                    continue;
                }
                List<String> fehlerDerZeile = new ArrayList<>();
                Mitglied mitglied = mitgliedAusZeile(formatter, zeile, fehlerDerZeile);
                if (fehlerDerZeile.isEmpty()) {
                    zuImportieren.add(mitglied);
                } else {
                    int zeilenNummer = zeilenIndex + 1;
                    fehlerDerZeile.forEach(f -> fehler.add("Zeile " + zeilenNummer + ": " + f));
                }
            }
        }

        if (zuImportieren.isEmpty() && fehler.isEmpty()) {
            fehler.add("Die Datei enthält keine Datenzeilen.");
        }
        if (!fehler.isEmpty()) {
            // Bewusst vor jedem Schreibzugriff: nichts wurde angelegt.
            return new MitgliederImportErgebnis(0, fehler);
        }
        mitgliedService.importiere(zuImportieren);
        return new MitgliederImportErgebnis(zuImportieren.size(), List.of());
    }

    private void pruefeKopfzeile(Sheet sheet) throws IOException {
        Row kopfzeile = sheet.getRow(0);
        DataFormatter formatter = new DataFormatter();
        if (kopfzeile == null || !MITGLIEDER_SPALTEN[0].equals(zellenwert(formatter, kopfzeile, 0))) {
            throw new IOException("Datei entspricht nicht dem erwarteten Format der Mitgliederliste "
                    + "(Kopfzeile fehlt oder passt nicht) - bitte eine zuvor exportierte Mitgliederliste verwenden.");
        }
    }

    /** Liest eine Zeile und sammelt alle Beanstandungen in fehlerDerZeile, statt beim ersten
     * Problem abzubrechen - sonst verdeckt der erste Fehler die weiteren derselben Zeile und der
     * Nutzer muesste die Datei mehrfach korrigieren und erneut importieren. Das zurueckgegebene
     * Mitglied ist nur verwendbar, wenn die Liste leer geblieben ist. */
    private Mitglied mitgliedAusZeile(DataFormatter formatter, Row zeile, List<String> fehlerDerZeile) {
        // Spalte 0 (Id) wird bewusst nicht gelesen - jede importierte Zeile legt ein neues
        // Mitglied mit neu vergebener Id an, siehe Klassenkommentar von importiereMitgliederliste.
        Mitglied mitglied = new Mitglied();
        String anredeText = zellenwert(formatter, zeile, 1);
        try {
            mitglied.setAnrede(anredeText.isBlank() ? null : Anrede.valueOf(anredeText.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            fehlerDerZeile.add("Anrede \"" + anredeText + "\" ist unbekannt (erlaubt: Herr, Frau, Familie)");
        }
        mitglied.setVorname(zellenwert(formatter, zeile, 2));
        mitglied.setNachname(zellenwert(formatter, zeile, 3));
        mitglied.setStrasse(leerZuNull(zellenwert(formatter, zeile, 4)));
        mitglied.setPlz(leerZuNull(zellenwert(formatter, zeile, 5)));
        mitglied.setOrt(leerZuNull(zellenwert(formatter, zeile, 6)));
        mitglied.setTelefon(leerZuNull(zellenwert(formatter, zeile, 7)));
        mitglied.setEmail(leerZuNull(zellenwert(formatter, zeile, 8)));
        mitglied.setEintrittsdatum(leerZuNull(zellenwert(formatter, zeile, 9)));
        mitglied.setAustrittsdatum(leerZuNull(zellenwert(formatter, zeile, 10)));
        String statusText = zellenwert(formatter, zeile, 11);
        try {
            mitglied.setStatus(statusText.isBlank()
                    ? MitgliedStatus.AKTIV : MitgliedStatus.valueOf(statusText.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            fehlerDerZeile.add("Status \"" + statusText + "\" ist unbekannt (erlaubt: Aktiv, Inaktiv)");
        }
        String jahresbeitragText = zellenwert(formatter, zeile, 12);
        try {
            mitglied.setJahresbeitragEuro(jahresbeitragText.isBlank()
                    ? null : new BigDecimal(jahresbeitragText.replace(',', '.')));
        } catch (NumberFormatException e) {
            fehlerDerZeile.add("Jahresbeitrag \"" + jahresbeitragText + "\" ist kein Betrag");
        }
        mitglied.setIban(leerZuNull(zellenwert(formatter, zeile, 13)));
        mitglied.setBic(leerZuNull(zellenwert(formatter, zeile, 14)));
        String mandatsreferenzText = zellenwert(formatter, zeile, 15);
        try {
            mitglied.setMandatsreferenz(mandatsreferenzText.isBlank() ? null : Long.parseLong(mandatsreferenzText));
        } catch (NumberFormatException e) {
            fehlerDerZeile.add("Mandatsreferenz \"" + mandatsreferenzText + "\" ist keine Ganzzahl");
        }
        mitglied.setSammellastschrift(leerZuNull(zellenwert(formatter, zeile, 16)));
        mitglied.setNotiz(leerZuNull(zellenwert(formatter, zeile, 17)));

        // Dieselben Regeln, die auch beim Speichern gelten - sonst koennte die Datei als
        // fehlerfrei durchgehen und das Einfuegen trotzdem scheitern.
        try {
            mitgliedService.pruefeUndNormalisiere(mitglied);
        } catch (IllegalArgumentException e) {
            fehlerDerZeile.add(e.getMessage());
        }
        return mitglied;
    }

    private String leerZuNull(String text) {
        return text.isBlank() ? null : text.trim();
    }

    private String zellenwert(DataFormatter formatter, Row zeile, int spalte) {
        Cell zelle = zeile.getCell(spalte);
        return zelle == null ? "" : formatter.formatCellValue(zelle).trim();
    }

    /** Leere Zelle statt "null" in der Tabelle. Dieselbe Kleinigkeit braucht der BerichtService
     * fuer seine PDF-Tabellen - zu wenig, um dafuer eine gemeinsame Klasse zu rechtfertigen. */
    private String wert(String text) {
        return text != null ? text : "";
    }
}
