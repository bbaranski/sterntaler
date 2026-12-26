package de.foerderverein.kasse.domain;

/** Macht freien Text zu einem Namen, den jedes Dateisystem annimmt. Gebraucht ueberall dort, wo
 * ein vom Anwender vergebener Text in einen Dateinamen wandert: Bezeichnungen von Konto,
 * Geschaeftsjahr und Vorlage, Rechnungsnummern, Namen von Zuwendenden.
 *
 * <p>Ersetzt werden die Zeichen, die Windows in Dateinamen verbietet - unter macOS waere allein
 * der Doppelpunkt heikel, aber eine Sicherheitskopie soll sich auf beiden Systemen oeffnen
 * lassen. Der abschliessende trim() faengt Leerzeichen am Rand ab, die Windows ebenfalls nicht
 * mag und die in Ordnerlisten unsichtbar bleiben.
 *
 * <p>Zuvor stand dieselbe Ersetzung an elf Stellen, davon fuenf ohne trim() - Berichtsdateien
 * hatten je nach Aufrufweg ein Leerzeichen am Rand oder nicht. */
public final class Dateiname {

    private static final String VERBOTENE_ZEICHEN = "[\\\\/:*?\"<>|]";

    private Dateiname() {
    }

    public static String sicher(String wert) {
        return wert == null ? "" : wert.replaceAll(VERBOTENE_ZEICHEN, "_").trim();
    }
}
