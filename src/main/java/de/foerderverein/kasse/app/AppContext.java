package de.foerderverein.kasse.app;

import java.io.IOException;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import de.foerderverein.kasse.config.AppConfig;
import de.foerderverein.kasse.hbci.CredentialStore;
import de.foerderverein.kasse.hbci.HbciImportService;
import de.foerderverein.kasse.persistence.AktivitaetRepository;
import de.foerderverein.kasse.persistence.AuditLogRepository;
import de.foerderverein.kasse.persistence.BelegRepository;
import de.foerderverein.kasse.persistence.BriefvorlageRepository;
import de.foerderverein.kasse.persistence.BuchungRepository;
import de.foerderverein.kasse.persistence.Database;
import de.foerderverein.kasse.persistence.GeschaeftsjahrRepository;
import de.foerderverein.kasse.persistence.KategorieRepository;
import de.foerderverein.kasse.persistence.KontoRepository;
import de.foerderverein.kasse.persistence.MitgliedRepository;
import de.foerderverein.kasse.persistence.SpendenbescheinigungRepository;
import de.foerderverein.kasse.persistence.VereinRepository;
import de.foerderverein.kasse.service.AktivitaetService;
import de.foerderverein.kasse.service.BelegService;
import de.foerderverein.kasse.service.BerichtService;
import de.foerderverein.kasse.service.BriefvorlageService;
import de.foerderverein.kasse.service.BuchungService;
import de.foerderverein.kasse.service.GeschaeftsjahrService;
import de.foerderverein.kasse.service.KategorieService;
import de.foerderverein.kasse.service.KontobewegungenExportService;
import de.foerderverein.kasse.service.KontoService;
import de.foerderverein.kasse.service.MitgliedService;
import de.foerderverein.kasse.service.MitgliederlisteService;
import de.foerderverein.kasse.service.SerienbriefService;
import de.foerderverein.kasse.service.SicherheitskopieService;
import de.foerderverein.kasse.service.SpendenbescheinigungService;
import de.foerderverein.kasse.service.VereinService;

/** Bewusst kein DI-Framework (Guice/Spring) - bei dieser Groesse reicht eine simple, manuell
 * verdrahtete Composition Root, die beim Start einmal aufgebaut wird.
 *
 * <p>Die Services entstehen im Konstruktor und werden den Feldern direkt zugewiesen. Vorher ging
 * das ueber einen Konstruktor mit sechzehn Parametern, den create(...) befuellte: Ein neuer
 * Service war dann an vier Stellen nachzutragen, und die Reihenfolge der Parameter musste zur
 * Reihenfolge der Felder passen - ein Vertippen fiel nur auf, wenn sich die Typen unterschieden. */
public final class AppContext {

    private static final Logger LOG = LoggerFactory.getLogger(AppContext.class);

    public final KontoService kontoService;
    public final KategorieService kategorieService;
    public final BuchungService buchungService;
    public final MitgliedService mitgliedService;
    public final AktivitaetService aktivitaetService;
    public final BelegService belegService;
    public final GeschaeftsjahrService geschaeftsjahrService;
    public final BerichtService berichtService;
    public final MitgliederlisteService mitgliederlisteService;
    public final KontobewegungenExportService kontobewegungenExportService;
    public final SicherheitskopieService sicherheitskopieService;
    public final BriefvorlageService briefvorlageService;
    public final SerienbriefService serienbriefService;
    public final HbciImportService hbciImportService;
    public final CredentialStore credentialStore;
    public final VereinService vereinService;
    public final SpendenbescheinigungService spendenbescheinigungService;

