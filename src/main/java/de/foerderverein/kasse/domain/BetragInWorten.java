package de.foerderverein.kasse.domain;

/** Schreibt einen Geldbetrag aus: aus 15050 Cent wird "Einhundertfünfzig Euro und fünfzig Cent".
 *
 * <p>Gebraucht wird das vom amtlichen Vordruck der Zuwendungsbestaetigung, der den Betrag in
 * Ziffern <em>und</em> in Buchstaben verlangt - die Buchstabenfassung schuetzt vor nachtraeglichem
 * Aendern der Ziffern.
 *
 * <p>Deutsche Eigenheiten, die hier abgebildet sind: Einer vor Zehner ("einundzwanzig"), "ein"
 * statt "eins" vor einem Hauptwort ("ein Euro", "einhundertein Euro"), und die Million als
 * eigenes Wort mit Beugung ("eine Million", "zwei Millionen") - anders als "hundert" und
 * "tausend", die angehaengt werden. */
public final class BetragInWorten {

    private static final String[] EINER = {
            "null", "ein", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun",
            "zehn", "elf", "zwölf", "dreizehn", "vierzehn", "fünfzehn", "sechzehn", "siebzehn",
            "achtzehn", "neunzehn"};

    private static final String[] ZEHNER = {
            "", "", "zwanzig", "dreißig", "vierzig", "fünfzig", "sechzig", "siebzig", "achtzig",
            "neunzig"};

    private static final long MAXIMUM_CENT = 999_999_999_99L;

    private BetragInWorten() {
    }

    /** Der ausgeschriebene Betrag, mit grossem Anfangsbuchstaben fuer den Vordruck. Volle
     * Eurobetraege bleiben ohne Cent-Teil: "Einhundertfünfzig Euro". */
    public static String text(long betragCent) {
        if (betragCent < 0) {
            throw new IllegalArgumentException("Negative Betraege lassen sich nicht bescheinigen");
        }
        if (betragCent > MAXIMUM_CENT) {
            throw new IllegalArgumentException("Betrag zu gross: " + betragCent + " Cent");
        }
        long euro = betragCent / 100;
        long cent = betragCent % 100;

        String text = vorHauptwort(zahl(euro)) + " Euro";
        if (cent > 0) {
            text += " und " + vorHauptwort(zahl(cent)) + " Cent";
        }
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** "eins" wird vor einem Hauptwort zu "ein" - auch am Ende eines zusammengesetzten Wortes
     * ("einhunderteins", aber "einhundertein Euro"). Alle anderen Zahlwoerter bleiben, wie sie
     * sind. */
    private static String vorHauptwort(String zahlwort) {
        return zahlwort.endsWith("eins") ? zahlwort.substring(0, zahlwort.length() - 1) : zahlwort;
    }

    private static String zahl(long wert) {
        if (wert < 20) {
            // Die 1 steht fuer sich als "eins", in jedem zusammengesetzten Wort aber als "ein"
            // ("einundzwanzig"); zusammengesetzt wird EINER[1] weiterverwendet.
            return wert == 1 ? "eins" : EINER[(int) wert];
        }
        if (wert < 100) {
            long zehner = wert / 10;
            long einer = wert % 10;
            return einer == 0 ? ZEHNER[(int) zehner] : EINER[(int) einer] + "und" + ZEHNER[(int) zehner];
        }
        if (wert < 1_000) {
            return zusammen(wert, 100, "hundert");
        }
        if (wert < 1_000_000) {
            return zusammen(wert, 1_000, "tausend");
        }
        long millionen = wert / 1_000_000;
        long rest = wert % 1_000_000;
        // "Million" ist ein Hauptwort und wird gezaehlt - daher "eine Million" und
        // "einhundertein Millionen", nicht "eins Million".
        String wort = (millionen == 1 ? "eine Million" : vorHauptwort(zahl(millionen)) + " Millionen");
        return rest == 0 ? wort : wort + " " + zahl(rest);
    }

    /** "hundert" und "tausend" haengen ohne Leerzeichen an ihrer Anzahl und an den Rest:
     * 1234 wird zu "eintausendzweihundertvierunddreißig". Die Anzahl zaehlt dabei wie vor einem
     * Hauptwort ("einhundert", nicht "einshundert"), der Rest dagegen steht fuer sich
     * ("einhunderteins"). */
    private static String zusammen(long wert, long stelle, String wort) {
        long anzahl = wert / stelle;
        long rest = wert % stelle;
        return vorHauptwort(zahl(anzahl)) + wort + (rest == 0 ? "" : zahl(rest));
    }
}
