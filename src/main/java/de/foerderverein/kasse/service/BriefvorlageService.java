package de.foerderverein.kasse.service;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

import de.foerderverein.kasse.domain.Briefvorlage;
import de.foerderverein.kasse.persistence.BriefvorlageRepository;
import de.foerderverein.kasse.persistence.VorlageDateiName;

public class BriefvorlageService {

    private final BriefvorlageRepository repository;
    private final Path vorlagenVerzeichnis;

    public BriefvorlageService(BriefvorlageRepository repository, Path vorlagenVerzeichnis) {
        this.repository = repository;
        this.vorlagenVerzeichnis = vorlagenVerzeichnis;
    }

    public List<Briefvorlage> findAll() {
        return repository.findAll();
    }

    public Path pfadZuDatei(Briefvorlage vorlage) {
        return vorlagenVerzeichnis.resolve(vorlage.getSpeicherpfad());
    }

    /** Speichert eine Vorlage. Wird eine neue Word-Datei uebergeben (Hochladen/Ersetzen), wird sie
     * geprueft (.docx-Endung) und ins Vorlagen-Verzeichnis kopiert; die zuvor hinterlegte Datei
     * wird dabei entfernt, falls sich der Zieldateiname aendert. Ohne neue Datei bleiben
     * dateiname/speicherpfad unveraendert (reines Bearbeiten von Betreff/Brieftext/Signatur). Eine
     * neue Vorlage ohne jemals hochgeladene Datei ist unzulaessig. */
    public Briefvorlage speichern(Briefvorlage vorlage, File neueDocxDateiOderNull) throws IOException {
        validiere(vorlage);
        if (neueDocxDateiOderNull != null) {
            ladeDateiHoch(vorlage, neueDocxDateiOderNull);
        } else if (vorlage.getSpeicherpfad() == null) {
            throw new IllegalArgumentException("Bitte zuerst eine Word-Datei (.docx) auswaehlen.");
        }
        return repository.speichern(vorlage);
    }

    /** Legt die mitgelieferten Vorlagen (siehe MitgelieferteVorlagen) im Vorlagenordner und in der
     * Datenbank an und liefert, wie viele tatsaechlich hinzugekommen sind.
     *
     * <p>Uebersprungen wird, was schon da ist - und zwar aus zwei Gruenden getrennt geprueft:
     * eine Vorlage gleichen Namens, weil briefvorlage.name in der Datenbank UNIQUE ist und ein
     * blindes Einfuegen mitten im Programmstart fehlschlagen wuerde, und eine Datei, die im
     * Vorlagenordner schon so heisst, weil ladeDateiHoch mit REPLACE_EXISTING kopiert. In Word
     * angepasste Vorlagen bleiben damit unberuehrt.
     *
     * <p>Aufgerufen wird das an zwei Stellen: einmalig fuer eine frisch angelegte Datenbank
     * (AppContext.create) und auf Knopfdruck in der Vorlagenverwaltung - wer eine Vorlage
     * loescht, bekommt sie also nicht beim naechsten Start zurueck, kann sie aber jederzeit
     * selbst wieder holen. */
    public int legeMitgelieferteVorlagenAn() throws IOException {
        List<String> vorhandeneNamen = findAll().stream()
                .map(vorhanden -> vorhanden.getName().toLowerCase(Locale.ROOT))
                .toList();

        int hinzugefuegt = 0;
        for (MitgelieferteVorlagen.Vorlage mitgeliefert : MitgelieferteVorlagen.ALLE) {
            if (vorhandeneNamen.contains(mitgeliefert.name().toLowerCase(Locale.ROOT))) {
                continue;
            }
            String zielname = VorlageDateiName.zielname(mitgeliefert.name(), mitgeliefert.dateiname());
            if (Files.exists(vorlagenVerzeichnis.resolve(zielname))) {
                continue;
            }
            uebernehmen(mitgeliefert);
            hinzugefuegt++;
        }
        return hinzugefuegt;
    }

    /** Schreibt die Vorlage aus dem Klassenpfad in eine temporaere Datei und laesst sie dann vom
     * regulaeren Weg uebernehmen - so gelten Endungspruefung, Namensbildung und
     * Datenbankeintrag unveraendert, es gibt keinen zweiten Kopierweg. Die temporaere Datei
     * traegt bewusst den gedachten Dateinamen: ladeDateiHoch bildet den Zielnamen daraus. */
    private void uebernehmen(MitgelieferteVorlagen.Vorlage mitgeliefert) throws IOException {
        Path ordner = Files.createTempDirectory("sterntaler-vorlagen");
        Path temp = ordner.resolve(mitgeliefert.dateiname());
        try (InputStream quelle = getClass().getResourceAsStream(mitgeliefert.ressource())) {
            if (quelle == null) {
                throw new IOException("Mitgelieferte Vorlage fehlt im Programm: " + mitgeliefert.ressource()
                        + " - siehe <resources> in der pom.xml");
            }
            Files.copy(quelle, temp, StandardCopyOption.REPLACE_EXISTING);

            Briefvorlage vorlage = new Briefvorlage();
            vorlage.setName(mitgeliefert.name());
            vorlage.setBetreff(mitgeliefert.betreff());
            vorlage.setBrieftext(mitgeliefert.brieftext());
            speichern(vorlage, temp.toFile());
        } finally {
            Files.deleteIfExists(temp);
            Files.deleteIfExists(ordner);
        }
    }

    public void entfernen(Briefvorlage vorlage) {
        try {
            Files.deleteIfExists(pfadZuDatei(vorlage));
        } catch (IOException e) {
            throw new UncheckedIOException("Vorlagen-Datei konnte nicht geloescht werden", e);
        }
        repository.loeschen(vorlage.getId());
    }

    private void ladeDateiHoch(Briefvorlage vorlage, File datei) throws IOException {
        String name = datei.getName();
        int punkt = name.lastIndexOf('.');
        String endung = punkt >= 0 ? name.substring(punkt + 1).toLowerCase(Locale.ROOT) : "";
        if (!endung.equals("docx")) {
            throw new IllegalArgumentException("Nur Word-Dateien (.docx) koennen als Vorlage hochgeladen werden.");
        }

        String alterSpeicherpfad = vorlage.getSpeicherpfad();
        String speicherpfad = VorlageDateiName.zielname(vorlage.getName(), name);

        Files.createDirectories(vorlagenVerzeichnis);
        Files.copy(datei.toPath(), vorlagenVerzeichnis.resolve(speicherpfad), StandardCopyOption.REPLACE_EXISTING);
        if (alterSpeicherpfad != null && !alterSpeicherpfad.equals(speicherpfad)) {
            Files.deleteIfExists(vorlagenVerzeichnis.resolve(alterSpeicherpfad));
        }

        vorlage.setDateiname(name);
        vorlage.setSpeicherpfad(speicherpfad);
    }

    private void validiere(Briefvorlage vorlage) {
        if (vorlage.getName() == null || vorlage.getName().isBlank()) {
            throw new IllegalArgumentException("Name muss gesetzt sein");
        }
        if (vorlage.getBetreff() == null || vorlage.getBetreff().isBlank()) {
            throw new IllegalArgumentException("Betreff muss gesetzt sein");
        }
        if (vorlage.getBrieftext() == null || vorlage.getBrieftext().isBlank()) {
            throw new IllegalArgumentException("Brieftext muss gesetzt sein");
        }
    }
}
