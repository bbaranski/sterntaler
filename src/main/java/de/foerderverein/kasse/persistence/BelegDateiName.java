package de.foerderverein.kasse.persistence;

import de.foerderverein.kasse.domain.Dateiname;

/** Erzeugt aus Geschaeftsjahr, Rechnungsnummer und urspruenglichem Dateinamen einen
 * dateisystemsicheren Zielnamen fuer eine Beleg-Datei im Belege-Verzeichnis (siehe
 * AppConfig.belegeVerzeichnis) - entspricht der ueblichen Ablage von Belegen nach Geschaeftsjahr
 * und Rechnungsnummer, der Originalname bleibt beim Durchsuchen des Ordners zusaetzlich
 * erkennbar. */
public final class BelegDateiName {

    private BelegDateiName() {
    }

    public static String zielname(String geschaeftsjahr, String rechnungsnummer, String originalDateiname) {
        return Dateiname.sicher(geschaeftsjahr) + "_" + Dateiname.sicher(rechnungsnummer) + "_" + Dateiname.sicher(originalDateiname);
    }
}
