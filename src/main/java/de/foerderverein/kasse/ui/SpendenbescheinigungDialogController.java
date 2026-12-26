package de.foerderverein.kasse.ui;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import de.foerderverein.kasse.app.AppContext;
import de.foerderverein.kasse.domain.Buchung;
import de.foerderverein.kasse.domain.Datumstext;
import de.foerderverein.kasse.domain.Mitglied;
import de.foerderverein.kasse.domain.Spendenbescheinigung;
import de.foerderverein.kasse.service.SpendenbescheinigungService;

/** Sammelt die Angaben fuer eine Zuwendungsbestaetigung und prueft sie. Das Erzeugen der Datei
 * macht danach die Buchungsansicht, wie bei den Berichten im Hauptmenue: Speicherort waehlen,
 * PDF schreiben, oeffnen.
 *
 * <p>Vorbelegt wird so viel wie moeglich. Die Anschrift kennt eine Buchung nicht, deshalb sucht
 * der Dialog das Mitglied, von dem die Zahlung stammt - zuerst ueber die IBAN des Gegenkontos,
 * sonst ueber den Namen. Findet er keines (Spende eines Nichtmitglieds), bleibt der Name aus dem
 * Gegenkonto stehen und die Anschrift wird eingetippt. */
public class SpendenbescheinigungDialogController {

    private static final DateTimeFormatter DATUM_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final NumberFormat BETRAG_FORMAT = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    private final AppContext ctx;

    @FXML private Label buchungLabel;
    @FXML private TextField nameField;
    @FXML private TextField strasseField;
    @FXML private TextField plzOrtField;
    @FXML private DatePicker tagPicker;
    @FXML private TextField zweckField;
    @FXML private CheckBox aufwandsverzichtBox;
    @FXML private CheckBox keinMitgliedsbeitragBox;
    @FXML private Label hinweisLabel;
    @FXML private Label fehlerLabel;

    private Buchung buchung;
    private SpendenbescheinigungService.Angaben angaben;