    private AppContext(Path databaseFile) {
        Database database = new Database(databaseFile);
        boolean datenbankNeuAngelegt = database.migrate();

        Path belegeVerzeichnis = AppConfig.belegeVerzeichnis(databaseFile);
        Path vorlagenVerzeichnis = AppConfig.vorlagenVerzeichnis(databaseFile);

        KontoRepository kontoRepository = new KontoRepository(database);
        KategorieRepository kategorieRepository = new KategorieRepository(database);
        BuchungRepository buchungRepository = new BuchungRepository(database);
        MitgliedRepository mitgliedRepository = new MitgliedRepository(database);
        AktivitaetRepository aktivitaetRepository = new AktivitaetRepository(database);
        BelegRepository belegRepository = new BelegRepository(database);
        BriefvorlageRepository briefvorlageRepository = new BriefvorlageRepository(database);
        GeschaeftsjahrRepository geschaeftsjahrRepository = new GeschaeftsjahrRepository(database);
        AuditLogRepository auditLogRepository = new AuditLogRepository(database);
        VereinRepository vereinRepository = new VereinRepository(database);
        CredentialStore credentialStore = new CredentialStore();
        MitgliedService mitgliedService = new MitgliedService(mitgliedRepository, auditLogRepository);
        GeschaeftsjahrService geschaeftsjahrService = new GeschaeftsjahrService(geschaeftsjahrRepository);
        MitgliederlisteService mitgliederlisteService = new MitgliederlisteService(mitgliedService);
        BerichtService berichtService = new BerichtService(buchungRepository, kategorieRepository,
                aktivitaetRepository, mitgliedService, geschaeftsjahrService, vereinRepository);
        KontobewegungenExportService kontobewegungenExportService = new KontobewegungenExportService(
                buchungRepository, kontoRepository, kategorieRepository, aktivitaetRepository,
                geschaeftsjahrService);
        BriefvorlageService briefvorlageService = new BriefvorlageService(briefvorlageRepository, vorlagenVerzeichnis);
        if (datenbankNeuAngelegt) {
            // Eine frische Kasse startet mit den mitgelieferten Serienbriefvorlagen. Nur hier,
            // nicht bei jedem Start: Wer eine Vorlage loescht, soll sie nicht wiederfinden -
            // nachholen laesst sich das jederzeit in der Vorlagenverwaltung.
            try {
                int angelegt = briefvorlageService.legeMitgelieferteVorlagenAn();
                LOG.info("{} mitgelieferte Serienbriefvorlagen angelegt", angelegt);
            } catch (IOException e) {
                // Kein Grund, das Oeffnen der Kasse scheitern zu lassen - die Vorlagen sind
                // Beigabe, und die Schaltflaeche in der Vorlagenverwaltung holt sie nach.
                LOG.warn("Mitgelieferte Serienbriefvorlagen konnten nicht angelegt werden", e);
            }
        }

        this.kontoService = new KontoService(kontoRepository);
        this.kategorieService = new KategorieService(kategorieRepository);
        this.buchungService = new BuchungService(buchungRepository, geschaeftsjahrRepository, geschaeftsjahrService,
                auditLogRepository, kategorieRepository, aktivitaetRepository);
        this.mitgliedService = mitgliedService;
        this.aktivitaetService = new AktivitaetService(aktivitaetRepository);
        this.belegService = new BelegService(belegRepository, geschaeftsjahrService, belegeVerzeichnis);
        this.geschaeftsjahrService = geschaeftsjahrService;
        this.berichtService = berichtService;
        this.mitgliederlisteService = mitgliederlisteService;
        this.kontobewegungenExportService = kontobewegungenExportService;
        this.sicherheitskopieService = new SicherheitskopieService(kontobewegungenExportService, berichtService,
                mitgliederlisteService, this.kontoService, geschaeftsjahrService, buchungRepository,
                belegeVerzeichnis, vorlagenVerzeichnis, databaseFile);
        this.briefvorlageService = briefvorlageService;
        this.serienbriefService = new SerienbriefService(vorlagenVerzeichnis, vereinRepository);
        this.hbciImportService = new HbciImportService(buchungRepository, credentialStore);
        this.credentialStore = credentialStore;
        this.vereinService = new VereinService(vereinRepository);
        this.spendenbescheinigungService = new SpendenbescheinigungService(vereinRepository,
                new SpendenbescheinigungRepository(database));
    }

    public static AppContext create(Path databaseFile) {
        return new AppContext(databaseFile);
    }
}
