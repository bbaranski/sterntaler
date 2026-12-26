package de.foerderverein.kasse.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import de.foerderverein.kasse.domain.Spendenbescheinigung;

/** Die ausgestellten Zuwendungsbestaetigungen. Eintraege entstehen nur beim Erzeugen einer
 * Bescheinigung und werden nie geaendert oder geloescht - es ist ein Nachweis, kein Stammdatum. */
public class SpendenbescheinigungRepository {

    private final Database database;

    public SpendenbescheinigungRepository(Database database) {
        this.database = database;
    }

    /** Die Bescheinigungen zu einer Buchung, die zuletzt ausgestellte zuerst. Leer heisst: fuer
     * diese Buchung gab es noch keine. */
    public List<Spendenbescheinigung> findeZuBuchung(long buchungId) {
        String sql = """
                SELECT id, buchung_id, ausgestellt_am, zuwendender, betrag_cent, tag_der_zuwendung, erstellt_von
                FROM spendenbescheinigung WHERE buchung_id = ? ORDER BY ausgestellt_am DESC, id DESC
                """;
        List<Spendenbescheinigung> ergebnis = new ArrayList<>();
        try (Connection c = database.connection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, buchungId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ergebnis.add(map(rs));
                }
            }
            return ergebnis;
        } catch (SQLException e) {
            throw new PersistenceException("Spendenbescheinigungen konnten nicht geladen werden", e);
        }
    }

    public Spendenbescheinigung insert(Spendenbescheinigung bescheinigung) {
        String sql = """
                INSERT INTO spendenbescheinigung (buchung_id, ausgestellt_am, zuwendender, betrag_cent,
                                                  tag_der_zuwendung, erstellt_von)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (Connection c = database.connection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, bescheinigung.getBuchungId());
            ps.setString(2, bescheinigung.getAusgestelltAm().toString());
            ps.setString(3, bescheinigung.getZuwendender());
            ps.setLong(4, bescheinigung.getBetragCent());
            ps.setString(5, bescheinigung.getTagDerZuwendung().toString());
            ps.setString(6, bescheinigung.getErstelltVon());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                bescheinigung.setId(keys.getLong(1));
            }
            return bescheinigung;
        } catch (SQLException e) {
            throw new PersistenceException("Spendenbescheinigung konnte nicht vermerkt werden", e);
        }
    }

    private Spendenbescheinigung map(ResultSet rs) throws SQLException {
        Spendenbescheinigung bescheinigung = new Spendenbescheinigung();
        bescheinigung.setId(rs.getLong("id"));
        bescheinigung.setBuchungId(rs.getLong("buchung_id"));
        bescheinigung.setAusgestelltAm(LocalDate.parse(rs.getString("ausgestellt_am")));
        bescheinigung.setZuwendender(rs.getString("zuwendender"));
        bescheinigung.setBetragCent(rs.getLong("betrag_cent"));
        bescheinigung.setTagDerZuwendung(LocalDate.parse(rs.getString("tag_der_zuwendung")));
        bescheinigung.setErstelltVon(rs.getString("erstellt_von"));
        return bescheinigung;
    }
}
