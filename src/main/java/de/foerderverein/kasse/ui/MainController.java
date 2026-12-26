package de.foerderverein.kasse.ui;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputDialog;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import de.foerderverein.kasse.app.AppContext;
import de.foerderverein.kasse.app.Programm;
import de.foerderverein.kasse.domain.Dateiname;
import de.foerderverein.kasse.domain.Geschaeftsjahr;
import de.foerderverein.kasse.domain.Konto;
import de.foerderverein.kasse.service.MitgliederImportErgebnis;

/** Shell des Hauptfensters: Menueleiste (Einstellungen/Berichte/Post/Daten/Hilfe) und die beiden
 * Hauptansichten (Tabs "Buchungen"/"Mitglieder") als eingebettete fx:include-Ansichten.
 * Die eigentliche Fachlogik lebt in BuchungenViewController und MitgliederViewController -
 * hier nur Menue-Handler und die Koordination zwischen ihnen. */
public class MainController {

    private static final String HANDBUCH_RESSOURCE = "/de/foerderverein/kasse/doc/handbuch.pdf";
    private static final String DRITTANBIETER_RESSOURCE = "/de/foerderverein/kasse/doc/DRITTANBIETER.md";

    private final AppContext ctx;

    @FXML private TabPane tabPane;
    @FXML private MenuItem serienbriefMenuItem;
    @FXML private MenuItem spendenbescheinigungMenuItem;
    @FXML private BuchungenViewController buchungenViewController;
    @FXML private MitgliederViewController mitgliederViewController;

