package de.foerderverein.kasse.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import de.foerderverein.kasse.domain.Briefvorlage;
import de.foerderverein.kasse.service.MitgelieferteVorlagen;

class AppContextTest {

    /** Die ganze Kette hinter den mitgelieferten Serienbriefvorlagen: Eine frisch angelegte Kasse
     * bekommt sie beim Oeffnen, und beim naechsten Oeffnen derselben Kasse passiert nichts mehr -
     * auch nicht, wenn jemand eine davon geloescht hat. */
    @Test
    void eineNeueKasseBekommtDieMitgeliefertenVorlagenGenauEinmal() throws IOException {
        Path datei = Files.createTempDirectory("kasse-appcontext").resolve("kasse.db");

        AppContext ctx = AppContext.create(datei);

        assertEquals(MitgelieferteVorlagen.ALLE.size(), ctx.briefvorlageService.findAll().size());
        for (Briefvorlage vorlage : ctx.briefvorlageService.findAll()) {
            assertTrue(Files.exists(ctx.briefvorlageService.pfadZuDatei(vorlage)),
                    "Word-Datei fehlt: " + vorlage.getName());
        }

        ctx.briefvorlageService.entfernen(ctx.briefvorlageService.findAll().get(0));
        AppContext erneut = AppContext.create(datei);

        assertEquals(MitgelieferteVorlagen.ALLE.size() - 1, erneut.briefvorlageService.findAll().size(),
                "Eine geloeschte Vorlage darf beim naechsten Start nicht zurueckkommen");
    }
}
