package de.foerderverein.kasse.ui;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.prefs.Preferences;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import de.foerderverein.kasse.app.AppContext;
import de.foerderverein.kasse.config.AppConfig;

/** Abfrage der zu verwendenden Datenbankdatei beim Programmstart - laeuft bewusst als reines
 * Java-Fenster ohne FXML: {@link Views#loader} bzw. {@link Views#createController} setzen einen
 * bereits vorhandenen AppContext voraus, den dieser Dialog aber erst erzeugt (siehe zeigeDialog).
 * Nur beim Start relevant - ein Wechsel der Datenbank zur Laufzeit ist bewusst nicht vorgesehen,
 * dafuer wird die Anwendung neu gestartet. */
public final class DatenbankAuswahlDialog {

    private static final Preferences PREFS = Preferences.userNodeForPackage(DatenbankAuswahlDialog.class);

    /** Wie viele zuletzt verwendete Datenbanken die Auswahlliste anbietet. */
    private static final int MAX_EINTRAEGE = 10;

    /** Ein Schluessel je Listenplatz statt einer Zeichenkette mit Trennzeichen - ein Dateipfad
     * darf jedes Zeichen enthalten, ein Trennzeichen waere also nie sicher. */
    private static final String ZULETZT_KEY_PRAEFIX = "zuletztVerwendet.";

    /** Altbestand aus der Zeit vor der Auswahlliste: wird weiter gepflegt und beim ersten Start
     * mit Liste als deren einziger Eintrag uebernommen, damit niemand seinen Pfad verliert. */
    private static final String LETZTER_PFAD_KEY = "letzterDatenbankpfad";

    private DatenbankAuswahlDialog() {
    }

    /** Zeigt den Auswahldialog modal an und liefert den erfolgreich geoeffneten AppContext, oder
     * ein leeres Optional, falls der Nutzer das Fenster geschlossen hat (die Anwendung soll sich
     * in diesem Fall beenden, siehe App.start). */
    public static Optional<AppContext> zeigeDialog() {
        AppContext[] ergebnis = new AppContext[1];

        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Datenbank wählen");

        Label hinweis = new Label("Bitte Datenbankdatei wählen:");

        ComboBox<String> pfadAuswahl = new ComboBox<>();
        pfadAuswahl.getItems().setAll(zuletztVerwendet());
        pfadAuswahl.getSelectionModel().selectFirst();
        pfadAuswahl.setPrefWidth(360);
        pfadAuswahl.setMaxWidth(Double.MAX_VALUE);
        // Lange Pfade schneidet die Auswahl ab; der Tooltip zeigt den vollstaendigen.
        pfadAuswahl.getSelectionModel().selectedItemProperty().addListener((obs, alt, neu) ->
                pfadAuswahl.setTooltip(neu == null ? null : new Tooltip(neu)));
        pfadAuswahl.setTooltip(new Tooltip(pfadAuswahl.getValue()));

        Label fehlerLabel = new Label();
        fehlerLabel.setWrapText(true);
        fehlerLabel.getStyleClass().add("fehler-label");

        Button oeffnenButton = new Button("Öffnen…");
        oeffnenButton.setOnAction(e -> {
            FileChooser chooser = neuerFileChooser(pfadAuswahl.getValue());
            File datei = chooser.showOpenDialog(stage);
            if (datei != null) {
                uebernimm(pfadAuswahl, datei.getAbsolutePath());
                fehlerLabel.setText("");
            }
        });

        Button neueDatenbankButton = new Button("Neue Datenbank…");
        neueDatenbankButton.setOnAction(e -> {
            FileChooser chooser = neuerFileChooser(pfadAuswahl.getValue());
            chooser.setInitialFileName("kasse.db");
            File datei = chooser.showSaveDialog(stage);
            if (datei != null) {
                uebernimm(pfadAuswahl, datei.getAbsolutePath());
                fehlerLabel.setText("");
            }
        });

        Button startenButton = new Button("Starten");
        startenButton.setDefaultButton(true);
        startenButton.setOnAction(e -> {
            fehlerLabel.setText("");
            String gewaehlt = pfadAuswahl.getValue();
            if (gewaehlt == null || gewaehlt.isBlank()) {
                fehlerLabel.setText("Bitte zuerst eine Datenbankdatei wählen.");
                return;
            }
            try {
                Path pfad = Path.of(gewaehlt.trim());
                AppContext context = AppContext.create(pfad);
                merkePfad(pfad.toString());
                ergebnis[0] = context;
                stage.close();
            } catch (Exception ex) {
                fehlerLabel.setText("Datenbank konnte nicht geöffnet werden:\n" + ex.getMessage());
            }
        });

        // Alle drei Knoepfe in einer Reihe: links die beiden, die eine Datei waehlen, rechts
        // abgesetzt "Starten" als die Aktion, die das Fenster verlaesst. Der dehnbare Abstand
        // dazwischen schiebt ihn ans rechte Ende, egal wie breit das Fenster ist.
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox buttonZeile = new HBox(8, oeffnenButton, neueDatenbankButton, abstand, startenButton);
        buttonZeile.setAlignment(Pos.CENTER_LEFT);

        VBox root = new VBox(12, hinweis, pfadAuswahl, fehlerLabel, buttonZeile);
        root.setPadding(new Insets(16));
        VBox.setVgrow(fehlerLabel, Priority.ALWAYS);

        stage.setScene(new Scene(root, 520, 200));
        stage.showAndWait();

        return Optional.ofNullable(ergebnis[0]);
    }