    public MainController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        // Beim Zurueckwechseln zu "Buchungen" koennen sich Kategorien/Mitglieder/Geschaeftsjahre
        // im Mitglieder-Tab oder ueber die Menue-Dialoge geaendert haben.
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, alt, neu) -> {
            if (neu != null && "Buchungen".equals(neu.getText())) {
                buchungenViewController.ladeStammdaten();
                buchungenViewController.ladeGeschaeftsjahrDaten();
            }
        });
        verdrahtePostMenue();
    }

    /** Die beiden oberen Eintraege im Menue "Post" wirken auf die Auswahl in einer der beiden
     * Hauptansichten - genau wie frueher die Knoepfe in deren Werkzeugleisten. Sie sind daher nur
     * waehlbar, wenn der zugehoerige Reiter offen ist und dort das Passende markiert ist.
     * Gebunden statt beim Aufklappen gesetzt, weil die Menueleiste unter macOS nativ laeuft
     * (useSystemMenuBar) und dabei kein zuverlaessiges Ereignis zum Oeffnen liefert. */
    private void verdrahtePostMenue() {
        serienbriefMenuItem.disableProperty().bind(
                reiterOffen("Mitglieder").not()
                        .or(mitgliederViewController.serienbriefMoeglichProperty().not()));
        spendenbescheinigungMenuItem.disableProperty().bind(
                reiterOffen("Buchungen").not()
                        .or(buchungenViewController.spendenbescheinigungMoeglichProperty().not()));
    }

    /** Ob der Reiter mit dieser Beschriftung gerade im Vordergrund steht. */
    private BooleanBinding reiterOffen(String beschriftung) {
        return Bindings.createBooleanBinding(
                () -> {
                    var reiter = tabPane.getSelectionModel().getSelectedItem();
                    return reiter != null && beschriftung.equals(reiter.getText());
                },
                tabPane.getSelectionModel().selectedItemProperty());
    }

    /** Serienbrief an die im Reiter "Mitglieder" ausgewaehlten Empfaenger. */
    @FXML
    private void onSerienbrief() {
        mitgliederViewController.serienbriefErzeugen();
    }

    /** Zuwendungsbestaetigung zur im Reiter "Buchungen" ausgewaehlten Einzahlung. */
    @FXML
    private void onSpendenbescheinigung() {
        buchungenViewController.spendenbescheinigungErstellen();
    }

    /** Das Hauptfenster - Eigentuemer aller von hier geoeffneten Dialoge (siehe
     * Dialoge.zeigeModal). Ueber den TabPane zu holen, weil der Controller selbst keine
     * Stage-Referenz bekommt. */
    private Window fenster() {
        return tabPane.getScene().getWindow();
    }

    @FXML
    private void onVereinsdaten() {
        try {
            Dialoge.zeigeModal("/de/foerderverein/kasse/ui/VereinDialog.fxml", "Vereinsdaten", fenster());
        } catch (Exception e) {
            Dialoge.zeigeFehler("Vereinsdaten konnten nicht geöffnet werden", e);
        }
    }

    @FXML
    private void onKategorien() {
        try {
            Dialoge.zeigeModal("/de/foerderverein/kasse/ui/KategorieDialog.fxml", "Kategorien verwalten", fenster());
        } catch (Exception e) {
            Dialoge.zeigeFehler("Kategorienverwaltung konnte nicht geöffnet werden", e);
        } finally {
            buchungenViewController.ladeStammdaten();
        }
    }

    @FXML
    private void onKontoEinstellungen() {
        try {
            Dialoge.zeigeModal("/de/foerderverein/kasse/ui/KontoDialog.fxml", "Konto-Einstellungen", fenster());
        } catch (Exception e) {
            Dialoge.zeigeFehler("Konto-Einstellungen konnten nicht geöffnet werden", e);
        } finally {
            buchungenViewController.ladeStammdaten();
        }
    }

    @FXML
    private void onGeschaeftsjahre() {
        try {
            Dialoge.zeigeModal("/de/foerderverein/kasse/ui/GeschaeftsjahrDialog.fxml", "Geschäftsjahre verwalten", fenster());
        } catch (Exception e) {
            Dialoge.zeigeFehler("Geschäftsjahr-Verwaltung konnte nicht geöffnet werden", e);
        } finally {
            buchungenViewController.ladeGeschaeftsjahrDaten();
        }
    }

    @FXML
    private void onAktivitaeten() {
        try {
            Dialoge.zeigeModal("/de/foerderverein/kasse/ui/AktivitaetDialog.fxml", "Aktivitäten/Veranstaltungen verwalten", fenster());
        } catch (Exception e) {
            Dialoge.zeigeFehler("Aktivitätenverwaltung konnte nicht geöffnet werden", e);
        } finally {
            buchungenViewController.ladeStammdaten();
        }
    }

    @FXML
    private void onSerienbriefvorlagen() {
        try {
            Dialoge.zeigeModal("/de/foerderverein/kasse/ui/BriefvorlageDialog.fxml", "Serienbriefvorlagen verwalten", fenster());
        } catch (Exception e) {
            Dialoge.zeigeFehler("Serienbriefvorlagen konnten nicht geöffnet werden", e);
        }
    }

    @FXML
    private void onKassenbericht() {
        waehleKontoUndJahr("Kassenbericht", (konto, jahr) -> {
            String dateiname = Dateiname.sicher(jahr.getBezeichnung());
            File datei = waehleZieldatei("Kassenbericht speichern", "Kassenbericht-" + dateiname + ".pdf");
            if (datei == null) {
                return;
            }
            try {
                ctx.berichtService.erstelleKassenbericht(datei.toPath(), konto, jahr);
                Dialoge.oeffneDatei(datei);
            } catch (IOException e) {
                Dialoge.zeigeFehler("Kassenbericht konnte nicht erstellt werden", e);
            }
        });
    }

    /** Alle Buchungen eines Geschaeftsjahres einzeln - erscheint in der Oberflaeche als
     * "Kassenprüfbericht", im Code weiter als Buchungsjournal (siehe
     * BerichtService.erstelleBuchungsjournal). Querformat. */
    @FXML
    private void onBuchungsjournal() {
        waehleKontoUndJahr("Kassenprüfbericht", (konto, jahr) -> {
            String dateiname = Dateiname.sicher(jahr.getBezeichnung());
            File datei = waehleZieldatei("Kassenprüfbericht speichern",
                    "Kassenprüfbericht-" + dateiname + ".pdf");
            if (datei == null) {
                return;
            }
            try {
                ctx.berichtService.erstelleBuchungsjournal(datei.toPath(), konto, jahr);
                Dialoge.oeffneDatei(datei);
            } catch (IOException e) {
                Dialoge.zeigeFehler("Kassenprüfbericht konnte nicht erstellt werden", e);
            }
        });
    }

    private interface BerichtAuftrag {
        void ausfuehren(Konto konto, Geschaeftsjahr jahr);
    }

    /** Fragt Konto und Geschaeftsjahr ab und ruft danach den Bericht auf. Bei nur einem Konto
     * entfaellt die Kontoauswahl; bricht der Nutzer einen Dialog ab, passiert nichts. */
    private void waehleKontoUndJahr(String berichtsname, BerichtAuftrag auftrag) {
        List<Konto> konten = ctx.kontoService.findAll();
        if (konten.isEmpty()) {
            Alert hinweis = new Alert(Alert.AlertType.INFORMATION,
                    "Es ist noch kein Konto angelegt. Bitte zuerst unter \"Einstellungen → Konto-Einstellungen\" ein Konto anlegen.");
            hinweis.setHeaderText("Konto einrichten");
            hinweis.showAndWait();
            return;
        }
        Konto konto = konten.get(0);
        if (konten.size() > 1) {
            ChoiceDialog<Konto> kontoAuswahl = new ChoiceDialog<>(konto, konten);
            kontoAuswahl.setTitle(berichtsname);
            kontoAuswahl.setHeaderText("Für welches Konto soll der Bericht erstellt werden?");
            Optional<Konto> gewaehlt = kontoAuswahl.showAndWait();
            if (gewaehlt.isEmpty()) {
                return;
            }
            konto = gewaehlt.get();
        }

        Optional<Geschaeftsjahr> gewaehltesJahr = waehleGeschaeftsjahr(berichtsname);
        if (gewaehltesJahr.isEmpty()) {
            return;
        }

        auftrag.ausfuehren(konto, gewaehltesJahr.get());
    }

    /** Fragt das Geschaeftsjahr ab. Leer, wenn der Nutzer abbricht oder noch keines angelegt ist -
     * dann steht vorher ein Hinweis, wo es angelegt wird. */
    private Optional<Geschaeftsjahr> waehleGeschaeftsjahr(String berichtsname) {
        List<Geschaeftsjahr> jahre = ctx.geschaeftsjahrService.findAll();
        if (jahre.isEmpty()) {
            Alert hinweis = new Alert(Alert.AlertType.INFORMATION,
                    "Es ist noch kein Geschäftsjahr angelegt. Bitte zuerst unter \"Einstellungen → Geschäftsjahre…\" eines anlegen.");
            hinweis.setHeaderText("Kein Geschäftsjahr vorhanden");
            hinweis.showAndWait();
            return Optional.empty();
        }
        ChoiceDialog<Geschaeftsjahr> jahrAuswahl = new ChoiceDialog<>(jahre.get(0), jahre);
        jahrAuswahl.setTitle(berichtsname);
        jahrAuswahl.setHeaderText("Für welches Geschäftsjahr soll der Bericht erstellt werden?");
        return jahrAuswahl.showAndWait();
    }

    private File waehleZieldatei(String titel, String vorschlag) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(titel);
        fileChooser.setInitialFileName(vorschlag);
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF-Datei", "*.pdf"));
        return fileChooser.showSaveDialog(tabPane.getScene().getWindow());
    }

    @FXML
    private void onSteuerreport() {
        List<Konto> konten = ctx.kontoService.findAll();
        if (konten.isEmpty()) {
            Alert hinweis = new Alert(Alert.AlertType.INFORMATION,
                    "Es ist noch kein Konto angelegt. Bitte zuerst unter \"Einstellungen → Konto-Einstellungen\" ein Konto anlegen.");
            hinweis.setHeaderText("Konto einrichten");
            hinweis.showAndWait();
            return;
        }

        Konto konto = konten.get(0);
        if (konten.size() > 1) {
            ChoiceDialog<Konto> kontoAuswahl = new ChoiceDialog<>(konto, konten);
            kontoAuswahl.setHeaderText("Für welches Konto soll die Einnahmen-Überschuss-Rechnung erstellt werden?");
            Optional<Konto> gewaehlt = kontoAuswahl.showAndWait();
            if (gewaehlt.isEmpty()) {
                return;
            }
            konto = gewaehlt.get();
        }

        TextInputDialog jahrDialog = new TextInputDialog(String.valueOf(java.time.LocalDate.now().getYear()));
        jahrDialog.setTitle("Einnahmen-Überschuss-Rechnung");
        jahrDialog.setHeaderText("Für welches Jahr soll der Bericht erstellt werden?");
        jahrDialog.setContentText("Jahr:");
        Optional<String> eingabe = jahrDialog.showAndWait();
        if (eingabe.isEmpty()) {
            return;
        }

        int jahr;
        try {
            jahr = Integer.parseInt(eingabe.get().trim());
            if (jahr < 2000 || jahr > 2100) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            Alert hinweis = new Alert(Alert.AlertType.ERROR, "Bitte eine gültige vierstellige Jahreszahl eingeben.");
            hinweis.setHeaderText("Ungültiges Jahr");
            hinweis.showAndWait();
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Einnahmen-Überschuss-Rechnung speichern");
        fileChooser.setInitialFileName("Einnahmen-Überschuss-Rechnung-" + jahr + ".pdf");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF-Datei", "*.pdf"));
        File datei = fileChooser.showSaveDialog(tabPane.getScene().getWindow());
        if (datei == null) {
            return;
        }

        try {
            ctx.berichtService.erstelleSteuerreport(datei.toPath(), konto, jahr);
            Dialoge.oeffneDatei(datei);
        } catch (IOException e) {
            Dialoge.zeigeFehler("Einnahmen-Überschuss-Rechnung konnte nicht erstellt werden", e);
        }
    }

    @FXML
    private void onMitgliederlisteExport() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Mitgliederliste speichern");
        fileChooser.setInitialFileName("Mitgliederliste.xlsx");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel-Datei", "*.xlsx"));
        File datei = fileChooser.showSaveDialog(tabPane.getScene().getWindow());
        if (datei == null) {
            return;
        }

        try {
            Path ziel = datei.toPath();
            ctx.mitgliederlisteService.exportiereMitgliederliste(ziel);
            Dialoge.oeffneDatei(datei);
        } catch (IOException e) {
            Dialoge.zeigeFehler("Mitgliederliste konnte nicht exportiert werden", e);
        }
    }

    /** Vor dem Speichern die Frage nach dem Umfang: alle Kontobewegungen oder nur die eines
     * Geschaeftsjahres. Ist noch kein Geschaeftsjahr angelegt, gibt es nichts zu waehlen - dann
     * exportiert der Menuepunkt ohne Rueckfrage alles. */
    @FXML
    private void onKontobewegungenExport() {
        record Umfang(String bezeichnung, Geschaeftsjahr jahr) {
            @Override
            public String toString() {
                return bezeichnung;
            }
        }

        Umfang alle = new Umfang("Alle Kontobewegungen", null);
        Umfang gewaehlt = alle;

        List<Geschaeftsjahr> jahre = ctx.geschaeftsjahrService.findAll();
        if (!jahre.isEmpty()) {
            List<Umfang> auswahl = new ArrayList<>();
            auswahl.add(alle);
            for (Geschaeftsjahr jahr : jahre) {
                auswahl.add(new Umfang(jahr.getBezeichnung(), jahr));
            }
            ChoiceDialog<Umfang> umfangAuswahl = new ChoiceDialog<>(alle, auswahl);
            umfangAuswahl.setTitle("Kontobewegungen exportieren");
            umfangAuswahl.setHeaderText("Alle Kontobewegungen oder nur die eines Geschäftsjahres?");
            Optional<Umfang> antwort = umfangAuswahl.showAndWait();
            if (antwort.isEmpty()) {
                return;
            }
            gewaehlt = antwort.get();
        }

        // Wie bei den Berichten: die Bezeichnung kann alles enthalten, was der Nutzer eingetippt
        // hat - fuer einen Dateinamen muessen die verbotenen Zeichen weichen.
        String vorschlag = gewaehlt.jahr() == null ? "Kontobewegungen.xlsx"
                : "Kontobewegungen-" + Dateiname.sicher(gewaehlt.jahr().getBezeichnung()) + ".xlsx";

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Kontobewegungen speichern");
        fileChooser.setInitialFileName(vorschlag);
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel-Datei", "*.xlsx"));
        File datei = fileChooser.showSaveDialog(tabPane.getScene().getWindow());
        if (datei == null) {
            return;
        }

        try {
            Path ziel = datei.toPath();
            if (gewaehlt.jahr() == null) {
                ctx.kontobewegungenExportService.exportiereAlleBuchungenAlsExcel(ziel);
            } else {
                ctx.kontobewegungenExportService.exportiereBuchungenEinesGeschaeftsjahresAlsExcel(ziel,
                        gewaehlt.jahr());
            }
            Dialoge.oeffneDatei(datei);
        } catch (IOException e) {
            Dialoge.zeigeFehler("Kontobewegungen konnten nicht exportiert werden", e);
        }
    }

    @FXML
    private void onSicherheitskopie() {
        DirectoryChooser directoryChooser = new DirectoryChooser();
        directoryChooser.setTitle("Ordner für die Sicherheitskopie wählen");
        File ordner = directoryChooser.showDialog(tabPane.getScene().getWindow());
        if (ordner == null) {
            return;
        }

        try {
            Path erstellt = ctx.sicherheitskopieService.erstelleSicherheitskopie(ordner.toPath());
            Dialoge.oeffneDatei(erstellt.toFile());
        } catch (IOException e) {
            Dialoge.zeigeFehler("Sicherheitskopie konnte nicht erstellt werden", e);
        }
    }

    /** Kennzahlen zu den Mitgliedern als PDF. Fragt nur das Geschaeftsjahr ab, kein Konto -
     * Mitglieder haengen an keinem. Das Jahr zaehlt fuer die Ein- und Austritte; Mitgliederzahl
     * und Jahresbeitraege bleiben eine Momentaufnahme des Bestands. */
    @FXML
    private void onMitgliederbericht() {
        Optional<Geschaeftsjahr> gewaehltesJahr = waehleGeschaeftsjahr("Mitgliederentwicklung");
        if (gewaehltesJahr.isEmpty()) {
            return;
        }
        Geschaeftsjahr jahr = gewaehltesJahr.get();

        String dateiname = Dateiname.sicher(jahr.getBezeichnung());
        File datei = waehleZieldatei("Mitgliederentwicklung speichern",
                "Mitgliederentwicklung-" + dateiname + ".pdf");
        if (datei == null) {
            return;
        }

        try {
            ctx.berichtService.erstelleMitgliederbericht(datei.toPath(), jahr);
            Dialoge.oeffneDatei(datei);
        } catch (IOException e) {
            Dialoge.zeigeFehler("Mitgliederentwicklung konnte nicht erstellt werden", e);
        }
    }

    /** Alle aktiven Mitglieder mit allen Spalten als PDF - wie die Mitgliederentwicklung ohne
     * Auswahl von Konto und Geschaeftsjahr, die Mitglieder haengen an keinem der beiden. */
    @FXML
    private void onMitgliederuebersicht() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Mitgliederübersicht speichern");
        fileChooser.setInitialFileName("Mitgliederübersicht-" + LocalDate.now() + ".pdf");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF-Datei", "*.pdf"));
        File datei = fileChooser.showSaveDialog(tabPane.getScene().getWindow());
        if (datei == null) {
            return;
        }

        try {
            ctx.berichtService.erstelleMitgliederuebersicht(datei.toPath());
            Dialoge.oeffneDatei(datei);
        } catch (IOException e) {
            Dialoge.zeigeFehler("Mitgliederübersicht konnte nicht erstellt werden", e);
        }
    }

    @FXML
    private void onMitgliederlisteImport() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Mitgliederliste importieren");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel-Datei", "*.xlsx"));
        File datei = fileChooser.showOpenDialog(tabPane.getScene().getWindow());
        if (datei == null) {
            return;
        }

        try {
            MitgliederImportErgebnis ergebnis = ctx.mitgliederlisteService.importiereMitgliederliste(datei.toPath());
            if (!ergebnis.fehler().isEmpty()) {
                // Es wurde nichts geschrieben, die Tabellen muessen also nicht neu geladen werden.
                zeigeImportFehler(ergebnis.fehler());
                return;
            }
            mitgliederViewController.lade();
            buchungenViewController.ladeStammdaten();

            Alert hinweis = new Alert(Alert.AlertType.INFORMATION,
                    ergebnis.importiert() + " Mitglieder importiert.");
            hinweis.setHeaderText("Mitgliederliste importiert");
            hinweis.showAndWait();
        } catch (IOException e) {
            Dialoge.zeigeFehler("Mitgliederliste konnte nicht importiert werden", e);
        }
    }

    /** Die Fehlerliste kann so lang sein wie die Importdatei - daher nicht in den Meldungsrumpf,
     * der den Dialog beliebig hoch werden liesse, sondern in ein scroll- und markierbares
     * Textfeld im aufklappbaren Bereich. */
    private void zeigeImportFehler(List<String> fehler) {
        Alert alert = new Alert(Alert.AlertType.WARNING,
                fehler.size() + " Zeile(n) enthalten Fehler. Es wurde nichts importiert.\n"
                        + "Bitte die Datei korrigieren und erneut importieren.");
        alert.setHeaderText("Import nicht möglich");

        TextArea details = new TextArea(String.join("\n", fehler));
        details.setEditable(false);
        details.setWrapText(true);
        details.setPrefRowCount(12);
        details.setPrefColumnCount(60);
        details.setMaxWidth(Double.MAX_VALUE);
        details.setMaxHeight(Double.MAX_VALUE);
        alert.getDialogPane().setExpandableContent(details);
        alert.getDialogPane().setExpanded(true);
        // Lange Meldungen sollen sich durch Aufziehen des Fensters lesbar machen lassen; das
        // Textfeld waechst dank maxWidth/maxHeight mit.
        alert.setResizable(true);
        alert.showAndWait();
    }

    /** Oeffnet die erzeugte Datei bequemlichkeitshalber im Standardprogramm - schlaegt das fehl
     * (z. B. kein Desktop-Support), ist das kein Fehler, die Datei liegt trotzdem am Zielort. */
    /** Zeigt das mitgelieferte Nutzerhandbuch im PDF-Betrachter des Systems. Das PDF liegt als
     * Ressource im Jar (erzeugt aus docs/handbuch.md, siehe HandbuchPdf) und wird dafuer in eine
     * temporaere Datei geschrieben - aus dem Jar heraus laesst sich nichts oeffnen. Bewusst die
     * mitgelieferte Fassung statt eines Links auf GitHub: die Anwendung soll ohne Internet
     * auskommen, und die mitgelieferte Fassung passt immer zur installierten Version. */
    @FXML
    private void onHandbuch() {
        oeffneMitgelieferteDatei(HANDBUCH_RESSOURCE, "Nutzerhandbuch-Sterntaler", ".pdf",
                "Dieser Programmstand enthält kein Handbuch.");
    }

    /** Programmname, Fassung, Urheber und Lizenz - und auf Wunsch die Hinweise zu den
     * mitgelieferten Fremdbibliotheken. Wer nur das fertige Paket herunterlaedt, sieht weder
     * die README noch die Dateien im Quellverzeichnis; dieser Dialog ist fuer ihn der einzige
     * Weg zu den Lizenzangaben. */
    @FXML
    private void onUeber() {
        ButtonType hinweise = new ButtonType("Drittanbieter-Hinweise…", ButtonBar.ButtonData.HELP_2);
        Alert ueber = new Alert(Alert.AlertType.INFORMATION,
                "Fassung " + Programm.FASSUNG + "\n\n"
                        + "Copyright (c) 2026 Bastian Baranski\n"
                        + "Lizenz: MIT – der vollständige Text steht in der Datei LICENSE.\n\n"
                        + "Entwickelt mit Claude Code; die fachlichen Entscheidungen und die"
                        + " Verantwortung für das Ergebnis liegen beim Autor.\n\n"
                        + "Die Nutzung erfolgt auf eigene Gefahr. Für die Richtigkeit der erzeugten"
                        + " Berichte, Salden und Exporte wird keine Gewähr übernommen; bitte prüfen"
                        + " Sie die Zahlen vor jeder Verwendung.\n\n"
                        + "Das Programm verwendet freie Fremdbibliotheken. Deren Lizenzen sind in"
                        + " DRITTANBIETER.md aufgeführt.",
                hinweise, ButtonType.CLOSE);
        ueber.setTitle("Über " + Programm.NAME);
        ueber.setHeaderText(Programm.NAME);
        if (ueber.showAndWait().orElse(ButtonType.CLOSE) == hinweise) {
            // Endung .txt statt .md: Fuer .md hat vor allem Windows haeufig keine Zuordnung,
            // und oeffneDatei meldet einen gescheiterten Aufruf bewusst nicht.
            oeffneMitgelieferteDatei(DRITTANBIETER_RESSOURCE, "Drittanbieter-Hinweise-Sterntaler",
                    ".txt", "Dieser Programmstand enthält die Hinweise nicht.");
        }
    }

    /** Schreibt eine im Jar mitgelieferte Datei in eine temporaere Datei und uebergibt sie dem
     * System - aus dem Jar heraus laesst sich nichts oeffnen. */
    private void oeffneMitgelieferteDatei(String ressource, String praefix, String endung,
                                           String fehlendText) {
        try (InputStream quelle = getClass().getResourceAsStream(ressource)) {
            if (quelle == null) {
                Alert hinweis = new Alert(Alert.AlertType.INFORMATION, fehlendText);
                hinweis.setHeaderText("Nicht verfügbar");
                hinweis.showAndWait();
                return;
            }
            Path ziel = Files.createTempFile(praefix, endung);
            Files.copy(quelle, ziel, StandardCopyOption.REPLACE_EXISTING);
            ziel.toFile().deleteOnExit();
            Dialoge.oeffneDatei(ziel.toFile());
        } catch (IOException e) {
            Dialoge.zeigeFehler("Datei konnte nicht geöffnet werden", e);
        }
    }


}
