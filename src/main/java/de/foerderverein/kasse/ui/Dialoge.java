package de.foerderverein.kasse.ui;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.util.function.Consumer;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import de.foerderverein.kasse.app.Views;

/** Die immer gleichen Handgriffe der Oberflaeche an einer Stelle: ein modales Fenster oeffnen,
 * eine Fehlermeldung zeigen, eine erzeugte Datei im System oeffnen. Vorher lagen diese
 * Bausteine mehrfach wortgleich in MainController, BuchungenViewController und
 * MitgliederViewController - mit dem Ergebnis, dass sie auseinanderliefen: Nur zwei von
 * fuenfzehn Fenstern bekamen ein Eigentuemerfenster. */
final class Dialoge {

    private Dialoge() {
    }

    /** Oeffnet die FXML-Ansicht als modales Fenster und kehrt erst zurueck, wenn der Anwender es
     * geschlossen hat; geliefert wird der Controller, damit der Aufrufer sein Ergebnis abfragen
     * kann.
     *
     * <p>Der Eigentuemer ist Pflicht und nicht etwa optional: Modality.WINDOW_MODAL sperrt die
     * Fensterhierarchie des Eigentuemers - ohne einen solchen gibt es nichts zu sperren, das
     * Hauptfenster bliebe also trotz "modalem" Dialog bedienbar. Ausserdem erscheint das Fenster
     * nur mit Eigentuemer mittig darueber und kann nicht dahinter geraten. */
    static <C> C zeigeModal(String fxmlRessource, String titel, Window eigentuemer) throws IOException {
        return zeigeModal(fxmlRessource, titel, eigentuemer, null);
    }

    /** Wie oben, aber mit Gelegenheit, den Controller zu befuellen, bevor das Fenster erscheint -
     * die meisten Dialoge bekommen so ihren Datensatz (setDaten, setKonto, ...). Die Vorbereitung
     * muss vor showAndWait laufen, denn danach hat der Anwender das Fenster bereits geschlossen. */
    static <C> C zeigeModal(String fxmlRessource, String titel, Window eigentuemer,
                            Consumer<C> vorbereitung) throws IOException {
        FXMLLoader loader = Views.loader(fxmlRessource);
        Parent root = loader.load();
        C controller = loader.getController();
        if (vorbereitung != null) {
            vorbereitung.accept(controller);
        }
        Stage stage = new Stage();
        stage.initOwner(eigentuemer);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(titel);
        stage.setScene(Views.scene(root));
        stage.showAndWait();
        return controller;
    }

    static void zeigeFehler(String kontext, Exception e) {
        Alert alert = new Alert(Alert.AlertType.ERROR, kontext + ":\n" + e.getMessage());
        alert.setHeaderText("Fehler");
        alert.showAndWait();
    }

    static void zeigeHinweis(String titel, String text) {
        Alert hinweis = new Alert(Alert.AlertType.INFORMATION, text);
        hinweis.setHeaderText(titel);
        hinweis.showAndWait();
    }

    /** Uebergibt die Datei dem Betriebssystem, das sie mit dem passenden Programm oeffnet.
     * Scheitert das, bleibt es dabei: Die Datei ist geschrieben, nur das Anzeigen hat nicht
     * geklappt - dafuer den Anwender mit einer Fehlermeldung zu behelligen, waere unverhaeltnis-
     * maessig, zumal der Dateiname im Speichern-Dialog gerade von ihm selbst kam. */
    static void oeffneDatei(File datei) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(datei);
            }
        } catch (Exception e) {
            // Siehe Methodenkommentar.
        }
    }
}
