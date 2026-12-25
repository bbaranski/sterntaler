package de.foerderverein.kasse.persistence;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class DatabaseTest {

    /** Das einzige verlaessliche Erststart-Signal der Anwendung - daran haengt, dass die
     * mitgelieferten Serienbriefvorlagen genau einmal ausgeliefert werden (siehe
     * AppContext.create) und eine geloeschte Vorlage nicht beim naechsten Start wiederkommt. */
    @Test
    void migrateMeldetDieNeuAngelegteDatenbankNurEinmal() throws IOException {
        Path datei = Files.createTempDirectory("kasse-migrate-test").resolve("neu.db");
        Database database = new Database(datei);

        assertTrue(database.migrate(), "Beim ersten Aufruf entsteht die Datenbank");
        assertFalse(database.migrate(), "Beim zweiten Aufruf steht sie schon");
        assertFalse(new Database(datei).migrate(),
                "Auch ein neuer Programmstart auf derselben Datei darf sie nicht als neu melden");
    }
}
