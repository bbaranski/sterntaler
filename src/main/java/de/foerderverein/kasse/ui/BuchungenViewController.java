package de.foerderverein.kasse.ui;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.ComboBoxTableCell;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.converter.DefaultStringConverter;

import de.foerderverein.kasse.app.AppContext;
import de.foerderverein.kasse.app.Views;
import de.foerderverein.kasse.domain.Aktivitaet;
import de.foerderverein.kasse.domain.Beleg;
import de.foerderverein.kasse.domain.Buchung;
import de.foerderverein.kasse.domain.Geschaeftsjahr;
import de.foerderverein.kasse.domain.Kategorie;
import de.foerderverein.kasse.domain.Konto;
import de.foerderverein.kasse.domain.Verein;
import de.foerderverein.kasse.service.SpendenbescheinigungService;

/** Ansicht "Buchungen" (Kontoverwaltung) - die Hauptansicht der Anwendung. Wird als Tab in
 * MainView.fxml eingebettet; Kategorien-/Konto-/Geschaeftsjahr-Verwaltung sowie Berichte und
 * Exporte werden ueber die Menueleiste der Shell (MainController) angestossen, die nach
 * Aenderungen ladeStammdaten()/ladeGeschaeftsjahrDaten() hier aufruft. */
public class BuchungenViewController {

    private final AppContext ctx;
    private final ObservableList<Buchung> buchungen = FXCollections.observableArrayList();
    private final ObservableList<Kategorie> kategorienFuerAuswahl = FXCollections.observableArrayList();
    private final ObservableList<Aktivitaet> aktivitaetenFuerAuswahl = FXCollections.observableArrayList();
    private final ObservableList<Geschaeftsjahr> geschaeftsjahreFuerAuswahl = FXCollections.observableArrayList();

    /** Markiert Zellen der Spalte "Rechnungsnummer", in denen die Angabe fehlt, obwohl sie
     * gebraucht wird (siehe Buchung.fehlendeRechnungsnummer()); Einfaerbung in styles.css. */
    private static final PseudoClass RECHNUNGSNUMMER_FEHLT =
            PseudoClass.getPseudoClass("rechnungsnummer-fehlt");

    /** Sentinel fuer den Eintrag "(automatisch)" im Geschaeftsjahr-Dropdown: hebt eine feste
     * Zuordnung wieder auf, sodass erneut das Buchungsdatum entscheidet. */
    private static final Geschaeftsjahr AUTOMATISCH = automatischEintrag();
    private Map<Long, Kategorie> kategorienById = new HashMap<>();
    private Map<Long, Konto> kontenById = new HashMap<>();
    private Map<Long, Aktivitaet> aktivitaetenById = new HashMap<>();
    private Map<Long, Beleg> belegeByBuchungId = new HashMap<>();
    private List<Geschaeftsjahr> geschaeftsjahre = List.of();
    private Map<Long, Geschaeftsjahr> geschaeftsjahrByBuchungId = Map.of();
    private Map<Long, Long> laufendeSalden = Map.of();

    @FXML private TableView<Buchung> buchungenTable;
    @FXML private TableColumn<Buchung, LocalDate> datumColumn;
    @FXML private TableColumn<Buchung, Geschaeftsjahr> geschaeftsjahrColumn;
    @FXML private TableColumn<Buchung, String> kontoauszugColumn;
    @FXML private TableColumn<Buchung, Long> betragColumn;
    @FXML private TableColumn<Buchung, Long> saldoColumn;
    @FXML private TableColumn<Buchung, Kategorie> kategorieColumn;
    @FXML private TableColumn<Buchung, Aktivitaet> aktivitaetColumn;
    @FXML private TableColumn<Buchung, String> verwendungszweckColumn;
    @FXML private TableColumn<Buchung, String> gegenkontoColumn;
    @FXML private TableColumn<Buchung, String> quelleColumn;
    @FXML private TableColumn<Buchung, String> rechnungsnummerColumn;
    @FXML private TableColumn<Buchung, Buchung> belegColumn;
    @FXML private TableColumn<Buchung, String> kontoColumn;
    @FXML private TableColumn<Buchung, LocalDate> wertstellungColumn;
    @FXML private TableColumn<Buchung, String> waehrungColumn;
    @FXML private TableColumn<Buchung, String> gegenkontoIbanColumn;
    @FXML private TableColumn<Buchung, String> storniertColumn;
    @FXML private TableColumn<Buchung, String> erstelltVonColumn;
    @FXML private TableColumn<Buchung, LocalDateTime> erstelltAmColumn;
    @FXML private TableColumn<Buchung, LocalDateTime> geaendertAmColumn;
    @FXML private TableColumn<Buchung, String> hbciHashColumn;
    @FXML private TableColumn<Buchung, Long> idColumn;
    @FXML private Button bearbeitenButton;
    @FXML private Button stornierenButton;
    @FXML private Button verlaufButton;
    @FXML private Button spendenbescheinigungButton;
    @FXML private Label statusLabel;
    @FXML private TextField suchFeld;
    @FXML private Button suchZurueckButton;
    @FXML private Button suchWeiterButton;
    @FXML private Label suchTrefferLabel;

