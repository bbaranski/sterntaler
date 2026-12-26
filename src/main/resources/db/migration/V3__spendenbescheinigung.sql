-- Zuwendungsbestaetigungen ("Spendenbescheinigungen") nach dem amtlichen Vordruck 034122.
--
-- Teil 1: Die Steuerangaben des Vereins, die der Vordruck verlangt. Sie stehen beim Verein und
-- nicht je Bescheinigung, weil sie fuer alle gleich sind und sich nur bei einem neuen
-- Freistellungsbescheid aendern. Das Datum liegt als Text in deutscher Schreibweise vor, wie die
-- uebrigen als Text gefuehrten Datumsangaben der Anwendung (siehe Datumstext).
ALTER TABLE verein ADD COLUMN finanzamt TEXT;
ALTER TABLE verein ADD COLUMN steuernummer TEXT;
ALTER TABLE verein ADD COLUMN freistellung_datum TEXT;
ALTER TABLE verein ADD COLUMN beguenstigte_zwecke TEXT;

-- Teil 2: Der Nachweis, welche Bescheinigung wann ausgestellt wurde. Zwei Gruende: Ein Verein
-- muss ein Doppel jeder Zuwendungsbestaetigung aufbewahren, und eine zweite Bescheinigung ueber
-- dieselbe Zahlung waere steuerlich ein Problem - davor warnt die Anwendung anhand dieser Zeilen.
--
-- Bewusst kein UNIQUE auf buchung_id: Eine Zweitschrift (verlorene Post, Tippfehler in der
-- Anschrift) muss moeglich bleiben, sie soll nur nicht unbemerkt passieren. Jede Ausstellung
-- bleibt damit einzeln sichtbar.
CREATE TABLE spendenbescheinigung (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    buchung_id        INTEGER NOT NULL REFERENCES buchung (id),
    ausgestellt_am    TEXT    NOT NULL,
    zuwendender       TEXT    NOT NULL,
    betrag_cent       INTEGER NOT NULL,
    tag_der_zuwendung TEXT    NOT NULL,
    erstellt_von      TEXT
);

CREATE INDEX idx_spendenbescheinigung_buchung ON spendenbescheinigung (buchung_id);
