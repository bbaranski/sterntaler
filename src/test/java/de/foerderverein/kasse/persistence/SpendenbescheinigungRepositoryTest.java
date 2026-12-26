package de.foerderverein.kasse.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.foerderverein.kasse.domain.Buchung;
import de.foerderverein.kasse.domain.BuchungsQuelle;
import de.foerderverein.kasse.domain.Konto;
import de.foerderverein.kasse.domain.Spendenbescheinigung;

class SpendenbescheinigungRepositoryTest {

    private SpendenbescheinigungRepository repository;
    private BuchungRepository buchungRepository;
    private Konto konto;

    @BeforeEach
    void setUp() {
        Database database = TestDatabase.create();
        repository = new SpendenbescheinigungRepository(database);
        buchungRepository = new BuchungRepository(database);
        konto = new KontoRepository(database).save(neuesKonto());
    }

    @Test
    void vermerkWirdGespeichertUndWiedergefunden() {
        Buchung buchung = neueBuchung();

        repository.insert(vermerk(buchung, LocalDate.of(2026, 3, 5), "Erika Musterfrau"));

        List<Spendenbescheinigung> gefunden = repository.findeZuBuchung(buchung.getId());
        assertEquals(1, gefunden.size());
        Spendenbescheinigung geladen = gefunden.get(0);
        assertEquals(buchung.getId(), geladen.getBuchungId());
        assertEquals(LocalDate.of(2026, 3, 5), geladen.getAusgestelltAm());
        assertEquals("Erika Musterfrau", geladen.getZuwendender());
        assertEquals(15000L, geladen.getBetragCent());
        assertEquals(LocalDate.of(2026, 3, 1), geladen.getTagDerZuwendung());
        assertEquals("tester", geladen.getErstelltVon());
    }

    @Test
    void ohneBescheinigungBleibtDieListeLeer() {
        assertTrue(repository.findeZuBuchung(neueBuchung().getId()).isEmpty());
    }

    /** Die juengste Ausstellung zuerst - der Dialog zeigt sie als Warnung an. */
    @Test
    void mehrereAusstellungenStehenNeuesteZuerst() {
        Buchung buchung = neueBuchung();
        repository.insert(vermerk(buchung, LocalDate.of(2026, 3, 5), "Erika Musterfrau"));
        repository.insert(vermerk(buchung, LocalDate.of(2026, 7, 1), "Erika Musterfrau (Zweitschrift)"));

        List<Spendenbescheinigung> gefunden = repository.findeZuBuchung(buchung.getId());

        assertEquals(2, gefunden.size());
        assertEquals(LocalDate.of(2026, 7, 1), gefunden.get(0).getAusgestelltAm());
        assertEquals(LocalDate.of(2026, 3, 5), gefunden.get(1).getAusgestelltAm());
    }

    /** Die Bescheinigungen einer Buchung gehoeren nicht zu einer anderen. */
    @Test
    void vermerkeHaengenAnIhrerBuchung() {
        Buchung eine = neueBuchung();
        Buchung andere = neueBuchung();
        repository.insert(vermerk(eine, LocalDate.of(2026, 3, 5), "Erika Musterfrau"));

        assertEquals(1, repository.findeZuBuchung(eine.getId()).size());
        assertTrue(repository.findeZuBuchung(andere.getId()).isEmpty());
    }

    private Spendenbescheinigung vermerk(Buchung buchung, LocalDate ausgestelltAm, String zuwendender) {
        Spendenbescheinigung bescheinigung = new Spendenbescheinigung();
        bescheinigung.setBuchungId(buchung.getId());
        bescheinigung.setAusgestelltAm(ausgestelltAm);
        bescheinigung.setZuwendender(zuwendender);
        bescheinigung.setBetragCent(buchung.getBetragCent());
        bescheinigung.setTagDerZuwendung(buchung.getBuchungsdatum());
        bescheinigung.setErstelltVon("tester");
        return bescheinigung;
    }

    private Buchung neueBuchung() {
        Buchung buchung = new Buchung();
        buchung.setKontoId(konto.getId());
        buchung.setBuchungsdatum(LocalDate.of(2026, 3, 1));
        buchung.setBetragEuro(new BigDecimal("150.00"));
        buchung.setVerwendungszweck("Spende");
        buchung.setQuelle(BuchungsQuelle.MANUELL);
        buchungRepository.insert(buchung);
        return buchung;
    }

    private Konto neuesKonto() {
        Konto konto = new Konto();
        konto.setBezeichnung("Vereinskonto");
        konto.setIban("DE02120300000000202051");
        return konto;
    }
}