    private static final DateTimeFormatter DATUM_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter ZEITPUNKT_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final NumberFormat BETRAG_FORMAT = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    public BuchungenViewController(AppContext ctx) {
        this.ctx = ctx;
    }

    @FXML
    private void initialize() {
        datumColumn.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue().getBuchungsdatum()));
        datumColumn.setCellFactory(SpaltenFormat.datumZelle(DATUM_FORMAT));
        geschaeftsjahrColumn.setCellValueFactory(cd ->
                new ReadOnlyObjectWrapper<>(geschaeftsjahrByBuchungId.get(cd.getValue().getId())));
        geschaeftsjahrColumn.setCellFactory(col -> geschaeftsjahrZelle());
        geschaeftsjahrColumn.setOnEditCommit(event -> {
            Buchung b = event.getRowValue();
            Long alt = b.getGeschaeftsjahrId();
            Geschaeftsjahr neu = event.getNewValue();
            b.setGeschaeftsjahrId(neu == null || neu == AUTOMATISCH ? null : neu.getId());
            try {
                ctx.buchungService.aktualisiere(b);
                // Nicht nur refresh(): durch das Umhaengen aendert sich die Saldo-Kette beider
                // betroffener Geschaeftsjahre, nicht bloß die Anzeige dieser einen Zeile.
                ladeGeschaeftsjahrDaten();
            } catch (IllegalStateException e) {
                b.setGeschaeftsjahrId(alt);
                zeigeFehler("Geschäftsjahr konnte nicht geändert werden", e);
                buchungenTable.refresh();
            }
        });
        kontoauszugColumn.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().getKontoauszug()));
        kontoauszugColumn.setCellFactory(TextFieldTableCell.forTableColumn());
        kontoauszugColumn.setOnEditCommit(event -> {
            Buchung b = event.getRowValue();
            String alt = b.getKontoauszug();
            b.setKontoauszug(event.getNewValue());
            try {
                ctx.buchungService.aktualisiere(b);
            } catch (IllegalStateException e) {
                b.setKontoauszug(alt);
                zeigeFehler("Kontoauszug konnte nicht geaendert werden", e);
            }
            buchungenTable.refresh();
        });
        betragColumn.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue().getBetragCent()));
        betragColumn.setCellFactory(SpaltenFormat.betragCentZelle(BETRAG_FORMAT));
        saldoColumn.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(laufendeSalden.get(cd.getValue().getId())));
        saldoColumn.setCellFactory(SpaltenFormat.betragCentZelle(BETRAG_FORMAT));
        kategorieColumn.setCellValueFactory(cd ->
                new ReadOnlyObjectWrapper<>(kategorienById.get(cd.getValue().getKategorieId())));
        kategorieColumn.setCellFactory(col -> kategorieZelle());
        kategorieColumn.setOnEditCommit(event -> {
            Buchung b = event.getRowValue();
            Long alt = b.getKategorieId();
            Kategorie neu = event.getNewValue();
            b.setKategorieId(neu != null ? neu.getId() : null);
            try {
                ctx.buchungService.aktualisiere(b);
            } catch (IllegalStateException e) {
                b.setKategorieId(alt);
                zeigeFehler("Kategorie konnte nicht geaendert werden", e);
            }
            buchungenTable.refresh();
        });

        aktivitaetColumn.setCellValueFactory(cd ->
                new ReadOnlyObjectWrapper<>(aktivitaetenById.get(cd.getValue().getAktivitaetId())));
        aktivitaetColumn.setCellFactory(ComboBoxTableCell.forTableColumn(aktivitaetenFuerAuswahl));
        aktivitaetColumn.setOnEditCommit(event -> {
            Buchung b = event.getRowValue();
            Long alt = b.getAktivitaetId();
            Aktivitaet neu = event.getNewValue();
            b.setAktivitaetId(neu != null ? neu.getId() : null);
            try {
                ctx.buchungService.aktualisiere(b);
            } catch (IllegalStateException e) {
                b.setAktivitaetId(alt);
                zeigeFehler("Aktivität konnte nicht geändert werden", e);
            }
            buchungenTable.refresh();
        });
        verwendungszweckColumn.setCellValueFactory(cd ->
                new ReadOnlyStringWrapper(cd.getValue().getVerwendungszweck()));
        gegenkontoColumn.setCellValueFactory(cd ->
                new ReadOnlyStringWrapper(cd.getValue().getGegenkontoName()));
        quelleColumn.setCellValueFactory(cd ->
                new ReadOnlyStringWrapper(cd.getValue().getQuelle().name()));

        rechnungsnummerColumn.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().getRechnungsnummer()));
        rechnungsnummerColumn.setCellFactory(col -> rechnungsnummerZelle());
        rechnungsnummerColumn.setOnEditCommit(event -> {
            Buchung b = event.getRowValue();
            String alt = b.getRechnungsnummer();
            b.setRechnungsnummer(event.getNewValue());
            try {
                ctx.buchungService.aktualisiere(b);
            } catch (IllegalStateException e) {
                b.setRechnungsnummer(alt);
                zeigeFehler("Rechnungsnummer konnte nicht geaendert werden", e);
            }
            buchungenTable.refresh();
        });

        belegColumn.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue()));
        belegColumn.setCellFactory(col -> new TableCell<Buchung, Buchung>() {
            private final Button hochladenButton = new Button("Hochladen…");
            private final Button oeffnenButton = new Button("Öffnen");
            private final Button ersetzenButton = new Button("Ersetzen…");
            private final Button entfernenButton = new Button("Entfernen");
            private final HBox ohneBelegBox = new HBox(hochladenButton);
            private final HBox mitBelegBox = new HBox(4, oeffnenButton, ersetzenButton, entfernenButton);
            {
                hochladenButton.setOnAction(e -> hochladeDialog(getItem(), false));
                ersetzenButton.setOnAction(e -> hochladeDialog(getItem(), true));
                oeffnenButton.setOnAction(e -> oeffneVorhandenenBeleg(getItem()));
                entfernenButton.setOnAction(e -> entferneBeleg(getItem()));
            }

            @Override
            protected void updateItem(Buchung buchung, boolean empty) {
                super.updateItem(buchung, empty);
                if (empty || buchung == null) {
                    setGraphic(null);
                    return;
                }
                boolean rechnungsnummerFehlt = buchung.getRechnungsnummer() == null
                        || buchung.getRechnungsnummer().isBlank();
                hochladenButton.setDisable(rechnungsnummerFehlt);
                ersetzenButton.setDisable(rechnungsnummerFehlt);
                Tooltip tooltip = rechnungsnummerFehlt
                        ? new Tooltip("Bitte zuerst eine Rechnungsnummer erfassen.") : null;
                hochladenButton.setTooltip(tooltip);
                ersetzenButton.setTooltip(tooltip);
                if (belegeByBuchungId.containsKey(buchung.getId())) {
                    setGraphic(mitBelegBox);
                } else {
                    setGraphic(ohneBelegBox);
                }
            }
        });

        kontoColumn.setCellValueFactory(cd -> {
            Konto k = kontenById.get(cd.getValue().getKontoId());
            return new ReadOnlyStringWrapper(k != null ? k.getBezeichnung() : "");
        });
        wertstellungColumn.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue().getWertstellung()));
        wertstellungColumn.setCellFactory(SpaltenFormat.datumZelle(DATUM_FORMAT));
        waehrungColumn.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().getWaehrung()));
        gegenkontoIbanColumn.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().getGegenkontoIban()));
        storniertColumn.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().isStorniert() ? "Ja" : ""));
        erstelltVonColumn.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().getErstelltVon()));
        erstelltAmColumn.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue().getErstelltAm()));
        erstelltAmColumn.setCellFactory(SpaltenFormat.zeitpunktZelle(ZEITPUNKT_FORMAT));
        geaendertAmColumn.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue().getGeaendertAm()));
        geaendertAmColumn.setCellFactory(SpaltenFormat.zeitpunktZelle(ZEITPUNKT_FORMAT));
        hbciHashColumn.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().getHbciImportHash()));
        idColumn.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue().getId()));

        SpaltenKonfiguration.wiederherstellen(buchungenTable, "buchungen");

        // Ein Sortierklick muss das Neuladen ueberleben - nach jeder Inline-Aenderung laeuft
        // ladeBuchungen(), und ohne diese Zwischenschicht setzt buchungen.setAll(...) die Zeilen
        // auf die Reihenfolge aus der Datenbank zurueck, obwohl der Sortierpfeil stehen bleibt.
        // Dieselbe Loesung wie in der Mitgliederansicht.
        SortedList<Buchung> sortierteAnsicht = new SortedList<>(buchungen);
        sortierteAnsicht.comparatorProperty().bind(buchungenTable.comparatorProperty());
        buchungenTable.setItems(sortierteAnsicht);
        // Standardsortierung bei jedem Start: ID absteigend, neueste Buchungen also oben. Die
        // Spalte ist standardmaessig ausgeblendet (siehe FXML) - sortiert wird trotzdem nach ihr.
        // Bewusst nicht gespeichert, eine manuelle Sortierung gilt nur fuer die laufende Sitzung.
        idColumn.setSortType(TableColumn.SortType.DESCENDING);
        buchungenTable.getSortOrder().setAll(idColumn);
        buchungenTable.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(Buchung item, boolean empty) {
                super.updateItem(item, empty);
                pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("storniert"),
                        !empty && item != null && item.isStorniert());
            }
        });
        // Bearbeiten/Stornieren bleiben absichtlich dauerhaft deaktiviert (siehe FXML) - Buchungen
        // sollen nicht mehr manuell erstellt oder geaendert werden koennen, die Funktionalitaet
        // selbst (onBearbeiten/onStornieren/BuchungService) bleibt aber unangetastet bestehen.
        buchungenTable.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            verlaufButton.setDisable(sel == null);
            // Bescheinigt wird nur, was tatsaechlich eingegangen ist: eine Einzahlung, die nicht
            // storniert wurde. Eine Ausgabe oder eine stornierte Zahlung gibt es steuerlich nicht.
            spendenbescheinigungButton.setDisable(sel == null || sel.getBetragCent() <= 0 || sel.isStorniert());
        });

        new TabellenSuche<>(buchungenTable, suchFeld, suchWeiterButton, suchZurueckButton, suchTrefferLabel,
                this::suchfelderFuer);

        ladeStammdaten();
        ladeBuchungen();

        Platform.runLater(this::pruefeKontoVorhanden);
    }

    void pruefeKontoVorhanden() {
        if (kontenById.isEmpty()) {
            Alert hinweis = new Alert(Alert.AlertType.INFORMATION,
                    "Es ist noch kein Konto angelegt. Bitte zuerst unter \"Einstellungen → Konto-Einstellungen\" ein Konto anlegen.");
            hinweis.setHeaderText("Konto einrichten");
            hinweis.showAndWait();
        }
    }

    /** Wird von der Shell (MainController) nach Aenderungen an Kategorien/Konto
     * (Menue-Dialoge) sowie beim Zurueckwechseln in diesen Tab aufgerufen. */
    public void ladeStammdaten() {
        // Alle Kategorien (auch deaktivierte) fuer die Anzeige bereits vergebener Zuordnungen,
        // aber nur aktive zur Auswahl in Buchungsdialog/HBCI-Import (siehe kategorienAktiv()).
        kategorienById = new HashMap<>();
        for (Kategorie k : ctx.kategorieService.findAll()) {
            kategorienById.put(k.getId(), k);
        }
        kontenById = new HashMap<>();
        for (Konto k : ctx.kontoService.findAll()) {
            kontenById.put(k.getId(), k);
        }
        aktivitaetenById = new HashMap<>();
        for (Aktivitaet a : ctx.aktivitaetService.findAll()) {
            aktivitaetenById.put(a.getId(), a);
        }

        // Haelt die Dropdown-Optionen der inline editierbaren Tabellenspalten aktuell.
        kategorienFuerAuswahl.setAll(KategorieAuswahl.alsAuswahlListe(kategorienAktiv()));
        aktivitaetenFuerAuswahl.setAll(AktivitaetAuswahl.alsAuswahlListe(aktivitaetenAktiv()));
        buchungenTable.refresh();
    }

    /** Wird von der Shell nach Aenderungen an Geschaeftsjahren aufgerufen. */
    public void ladeGeschaeftsjahrDaten() {
        geschaeftsjahre = ctx.geschaeftsjahrService.findAll();
        Map<Long, Geschaeftsjahr> zuordnung = new HashMap<>();
        for (Buchung b : buchungen) {
            ctx.geschaeftsjahrService.findeFuer(b, geschaeftsjahre)
                    .ifPresent(g -> zuordnung.put(b.getId(), g));
        }
        geschaeftsjahrByBuchungId = zuordnung;
        List<Geschaeftsjahr> auswahl = new ArrayList<>();
        auswahl.add(AUTOMATISCH);
        auswahl.addAll(geschaeftsjahre);
        geschaeftsjahreFuerAuswahl.setAll(auswahl);
        laufendeSalden = ctx.geschaeftsjahrService.berechneLaufendeSalden(buchungen, geschaeftsjahre);
        buchungenTable.refresh();
    }

    /** Fester Satz durchsuchter Felder fuer die Buchungen-Suche - bewusst unabhaengig von der
     * aktuellen Spaltensichtbarkeit (siehe TabellenSuche), damit das Suchergebnis vorhersehbar
     * bleibt. */
    private List<String> suchfelderFuer(Buchung b) {
        Kategorie kategorie = kategorienById.get(b.getKategorieId());
        Konto konto = kontenById.get(b.getKontoId());
        Aktivitaet aktivitaet = aktivitaetenById.get(b.getAktivitaetId());
        return List.of(
                b.getVerwendungszweck() != null ? b.getVerwendungszweck() : "",
                b.getGegenkontoName() != null ? b.getGegenkontoName() : "",
                kategorie != null ? kategorie.getName() : "",
                konto != null ? konto.getBezeichnung() : "",
                aktivitaet != null ? aktivitaet.getName() : "",
                b.getKontoauszug() != null ? b.getKontoauszug() : "",
                b.getRechnungsnummer() != null ? b.getRechnungsnummer() : "",
                BETRAG_FORMAT.format(b.getBetragEuro()),
                b.getBuchungsdatum().format(DATUM_FORMAT));
    }

    private List<Kategorie> kategorienAktiv() {
        return kategorienById.values().stream().filter(Kategorie::isAktiv)
                .sorted(Comparator.comparing(Kategorie::getBereich).thenComparing(Kategorie::getName))
                .toList();
    }

    /** Eigene TableCell statt ComboBoxTableCell.forTableColumn(...), da diese eingebaute Zelle
     * keine Anpassung der Dropdown-Darstellung erlaubt (kein Zugriff auf die intern verwaltete
     * ComboBox) - hier aber gebraucht, um Bereich-Kopfzeilen anzuzeigen (siehe KategorieAuswahl). */
    private static Geschaeftsjahr automatischEintrag() {
        Geschaeftsjahr automatisch = new Geschaeftsjahr();
        automatisch.setBezeichnung("(automatisch)");
        return automatisch;
    }

    /** Dropdown-Zelle fuer das Geschaeftsjahr - nach demselben Muster wie kategorieZelle().
     * Angezeigt wird stets das effektive Jahr; eine ausdrueckliche Zuordnung, die vom
     * Buchungsdatum abweicht, wird kursiv hervorgehoben, damit erkennbar bleibt, wo von der
     * automatischen Zuordnung abgewichen wurde. */
    private TableCell<Buchung, Geschaeftsjahr> geschaeftsjahrZelle() {
        return new TableCell<>() {
            private final ComboBox<Geschaeftsjahr> comboBox = new ComboBox<>(geschaeftsjahreFuerAuswahl);
            {
                comboBox.setMaxWidth(Double.MAX_VALUE);
                // setOnAction statt valueProperty-Listener - siehe Begruendung in kategorieZelle().
                comboBox.setOnAction(event -> {
                    if (isEditing()) {
                        commitEdit(comboBox.getValue());
                    }
                });
            }

            @Override
            public void startEdit() {
                if (!isEditable() || !getTableView().isEditable() || !getTableColumn().isEditable()) {
                    return;
                }
                super.startEdit();
                comboBox.setValue(getItem());
                setText(null);
                setGraphic(comboBox);
                comboBox.requestFocus();
                Platform.runLater(comboBox::show);
            }

            @Override
            public void cancelEdit() {
                super.cancelEdit();
                zeigeText(getItem());
                setGraphic(null);
            }

            @Override
            protected void updateItem(Geschaeftsjahr item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                    setGraphic(null);
                    setStyle("");
                } else if (isEditing()) {
                    comboBox.setValue(item);
                    setText(null);
                    setGraphic(comboBox);
                } else {
                    zeigeText(item);
                    setGraphic(null);
                }
            }

            private void zeigeText(Geschaeftsjahr item) {
                setText(item == null ? "" : item.getBezeichnung());
                Buchung zeile = getTableRow() != null ? getTableRow().getItem() : null;
                boolean festZugeordnet = zeile != null && zeile.getGeschaeftsjahrId() != null;
                setStyle(festZugeordnet ? "-fx-font-style: italic;" : "");
            }
        };
    }

    private TableCell<Buchung, Kategorie> kategorieZelle() {
        return new TableCell<>() {
            private final ComboBox<Kategorie> comboBox = new ComboBox<>(kategorienFuerAuswahl);
            {
                KategorieAuswahl.konfiguriere(comboBox);
                comboBox.setMaxWidth(Double.MAX_VALUE);
                // setOnAction statt eines valueProperty-Listeners: Action-Events feuern nur bei
                // echter Nutzerauswahl (Klick in der Liste/Enter), nicht bei einem programmatischen
                // setValue(...) - genau das brauchen wir hier, da startEdit() den aktuellen Wert per
                // setValue(...) vorbelegt und das sonst sofort einen ungewollten Commit ausloesen
                // wuerde (setValue selbst zaehlt fuer einen valueProperty-Listener als Aenderung).
                comboBox.setOnAction(event -> {
                    if (isEditing()) {
                        commitEdit(comboBox.getValue());
                    }
                });
            }

            @Override
            public void startEdit() {
                if (!isEditable() || !getTableView().isEditable() || !getTableColumn().isEditable()) {
                    return;
                }
                super.startEdit();
                comboBox.setValue(getItem());
                setText(null);
                setGraphic(comboBox);
                // Muss verzoegert erfolgen: unmittelbar nach setGraphic(...) ist die ComboBox noch
                // nicht vollstaendig im Scene-Graph verankert, show() haette dann keine Wirkung
                // oder platziert das Popup falsch. Erwartetes Verhalten wie beim zuvor genutzten
                // ComboBoxTableCell, das den Dropdown-Vorschlag beim Editier-Start sofort oeffnet.
                comboBox.requestFocus();
                Platform.runLater(comboBox::show);
            }

            @Override
            public void cancelEdit() {
                super.cancelEdit();
                setText(getItem() == null ? "" : getItem().getName());
                setGraphic(null);
            }

            @Override
            protected void updateItem(Kategorie item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                    setGraphic(null);
                } else if (isEditing()) {
                    comboBox.setValue(item);
                    setText(null);
                    setGraphic(comboBox);
                } else {
                    setText(item == null ? "" : item.getName());
                    setGraphic(null);
                }
            }
        };
    }

    /** Wie eine gewoehnliche Textfeld-Zelle, faerbt aber zusaetzlich fehlende Rechnungsnummern
     * ein. Die Pruefung braucht die ganze Buchung (Betrag, Gegenkonto, Storno-Status) und damit
     * die Zeile - der Spaltenwert allein genuegt nicht. */
    private TableCell<Buchung, String> rechnungsnummerZelle() {
        return new TextFieldTableCell<>(new DefaultStringConverter()) {
            @Override
            public void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                // getTableRow() ist beim ersten Aufbau kurzzeitig null, daher die Pruefung.
                Buchung buchung = empty || getTableRow() == null ? null : getTableRow().getItem();
                pseudoClassStateChanged(RECHNUNGSNUMMER_FEHLT,
                        buchung != null && buchung.fehlendeRechnungsnummer());
            }
        };
    }

    private List<Aktivitaet> aktivitaetenAktiv() {
        return aktivitaetenById.values().stream().filter(Aktivitaet::isAktiv).toList();
    }

    private void ladeBuchungen() {
        buchungen.setAll(ctx.buchungService.findAll());
        belegeByBuchungId = ctx.belegService.findAll();
        statusLabel.setText(buchungen.size() + " Buchungen");
        ladeGeschaeftsjahrDaten();
    }

    private void hochladeDialog(Buchung buchung, boolean ersetzen) {
        if (buchung == null) {
            return;
        }
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(ersetzen ? "Beleg ersetzen" : "Beleg hochladen");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("PDF/JPG-Datei", "*.pdf", "*.jpg", "*.jpeg"));
        File datei = fileChooser.showOpenDialog(buchungenTable.getScene().getWindow());
        if (datei == null) {
            return;
        }
        try {
            Beleg beleg = ctx.belegService.hochladen(buchung, datei);
            belegeByBuchungId.put(buchung.getId(), beleg);
            buchungenTable.refresh();
        } catch (IllegalArgumentException | IllegalStateException e) {
            zeigeFehler("Beleg konnte nicht hochgeladen werden", e);
        } catch (IOException e) {
            zeigeFehler("Beleg konnte nicht gelesen werden", e);
        }
    }

    private void oeffneVorhandenenBeleg(Buchung buchung) {
        if (buchung == null) {
            return;
        }
        ctx.belegService.findByBuchungId(buchung.getId()).ifPresentOrElse(
                this::oeffneBeleg,
                () -> zeigeFehler("Beleg konnte nicht geoeffnet werden",
                        new IllegalStateException("Kein Beleg vorhanden")));
    }

    private void entferneBeleg(Buchung buchung) {
        if (buchung == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Beleg zu dieser Buchung entfernen? Die Datei wird dabei unwiderruflich geloescht.",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText("Beleg entfernen");
        if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            ctx.belegService.entfernen(buchung.getId());
            belegeByBuchungId.remove(buchung.getId());
            buchungenTable.refresh();
        }
    }

    private void oeffneBeleg(Beleg beleg) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(ctx.belegService.pfadZuDatei(beleg).toFile());
            }
        } catch (IOException e) {
            zeigeFehler("Beleg konnte nicht geoeffnet werden", e);
        }
    }

    @FXML
    private void onNeueBuchung() {
        if (kontenById.isEmpty()) {
            pruefeKontoVorhanden();
            return;
        }
        BuchungDialogController controller = openBuchungDialog(null);
        if (controller != null && controller.isGespeichert()) {
            ladeBuchungen();
        }
    }

    @FXML
    private void onBearbeiten() {
        Buchung ausgewaehlt = buchungenTable.getSelectionModel().getSelectedItem();
        if (ausgewaehlt == null) {
            return;
        }
        BuchungDialogController controller = openBuchungDialog(ausgewaehlt);
        if (controller != null && controller.isGespeichert()) {
            ladeBuchungen();
        }
    }

    @FXML
    private void onStornieren() {
        Buchung ausgewaehlt = buchungenTable.getSelectionModel().getSelectedItem();
        if (ausgewaehlt == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Buchung vom " + ausgewaehlt.getBuchungsdatum().format(DATUM_FORMAT)
                        + " ueber " + BETRAG_FORMAT.format(ausgewaehlt.getBetragEuro()) + " stornieren?\n"
                        + "Die Buchung bleibt zur Nachvollziehbarkeit sichtbar, wird aber als storniert markiert.",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText("Buchung stornieren");
        if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            try {
                ctx.buchungService.storniere(ausgewaehlt);
                ladeBuchungen();
            } catch (IllegalStateException e) {
                zeigeFehler("Buchung konnte nicht storniert werden", e);
            }
        }
    }

    @FXML
    private void onVerlauf() {
        Buchung ausgewaehlt = buchungenTable.getSelectionModel().getSelectedItem();
        if (ausgewaehlt == null) {
            return;
        }
        try {
            FXMLLoader loader = Views.loader("/de/foerderverein/kasse/ui/BuchungVerlaufDialog.fxml");
            Parent root = loader.load();
            BuchungVerlaufDialogController controller = loader.getController();
            controller.setBuchung(ausgewaehlt);

            Stage stage = new Stage();
            stage.initModality(Modality.WINDOW_MODAL);
            stage.setTitle("Verlauf");
            stage.setScene(Views.scene(root));
            stage.showAndWait();
        } catch (Exception e) {
            zeigeFehler("Verlauf konnte nicht geoeffnet werden", e);
        }
    }

    @FXML
    private void onHbciAbruf() {
        List<Konto> hbciFaehig = kontenById.values().stream().filter(Konto::isHbciEingerichtet).toList();
        if (hbciFaehig.isEmpty()) {
            Alert hinweis = new Alert(Alert.AlertType.INFORMATION,
                    "Fuer kein Konto ist ein HBCI-Zugang eingerichtet. Bitte zuerst unter "
                            + "\"Einstellungen → Konto-Einstellungen\" den HBCI-Zugang hinterlegen.");
            hinweis.setHeaderText("HBCI-Zugang fehlt");
            hinweis.showAndWait();
            return;
        }
        Konto konto = hbciFaehig.get(0);
        if (hbciFaehig.size() > 1) {
            ChoiceDialog<Konto> auswahl = new ChoiceDialog<>(hbciFaehig.get(0), hbciFaehig);
            auswahl.setHeaderText("Fuer welches Konto sollen Umsaetze abgerufen werden?");
            Optional<Konto> gewaehlt = auswahl.showAndWait();
            if (gewaehlt.isEmpty()) {
                return;
            }
            konto = gewaehlt.get();
        }

        try {
            FXMLLoader loader = Views.loader("/de/foerderverein/kasse/ui/HbciImportDialog.fxml");
            Parent root = loader.load();
            HbciImportDialogController controller = loader.getController();
            controller.setKonto(konto);
            controller.setKategorien(kategorienAktiv());

            Stage stage = new Stage();
            stage.initModality(Modality.WINDOW_MODAL);
            stage.setTitle("HBCI-Umsatzabruf");
            stage.setScene(Views.scene(root));
            stage.showAndWait();

            if (controller.isImportiert()) {
                ladeBuchungen();
            }
        } catch (Exception e) {
            zeigeFehler("HBCI-Abruf konnte nicht geoeffnet werden", e);
        }
    }

    @FXML
    private void onSpalten() {
        Window owner = buchungenTable.getScene().getWindow();
        SpaltenKonfiguration.zeigeDialog(buchungenTable, "buchungen", owner);
    }

    /** Zuwendungsbestaetigung zur ausgewaehlten Einzahlung: Angaben im Dialog pruefen,
     * Speicherort waehlen, PDF schreiben und oeffnen - derselbe Ablauf wie bei den Berichten im
     * Hauptmenue. Die Ausstellung vermerkt der Dienst selbst. */
    @FXML
    private void onSpendenbescheinigung() {
        Buchung ausgewaehlt = buchungenTable.getSelectionModel().getSelectedItem();
        if (ausgewaehlt == null) {
            return;
        }
        if (ctx.vereinService.find().filter(Verein::hatSteuerangaben).isEmpty()) {
            Alert hinweis = new Alert(Alert.AlertType.INFORMATION,
                    "Für eine Zuwendungsbestätigung fehlen noch Angaben des Vereins: Finanzamt, "
                            + "Steuernummer, Datum des Freistellungsbescheids und die begünstigten Zwecke. "
                            + "Sie stehen unter \"Einstellungen → Vereinsdaten…\".");
            hinweis.setHeaderText("Steuerangaben fehlen");
            hinweis.showAndWait();
            return;
        }

        SpendenbescheinigungService.Angaben angaben = frageAngabenAb(ausgewaehlt);
        if (angaben == null) {
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Spendenbescheinigung speichern");
        fileChooser.setInitialFileName("Spendenbescheinigung-" + dateinamensicher(angaben.name()) + "-"
                + angaben.tagDerZuwendung() + ".pdf");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF-Datei", "*.pdf"));
        File datei = fileChooser.showSaveDialog(buchungenTable.getScene().getWindow());
        if (datei == null) {
            return;
        }

        try {
            ctx.spendenbescheinigungService.erstelle(datei.toPath(), angaben);
            oeffneDatei(datei);
        } catch (IOException | RuntimeException e) {
            zeigeFehler("Spendenbescheinigung konnte nicht erstellt werden", e);
        }
    }

    private SpendenbescheinigungService.Angaben frageAngabenAb(Buchung buchung) {
        try {
            FXMLLoader loader = Views.loader("/de/foerderverein/kasse/ui/SpendenbescheinigungDialog.fxml");
            Parent root = loader.load();
            SpendenbescheinigungDialogController controller = loader.getController();
            controller.setDaten(buchung);

            Stage stage = new Stage();
            stage.initModality(Modality.WINDOW_MODAL);
            stage.initOwner(buchungenTable.getScene().getWindow());
            stage.setTitle("Spendenbescheinigung");
            stage.setScene(Views.scene(root));
            stage.showAndWait();
            return controller.getAngaben().orElse(null);
        } catch (Exception e) {
            zeigeFehler("Dialog für die Spendenbescheinigung konnte nicht geoeffnet werden", e);
            return null;
        }
    }

    /** Der Name des Zuwendenden ist freier Text und taugt so nicht als Dateiname. */
    private String dateinamensicher(String name) {
        return name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
    }

    private void oeffneDatei(File datei) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(datei);
            }
        } catch (IOException e) {
            // Bewusst geschluckt wie beim Oeffnen eines Belegs: Die Datei ist geschrieben, nur
            // das Anzeigen hat nicht geklappt.
        }
    }

    private BuchungDialogController openBuchungDialog(Buchung buchung) {
        try {
            FXMLLoader loader = Views.loader("/de/foerderverein/kasse/ui/BuchungDialog.fxml");
            Parent root = loader.load();
            BuchungDialogController controller = loader.getController();
            controller.setDaten(buchung, List.copyOf(kontenById.values()), kategorienAktiv(), aktivitaetenAktiv());

            Stage stage = new Stage();
            stage.initModality(Modality.WINDOW_MODAL);
            stage.setTitle(buchung == null ? "Neue Buchung" : "Buchung bearbeiten");
            stage.setScene(Views.scene(root));
            stage.showAndWait();
            return controller;
        } catch (Exception e) {
            zeigeFehler("Buchungsdialog konnte nicht geoeffnet werden", e);
            return null;
        }
    }

    private void zeigeFehler(String kontext, Exception e) {
        Alert alert = new Alert(Alert.AlertType.ERROR, kontext + ":\n" + e.getMessage());
        alert.setHeaderText("Fehler");
        alert.showAndWait();
    }
}
