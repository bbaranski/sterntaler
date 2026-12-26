package de.foerderverein.kasse.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import de.foerderverein.kasse.domain.Kategorie;

/** Prueft den Weg, den eine bereits benutzte Kasse nimmt: Sie steht auf V3, bekommt die
 * Aktualisierung und muss sich danach genauso verhalten wie vorher. Der uebrige Test-Aufbau legt
 * immer frisch an und fuehrt alle Migrationen in einem Zug aus - dieser Fall bliebe sonst
 * ungeprueft, obwohl er bei jedem Anwender eintritt. */
class KategorieMigrationV4Test {

    @Test
    void bestehendeKasseBehaeltIhrVerhaltenUndEigeneKategorienWerdenNachweispflichtig() throws Exception {
        Path datei = Files.createTempDirectory("kasse-v3").resolve("bestand.db");
        String jdbcUrl = "jdbc:sqlite:" + datei.toAbsolutePath();

        // 1. Eine Kasse auf dem Stand vor dieser Aenderung aufbauen.
        Flyway.configure().dataSource(jdbcUrl, null, null)
                .locations("classpath:db/migration").target("3").load().migrate();

        // 2. Wie in einer gewachsenen Kasse: eine selbst angelegte Kategorie, und eine
        //    umbenannte - die Migration erkennt Letztere nicht und laesst sie nachweispflichtig.
        try (Connection c = new Database(datei).connection(); Statement st = c.createStatement()) {
            st.executeUpdate("INSERT INTO kategorie (name, bereich, aktiv) "
                    + "VALUES ('Bürobedarf', 'IDEELLER_BEREICH', 1)");
            st.executeUpdate("UPDATE kategorie SET name = 'Beiträge der Mitglieder' "
                    + "WHERE name = 'Zinserträge'");
        }

        // 3. Die Aktualisierung einspielen.
        Database database = new Database(datei);
        assertFalse(database.migrate(), "Die Kasse bestand schon, sie entsteht hier nicht neu");

        List<Kategorie> alle = new KategorieRepository(database).findAll();
        assertEquals(List.of("Mitgliedsbeiträge"),
                alle.stream().filter(k -> !k.isRechnungsnachweisErforderlich())
                        .map(Kategorie::getName).toList(),
                "Nur die Mitgliedsbeiträge sollten die Nachweispflicht verlieren");
        assertTrue(alle.stream().filter(k -> "Bürobedarf".equals(k.getName()))
                        .findFirst().orElseThrow().isRechnungsnachweisErforderlich(),
                "Selbst angelegte Kategorien bleiben nachweispflichtig");
    }
}
