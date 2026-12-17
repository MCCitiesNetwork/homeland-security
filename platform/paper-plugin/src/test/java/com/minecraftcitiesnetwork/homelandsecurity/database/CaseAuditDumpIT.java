package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.config.PluginSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.CaseAudit;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.SplitCases;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationPersistenceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.ZoneId;
import java.util.Objects;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;


/**
 * The audit as a dry run over a copy of a real database: it reads, judges and writes a report, and
 * changes nothing.
 * <p>
 * Runs only when {@code build/audit-db.properties} names a database to read (host, port, database,
 * user, password). Point it at a restored dump with every migration applied, never at production.
 * {@code defendOthers} in that file is the server's {@code allow-defending-others}; the shipped
 * value, true, when it is left out. {@code zone} is the zone the server that wrote the database runs
 * in, such as {@code UTC}: a hit is stamped in that server's local time, and a step-in notice is read
 * against the hits in it. It is required, since this machine's own zone may not be the server's.
 */
class CaseAuditDumpIT {

    /** A plugin nothing was stubbed on, for code that only needs to be handed one. */
    private static final HomelandSecurity UNUSED_PLUGIN = Plugins.mock();

    private static final Path SETTINGS = Modules.plugin().resolve("build").resolve("audit-db.properties");
    private static final Path REPORT = Modules.plugin().resolve("build").resolve("audit-report.tsv");

    static boolean aDatabaseIsNamed() {
        return Files.exists(SETTINGS);
    }