    /** Uebernimmt einen ueber den Dateidialog gewaehlten Pfad in die Auswahl - er steht danach
     * oben in der Liste, auch wenn er noch nie benutzt wurde. Gemerkt wird er erst beim Starten. */
    private static void uebernimm(ComboBox<String> pfadAuswahl, String pfad) {
        pfadAuswahl.getItems().remove(pfad);
        pfadAuswahl.getItems().add(0, pfad);
        pfadAuswahl.getSelectionModel().select(pfad);
    }

    /** Die zuletzt verwendeten Datenbanken fuer die Anzeige, juengste zuerst. Ist noch nichts
     * gemerkt, steht dort der Altbestand bzw. beim allerersten Start der Vorgabepfad - sonst
     * waere die Liste leer und es gaebe nichts zu starten. */
    private static List<String> zuletztVerwendet() {
        List<String> pfade = gespeicherteListe();
        if (pfade.isEmpty()) {
            pfade.add(PREFS.get(LETZTER_PFAD_KEY, AppConfig.databaseFile().toString()));
        }
        return pfade;
    }

    /** Die gemerkten Pfade ohne Ersatzwerte, in Listenreihenfolge und ohne Wiederholungen. */
    private static List<String> gespeicherteListe() {
        List<String> pfade = new ArrayList<>();
        for (int i = 0; i < MAX_EINTRAEGE; i++) {
            String pfad = PREFS.get(ZULETZT_KEY_PRAEFIX + i, null);
            if (pfad != null && !pfad.isBlank() && !pfade.contains(pfad)) {
                pfade.add(pfad);
            }
        }
        return pfade;
    }

    /** Die neue Liste mit diesem Pfad als juengstem Eintrag: schon vorhandene Eintraege ruecken
     * nach, ein bereits enthaltener Pfad wandert nach vorn statt sich zu wiederholen, und der
     * aelteste faellt heraus, sobald mehr als {@code max} zusammenkommen. Bewusst frei von
     * Preferences, damit sich die Regel pruefen laesst, ohne an den Einstellungen des Nutzers zu
     * ruehren (siehe DatenbankAuswahlDialogTest). */
    static List<String> mitNeuemPfadVorn(String pfad, List<String> bisher, int max) {
        List<String> pfade = new ArrayList<>();
        pfade.add(pfad);
        for (String vorhanden : bisher) {
            if (!vorhanden.equals(pfad) && pfade.size() < max) {
                pfade.add(vorhanden);
            }
        }
        return pfade;
    }

    /** Merkt den erfolgreich geoeffneten Pfad als juengsten Eintrag. */
    private static void merkePfad(String pfad) {
        List<String> pfade = mitNeuemPfadVorn(pfad, gespeicherteListe(), MAX_EINTRAEGE);
        for (int i = 0; i < MAX_EINTRAEGE; i++) {
            if (i < pfade.size()) {
                PREFS.put(ZULETZT_KEY_PRAEFIX + i, pfade.get(i));
            } else {
                PREFS.remove(ZULETZT_KEY_PRAEFIX + i);
            }
        }
        PREFS.put(LETZTER_PFAD_KEY, pfad);
    }

    private static FileChooser neuerFileChooser(String aktuellerPfad) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Datenbankdatei wählen");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("SQLite-Datenbank", "*.db"),
                new FileChooser.ExtensionFilter("Alle Dateien", "*.*"));
        File verzeichnis = aktuellerPfad == null || aktuellerPfad.isBlank()
                ? null : new File(aktuellerPfad.trim()).getParentFile();
        chooser.setInitialDirectory(verzeichnis != null && verzeichnis.isDirectory()
                ? verzeichnis : AppConfig.appDir().toFile());
        return chooser;
    }
}
