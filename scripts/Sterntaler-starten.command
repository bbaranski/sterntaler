#!/bin/bash
#
# Startet Sterntaler auf einem Mac und raeumt vorher die Huerden weg, an denen der blosse
# Doppelklick auf das Jar scheitert.
#
# Hintergrund: macOS haengt jeder heruntergeladenen Datei die Markierung
# com.apple.quarantine an. Beim Oeffnen ueber den Finder prueft Gatekeeper diese Markierung
# und weist die Datei ab ("Apple konnte nicht ueberpruefen, ob ... frei von Schadsoftware
# ist"), weil Sterntaler mangels kostenpflichtiger Entwicklerkennung nicht von Apple
# beglaubigt ist. Den frueher ueblichen Ausweg - Rechtsklick auf "Oeffnen" - hat Apple mit
# macOS 15 entfernt; geblieben ist das Entfernen der Markierung von Hand. Genau das nimmt
# dieses Skript dem Anwender ab, fuer das Jar und fuer sich selbst.
#
# Gestartet wird allein die Programmdatei neben diesem Skript - beide gehoeren in denselben
# Ordner.
#
# Erster Aufruf (das Skript ist nach dem Herunterladen selbst noch markiert und nicht
# ausfuehrbar, deshalb ueber den Interpreter - so liest bash es nur, und Gatekeeper bleibt
# aussen vor):
#
#   bash ~/Downloads/Sterntaler-starten.command
#
# Danach genuegt der Doppelklick: Das Skript hat sich beim ersten Lauf selbst entsperrt und
# ausfuehrbar gemacht.

set -u

programm="Sterntaler"
nachlese=""

meldung() { printf '%s\n' "$*"; }
fehler() { printf '\nFehler: %s\n' "$*" >&2; }

# Beim Doppelklick gehoert das Terminalfenster dem Skript. Bricht es ab, stuende dort nur
# "Prozess abgeschlossen" und die Fehlermeldung waere weggescrollt - deshalb am Ende warten,
# wann immer ueberhaupt jemand zuschaut (ein Terminal an der Standardeingabe). Ob der Start
# vom Finder oder aus dem Terminal kam, laesst sich nicht zuverlaessig unterscheiden; einmal
# die Eingabetaste ist der guenstigere Irrtum.
abbruch() {
  fehler "$1"
  if [ -n "$nachlese" ]; then
    printf '\nZum Beenden die Eingabetaste druecken.\n'
    read -r _ || true
  fi
  exit 1
}

[ -t 0 ] && nachlese="ja"

if [ "$(uname -s)" != "Darwin" ]; then
  abbruch "Dieses Skript ist fuer macOS gedacht."
fi

# --- 1. Sich selbst entsperren -------------------------------------------------------------
# Damit der naechste Start per Doppelklick klappt. Schlaegt es fehl (etwa weil das Skript auf
# einem schreibgeschuetzten Volume liegt), ist das kein Grund, den Start abzubrechen.

selbst="${BASH_SOURCE[0]:-$0}"
if [ -f "$selbst" ]; then
  selbst="$(cd "$(dirname "$selbst")" && pwd)/$(basename "$selbst")"
  if xattr -p com.apple.quarantine "$selbst" >/dev/null 2>&1; then
    xattr -d com.apple.quarantine "$selbst" 2>/dev/null \
      && meldung "Dieses Startskript ist jetzt entsperrt - kuenftig genuegt ein Doppelklick."
  fi
  [ -x "$selbst" ] || chmod +x "$selbst" 2>/dev/null
fi

# --- 2. Das Jar finden ---------------------------------------------------------------------
# Gesucht wird ausschliesslich im eigenen Ordner - nicht im Downloads-Ordner und nicht ueber
# einen uebergebenen Pfad. So ist immer eindeutig, welche Programmdatei startet: die, die
# neben dem Skript liegt. Liegen dort mehrere (etwa nach einem Update), gewinnt die neueste.

ordner="$(dirname "$selbst")"
jar=""
for kandidat in "$ordner"/Sterntaler*.jar; do
  [ -f "$kandidat" ] || continue
  if [ -z "$jar" ] || [ "$kandidat" -nt "$jar" ]; then
    jar="$kandidat"
  fi
done