    @Test
    @EnabledIf("aDatabaseIsNamed")
    void judgesEveryStoredCaseAndWritesAReport() throws IOException, SQLException {
        Properties settings = new Properties();
        try (InputStream in = Files.newInputStream(SETTINGS)) {
            settings.load(in);
        }
        PluginSettings.MysqlSettings mysql = new PluginSettings.MysqlSettings(true,
                settings.getProperty("host", ""), Integer.parseInt(settings.getProperty("port")),
                settings.getProperty("database", ""), settings.getProperty("user", "root"), settings.getProperty("password", ""), false);

        ZoneId hitsZone = ZoneId.of(Objects.requireNonNull(settings.getProperty("zone"),
                "audit-db.properties must name the zone the server runs in, as zone=UTC"));
        // The shipped rule: thirty seconds, eighty percent, defending others on, the shipped grace.
        AttributionRule current = new AttributionRule(30_000L, 0.8D,
                Boolean.parseBoolean(settings.getProperty("defendOthers", "true")), AttributionRule.DEFAULT.stepInGraceMs());

        Map<UUID, Map<UUID, AttributionRule>> chargedByCase = new HashMap<>();
        Map<UUID, String> statusByCase = new HashMap<>();
        Set<UUID> leftToAPerson = new HashSet<>();
        String url = "jdbc:mysql://" + mysql.host() + ":" + mysql.port() + "/" + mysql.database() + "?useSSL=false";
        try (Connection connection = connect(url, mysql);
             Statement statement = connection.createStatement()) {
            try (ResultSet rows = statement.executeQuery("""
                    SELECT investigationUniqueIdentifier, criminalUniqueIdentifier,
                           judgedWindowMs, judgedShare, judgedDefendOthers, actorIdentifier, judgedStepInGraceMs
                    FROM WantedLevelHistory charge
                    WHERE investigationUniqueIdentifier IS NOT NULL
                      AND newWantedLevel > previousWantedLevel
                      AND NOT EXISTS (SELECT 1 FROM WantedLevelHistory removal
                                      WHERE removal.removesChangeUuid = charge.changeUuid)
                    """)) {
                while (rows.next()) {
                    // As the command does: a case a person filed a point under is left to them.
                    if (!"system:case-solved".equals(rows.getString(6))) {
                        leftToAPerson.add(UUID.fromString(rows.getString(1)));
                    }
                    long window = rows.getLong(3);
                    boolean carriesRule = !rows.wasNull();
                    // NULL on a point stored before V14, which is judged with the grace as it stands.
                    long storedGrace = rows.getLong(7);
                    long grace = rows.wasNull() ? current.stepInGraceMs() : storedGrace;
                    // A point that carries no rule is judged by the rule as it stands.
                    AttributionRule filedUnder = !carriesRule
                            ? current
                            : new AttributionRule(window, rows.getDouble(4), rows.getBoolean(5), grace);
                    chargedByCase.computeIfAbsent(UUID.fromString(rows.getString(1)), _ -> new HashMap<>())
                            .put(UUID.fromString(rows.getString(2)), filedUnder);
                }
            }
            try (ResultSet rows = statement.executeQuery(
                    "SELECT investigationUniqueIdentifier, status FROM Investigation")) {
                while (rows.next()) {
                    statusByCase.put(UUID.fromString(rows.getString(1)), rows.getString(2));
                }
            }
        }

        HomelandDatabase database = new HomelandDatabase(mysql, DatabaseMappers.ALL, Loggers.quiet("CaseAuditDumpIT"));
        Map<UUID, MurderInvestigationDtoBuilder> builders;
        try {
            builders = new MurderInvestigationPersistenceService(database, UNUSED_PLUGIN, Loggers.quiet("CaseAuditDumpIT"),
                    UNUSED_PLUGIN::investigationLifecycleConfig,
                    UNUSED_PLUGIN::profileService, UNUSED_PLUGIN::investigationManager, UNUSED_PLUGIN::crimeSceneManager, UNUSED_PLUGIN::emergencyManager,
                    UNUSED_PLUGIN::npcManager)
                    .loadBuildersAsync().join();
        } finally {
            database.close();
        }

        Map<String, Integer> counts = new TreeMap<>();
        List<String> lines = new ArrayList<>();
        lines.add("action\tstatus\tcase\tcharged\tcleared\tcleared only with the case before");
        int judged = 0;
        int unreadable = 0;
        Map<UUID, SplitCases.StoredCase> stored = new LinkedHashMap<>();
        for (Map.Entry<UUID, MurderInvestigationDtoBuilder> entry : builders.entrySet()) {
            MurderInvestigationDto dto;
            try {
                dto = entry.getValue().build();
            } catch (RuntimeException incomplete) {
                unreadable++;
                continue;
            }
            if (!(dto.corpse() instanceof EntityCorpseDto corpse)) {
                unreadable++;
                continue;
            }
            stored.put(entry.getKey(), new SplitCases.StoredCase(dto.fight(), corpse.entityUniqueIdentifier()));
        }
        // As the auditor does: a case from before 2.0.0 is read again with the deaths just before it.
        NavigableMap<Long, List<SplitCases.StoredCase>> byDeath = SplitCases.byDeath(stored.values());
        for (Map.Entry<UUID, SplitCases.StoredCase> entry : stored.entrySet()) {
            UUID caseId = entry.getKey();
            SplitCases.StoredCase one = entry.getValue();
            if (leftToAPerson.contains(caseId)) {
                continue;
            }
            judged++;
            Map<UUID, AttributionRule> charged = chargedByCase.getOrDefault(caseId, Map.of());

            Optional<CaseAudit.Finding> alone = CaseAudit.judge(one.fight(), one.victim(), charged, current);
            Optional<CaseAudit.Finding> finding = CaseAudit.judge(one.fight(), one.victim(), charged, current,
                    (player, rule) -> SplitCases.cleared(one, player, rule,
                            SplitCases.neighbours(one, byDeath, SplitCases.reach(charged.values(), current)), byDeath, hitsZone));
            if (finding.isEmpty()) {
                counts.merge("stands, or nothing firm", 1, Integer::sum);
                continue;
            }
            CaseAudit.Finding found = finding.get();
            Set<UUID> across = new HashSet<>(found.cleared());
            alone.ifPresent(single -> across.removeAll(single.cleared()));
            counts.merge(found.action() + (charged.isEmpty() ? ", nobody charged" : ", somebody charged"), 1, Integer::sum);
            counts.merge("players cleared", found.cleared().size(), Integer::sum);
            counts.merge("players cleared only with the case before", across.size(), Integer::sum);
            lines.add(found.action() + "\t" + statusByCase.getOrDefault(caseId, "?") + "\t" + caseId + "\t"
                    + charged.size() + "\t" + found.cleared() + "\t" + across);
        }

        List<String> summary = new ArrayList<>();
        summary.add("# judged " + judged + ", unreadable " + unreadable);
        counts.forEach((key, count) -> summary.add("# " + key + ": " + count));
        summary.addAll(lines);
        Files.write(REPORT, summary);

        Assertions.assertThat(judged).isPositive();
    }

    /** Fails when the copy is named and cannot be reached: a run that read nothing must not look like one that did. */
    private static Connection connect(String url, PluginSettings.MysqlSettings mysql) {
        try {
            return DriverManager.getConnection(url, mysql.user(), mysql.password());
        } catch (SQLException unreachable) {
            throw new IllegalStateException("The database " + SETTINGS + " names cannot be reached", unreachable);
        }
    }
}
