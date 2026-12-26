-- Pro Kategorie einstellbar, ob eine Ausgabe (negativer Betrag) einen Rechnungsnachweis braucht.
-- Steuert die Markierung fehlender Rechnungsnummern in der Buchungstabelle
-- (siehe Buchung.fehlendeRechnungsnummer).
ALTER TABLE kategorie ADD COLUMN rechnungsnachweis_erforderlich INTEGER NOT NULL DEFAULT 1;

-- Einmalige Uebernahme der zuvor fest im Programm verdrahteten Ausnahme: Ein zurueckgezahlter
-- Mitgliedsbeitrag hat keine Eingangsrechnung, die sich nachtragen liesse. Ab hier ist das eine
-- Einstellung wie jede andere und laesst sich in der Kategorienverwaltung aendern - diese Zeile
-- sorgt nur dafuer, dass bestehende Kassen sich nach der Aktualisierung genauso verhalten wie
-- vorher.
UPDATE kategorie SET rechnungsnachweis_erforderlich = 0 WHERE name = 'Mitgliedsbeiträge';