if [ -z "$jar" ]; then
  abbruch "Neben diesem Skript liegt keine Datei namens Sterntaler*.jar.

Gesucht wurde in:
  $ordner

Laden Sie die Programmdatei unter
https://github.com/bbaranski/sterntaler/releases/latest
herunter (fuer Macs ab M1: Sterntaler-macOS-AppleSilicon.jar) und legen Sie sie in genau
diesen Ordner - Programmdatei und Startskript gehoeren zusammen."
fi

jar="$(cd "$(dirname "$jar")" && pwd)/$(basename "$jar")"
meldung "Programmdatei: $jar"

case "$jar" in
  *AppleSilicon*)
    if [ "$(uname -m)" != "arm64" ]; then
      meldung ""
      meldung "Hinweis: Diese Programmdatei ist fuer Macs ab M1 gebaut, dieser Mac hat einen"
      meldung "Intel-Prozessor. Der Start wird voraussichtlich scheitern. Fuer Intel-Macs gibt"
      meldung "es keine fertige Datei zum Herunterladen."
      meldung ""
    fi
    ;;
esac

# --- 3. Quarantaene des Jars entfernen -----------------------------------------------------
# Der eigentliche Zweck des Skripts. "xattr -p" fragt nur ab, ob die Markierung ueberhaupt da
# ist - bei einer selbst gebauten oder bereits entsperrten Datei bleibt alles unangetastet.

if xattr -p com.apple.quarantine "$jar" >/dev/null 2>&1; then
  if xattr -d com.apple.quarantine "$jar" 2>/dev/null; then
    meldung "Die Markierung 'aus dem Internet geladen' wurde entfernt."
  else
    abbruch "Die Markierung 'aus dem Internet geladen' liess sich nicht entfernen. Liegt die
Datei vielleicht auf einem schreibgeschuetzten Laufwerk? Kopieren Sie Programmdatei und
Startskript gemeinsam in einen Ordner, in dem Sie schreiben duerfen - etwa 'Downloads' -, und
versuchen Sie es erneut."
  fi
else
  meldung "Die Programmdatei ist bereits entsperrt."
fi

# --- 4. Java suchen ------------------------------------------------------------------------
# Nicht ueber "command -v java" gehen: Auf einem Mac ohne JDK gibt es unter /usr/bin/java
# einen Platzhalter, der nur einen Hinweisdialog aufmacht. /usr/libexec/java_home meldet
# dagegen verlaesslich, ob wirklich eine Laufzeit installiert ist.

hauptversion() {
  "$1" -version 2>&1 | sed -n '1s/.*version "\([0-9][0-9]*\).*/\1/p'
}

java_befehl=""
for kandidat in \
  "${JAVA_HOME:-}/bin/java" \
  "$(/usr/libexec/java_home -v 21 2>/dev/null)/bin/java" \
  "$(/usr/libexec/java_home 2>/dev/null)/bin/java"
do
  case "$kandidat" in /bin/java) continue ;; esac
  [ -x "$kandidat" ] || continue
  version="$(hauptversion "$kandidat")"
  if [ -n "$version" ] && [ "$version" -ge 21 ] 2>/dev/null; then
    java_befehl="$kandidat"
    break
  fi
done

if [ -z "$java_befehl" ]; then
  abbruch "Auf diesem Mac ist kein Java 21 oder neuer installiert.

$programm braucht eine Java-Laufzeit. Sie bekommen sie kostenlos unter
https://adoptium.net - waehlen Sie dort 'Temurin 21 (LTS)' fuer macOS und Ihren Prozessor
(Apple Silicon oder Intel). Nach der Installation dieses Skript erneut starten."
fi

meldung "Java:          $java_befehl ($("$java_befehl" -version 2>&1 | sed -n '1s/.*version "\([^"]*\)".*/\1/p'))"
meldung ""
meldung "$programm wird gestartet. Dieses Fenster bitte offen lassen, solange Sie mit dem"
meldung "Programm arbeiten."
meldung ""

# "exec" ersetzt das Skript durch Java - kein ueberfluessiger Prozess, und das Programm
# bekommt Abbruchsignale (Strg-C, Fenster schliessen) unmittelbar.
exec "$java_befehl" -jar "$jar"