    public SpendenbescheinigungDialogController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        DatumsFeld.konfiguriere(tagPicker);
    }

    public void setDaten(Buchung buchung) {
        this.buchung = buchung;
        buchungLabel.setText("Buchung vom " + buchung.getBuchungsdatum().format(DATUM_FORMAT)
                + " über " + BETRAG_FORMAT.format(buchung.getBetragEuro())
                + (buchung.getVerwendungszweck() != null && !buchung.getVerwendungszweck().isBlank()
                        ? " — " + buchung.getVerwendungszweck() : ""));
        tagPicker.setValue(buchung.getBuchungsdatum());
        ctx.vereinService.find().ifPresent(verein -> zweckField.setText(verein.getBeguenstigteZwecke()));

        Mitglied mitglied = findeMitglied(buchung);
        if (mitglied != null) {
            nameField.setText(mitglied.getVollerName());
            strasseField.setText(mitglied.getStrasse());
            plzOrtField.setText((wert(mitglied.getPlz()) + " " + wert(mitglied.getOrt())).trim());
        } else {
            nameField.setText(buchung.getGegenkontoName());
        }

        zeigeFruehereBescheinigungen();
    }

    /** Leer, solange der Nutzer nicht auf "Bescheinigung erstellen…" gegangen ist. */
    public Optional<SpendenbescheinigungService.Angaben> getAngaben() {
        return Optional.ofNullable(angaben);
    }

    /** Zuerst die IBAN - sie ist eindeutig -, sonst der Name des Gegenkontos, der den vollen
     * Namen des Mitglieds enthalten muss. Im Zweifel lieber niemanden vorschlagen als den
     * Falschen: Die Anschrift landet auf einem Steuerdokument. */
    private Mitglied findeMitglied(Buchung buchung) {
        List<Mitglied> mitglieder = ctx.mitgliedService.findAll();
        String iban = normalisiert(buchung.getGegenkontoIban());
        if (!iban.isEmpty()) {
            for (Mitglied mitglied : mitglieder) {
                if (iban.equals(normalisiert(mitglied.getIban()))) {
                    return mitglied;
                }
            }
        }
        String gegenkonto = wert(buchung.getGegenkontoName()).toLowerCase(Locale.GERMAN);
        if (gegenkonto.isBlank()) {
            return null;
        }
        for (Mitglied mitglied : mitglieder) {
            String vorname = wert(mitglied.getVorname()).toLowerCase(Locale.GERMAN);
            String nachname = wert(mitglied.getNachname()).toLowerCase(Locale.GERMAN);
            if (!nachname.isBlank() && gegenkonto.contains(nachname)
                    && (vorname.isBlank() || gegenkonto.contains(vorname))) {
                return mitglied;
            }
        }
        return null;
    }

    /** Wurde fuer diese Buchung schon einmal bescheinigt, steht das als Warnung im Dialog - eine
     * zweite Bescheinigung ueber dieselbe Zahlung ist steuerlich heikel. Verboten wird sie
     * nicht: Eine verlorene Bescheinigung muss sich ersetzen lassen. */
    private void zeigeFruehereBescheinigungen() {
        List<Spendenbescheinigung> frueher = ctx.spendenbescheinigungService.bereitsAusgestellt(buchung.getId());
        if (frueher.isEmpty()) {
            hinweisLabel.setText("");
            return;
        }
        Spendenbescheinigung letzte = frueher.get(0);
        hinweisLabel.setText("Für diese Buchung wurde am " + letzte.getAusgestelltAm().format(DATUM_FORMAT)
                + " bereits eine Bescheinigung für " + letzte.getZuwendender() + " ausgestellt"
                + (frueher.size() > 1 ? " (insgesamt " + frueher.size() + ")" : "")
                + ". Eine weitere ist nur als Ersatz gedacht — es darf nicht zweimal abgesetzt werden.");
    }

    @FXML
    private void onErstellen() {
        fehlerLabel.setText("");
        String name = leer(nameField.getText());
        String strasse = leer(strasseField.getText());
        String plzOrt = leer(plzOrtField.getText());
        String zweck = leer(zweckField.getText());
        // Wie im Mitgliedsdialog: eine Tippeingabe, die der DatePicker noch nicht uebernommen
        // hat, wird hier selbst gelesen - sonst ginge sie beim Klick auf den Knopf verloren.
        LocalDate tag = tagPicker.getValue() != null
                ? tagPicker.getValue() : Datumstext.parse(tagPicker.getEditor().getText());

        if (name.isEmpty() || strasse.isEmpty() || plzOrt.isEmpty()) {
            fehlerLabel.setText("Name und vollständige Anschrift des Zuwendenden gehören auf die Bescheinigung.");
            return;
        }
        if (zweck.isEmpty()) {
            fehlerLabel.setText("Der begünstigte Zweck fehlt - er steht sonst nicht auf der Bescheinigung. "
                    + "Vorbelegt wird er aus den Vereinsdaten.");
            return;
        }
        if (tag == null) {
            fehlerLabel.setText("Der Tag der Zuwendung fehlt oder ist unlesbar (TT.MM.JJJJ).");
            return;
        }

        angaben = new SpendenbescheinigungService.Angaben(buchung, name, strasse, plzOrt, tag,
                aufwandsverzichtBox.isSelected(), keinMitgliedsbeitragBox.isSelected(), zweck);
        schliessen();
    }

    @FXML
    private void onAbbrechen() {
        angaben = null;
        schliessen();
    }

    private void schliessen() {
        ((Stage) nameField.getScene().getWindow()).close();
    }

    private String leer(String text) {
        return text == null ? "" : text.trim();
    }

    private String wert(String text) {
        return text != null ? text : "";
    }

    private String normalisiert(String iban) {
        return iban == null ? "" : iban.replace(" ", "").toUpperCase(Locale.ROOT);
    }
}
