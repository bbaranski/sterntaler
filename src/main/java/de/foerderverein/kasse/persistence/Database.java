package de.foerderverein.kasse.persistence;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Verbindungsfabrik fuer die eingebettete SQLite-Datenbank inkl. Flyway-Migration beim Start. */
public final class Database {

    private static final Logger LOG = LoggerFactory.getLogger(Database.class);

    private final String jdbcUrl;

    public Database(Path databaseFile) {
        this.jdbcUrl = "jdbc:sqlite:" + databaseFile.toAbsolutePath();
    }

    /** Fuehrt beim ersten Aufruf ausstehende Flyway-Migrationen aus. Danebenliegende
     * Aufrufe sind gefahrlos, Flyway erkennt bereits angewendete Migrationen.
     *
     * @return true, wenn die Datenbank mit diesem Aufruf erst entstanden ist - Flyway fand dann
     *         keine Ausgangsversion vor. Das ist das einzige verlaessliche Erststart-Signal, das
     *         die Anwendung hat: Der Ordner neben der Datenbankdatei wird bei jedem Start
     *         angelegt, und eine leere Tabelle sagt nur, dass gerade nichts drinsteht - nicht,
     *         dass noch nie etwas drin war. Benutzt wird es, um die mitgelieferten
     *         Serienbriefvorlagen genau einmal auszuliefern (siehe AppContext.create).
     */
    public boolean migrate() {
        LOG.info("Fuehre Datenbank-Migrationen aus: {}", jdbcUrl);
        Flyway flyway = Flyway.configure()
                .dataSource(jdbcUrl, null, null)
                .locations("classpath:db/migration")
                .load();
        MigrateResult ergebnis = flyway.migrate();
        boolean frischAngelegt = ergebnis.initialSchemaVersion == null;
        if (frischAngelegt) {
            LOG.info("Datenbank neu angelegt ({} Migrationen)", ergebnis.migrationsExecuted);
        }
        return frischAngelegt;
    }

    public Connection connection() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        connection.createStatement().execute("PRAGMA foreign_keys = ON");
        return connection;
    }
}
