package de.foerderverein.kasse.domain;

/** Anrede eines Mitglieds fuer Briefe/Serienbriefe - optional, ein Mitglied kann auch ohne
 * Anrede (null) gefuehrt werden. */
public enum Anrede {
    HERR,
    FRAU,
    FAMILIE;

    /** Die Anrede, wie sie in der Oberflaeche und in Briefen geschrieben wird. Hier am Enum,
     * weil sie an drei Stellen gebraucht wird: Mitgliedsdialog, Aenderungsverlauf und die
     * Serienbrief-Platzhalter. */
    public String text() {
        return switch (this) {
            case HERR -> "Herr";
            case FRAU -> "Frau";
            case FAMILIE -> "Familie";
        };
    }

    /** Leerer Text fuer ein Mitglied ohne Anrede - null hat in einem Brief nichts zu suchen. */
    public static String text(Anrede anrede) {
        return anrede != null ? anrede.text() : "";
    }
}
