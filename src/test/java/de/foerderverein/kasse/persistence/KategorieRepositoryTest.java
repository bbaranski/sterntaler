package de.foerderverein.kasse.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.foerderverein.kasse.domain.Bereich;
import de.foerderverein.kasse.domain.Kategorie;

class KategorieRepositoryTest {

    @Test
    void starterKategorienSindNachMigrationVorhanden() {
        KategorieRepository repository = new KategorieRepository(TestDatabase.create());

        var alle = repository.findAll();

        assertTrue(alle.stream().anyMatch(k -> k.getName().equals("Mitgliedsbeiträge") && k.getBereich() == Bereich.IDEELLER_BEREICH));
        assertTrue(alle.stream().anyMatch(k -> k.getName().equals("Zinserträge") && k.getBereich() == Bereich.VERMOEGENSVERWALTUNG));
        assertFalse(alle.stream().anyMatch(k -> k.getName().equals("Spenden")));
    }

    @Test
    void findAllSortiertNachFachlicherBereichReihenfolge() {
        KategorieRepository repository = new KategorieRepository(TestDatabase.create());

        var alle = repository.findAll();

        var bereiche = alle.stream().map(Kategorie::getBereich).distinct().toList();
        var erwarteteReihenfolge = List.of(Bereich.IDEELLER_BEREICH, Bereich.VERMOEGENSVERWALTUNG,
                Bereich.ZWECKBETRIEB, Bereich.WIRTSCHAFTLICHER_GESCHAEFTSBETRIEB);
        assertEquals(erwarteteReihenfolge, bereiche);
    }

    @Test
    void deaktivierteKategorieFehltInFindAllAktiv() {
        KategorieRepository repository = new KategorieRepository(TestDatabase.create());
        Kategorie neu = new Kategorie();
        neu.setName("Testkategorie");
        repository.save(neu);

        neu.setAktiv(false);
        repository.save(neu);

        assertFalse(repository.findAll().stream()
                .filter(k -> k.getName().equals("Testkategorie"))
                .findFirst().orElseThrow()
                .isAktiv());
    }

    /** Die Einstellung muss das Speichern und erneute Laden ueberstehen - sonst stuende sie im
     * Dialog richtig, waere nach einem Neustart aber wieder weg. */
    @Test
    void rechnungsnachweisWirdGespeichertUndWiederGelesen() {
        KategorieRepository repository = new KategorieRepository(TestDatabase.create());
        Kategorie neu = new Kategorie();
        neu.setName("Beitragserstattungen");
        neu.setRechnungsnachweisErforderlich(false);

        long id = repository.save(neu).getId();

        assertFalse(repository.findById(id).orElseThrow().isRechnungsnachweisErforderlich());
    }

    /** Auch das Zuruecksetzen auf "erforderlich" muss ankommen, nicht nur das Abwaehlen. */
    @Test
    void rechnungsnachweisLaesstSichWiederEinschalten() {
        KategorieRepository repository = new KategorieRepository(TestDatabase.create());
        Kategorie k = new Kategorie();
        k.setName("Beitragserstattungen");
        k.setRechnungsnachweisErforderlich(false);
        k = repository.save(k);

        k.setRechnungsnachweisErforderlich(true);
        repository.save(k);

        assertTrue(repository.findById(k.getId()).orElseThrow().isRechnungsnachweisErforderlich());
    }

    /** Eine neu angelegte Kategorie verlangt den Nachweis, wenn nichts anderes gesagt wird. */
    @Test
    void neueKategorieVerlangtDenNachweis() {
        KategorieRepository repository = new KategorieRepository(TestDatabase.create());
        Kategorie k = new Kategorie();
        k.setName("Bürobedarf");

        long id = repository.save(k).getId();

        assertTrue(repository.findById(id).orElseThrow().isRechnungsnachweisErforderlich());
    }

    /** Migration V4 uebernimmt die frueher fest verdrahtete Ausnahme einmalig in die Einstellung:
     * Nach der Aktualisierung verhaelt sich eine bestehende Kasse genau wie vorher. */
    @Test
    void migrationNimmtDenMitgliedsbeitraegenDieNachweispflicht() {
        var alle = new KategorieRepository(TestDatabase.create()).findAll();

        Kategorie beitraege = alle.stream().filter(k -> "Mitgliedsbeiträge".equals(k.getName()))
                .findFirst().orElseThrow();
        assertFalse(beitraege.isRechnungsnachweisErforderlich(),
                "Mitgliedsbeiträge sollten nach V4 ohne Nachweispflicht ausgeliefert werden");
    }

    /** ... und laesst alle uebrigen Startkategorien unberuehrt. */
    @Test
    void migrationLaesstDieUebrigenStartkategorienNachweispflichtig() {
        var alle = new KategorieRepository(TestDatabase.create()).findAll();

        var ohnePflicht = alle.stream().filter(k -> !k.isRechnungsnachweisErforderlich())
                .map(Kategorie::getName).toList();
        assertEquals(List.of("Mitgliedsbeiträge"), ohnePflicht,
                "Nur diese eine Kategorie sollte V4 umgestellt haben");
    }
}
