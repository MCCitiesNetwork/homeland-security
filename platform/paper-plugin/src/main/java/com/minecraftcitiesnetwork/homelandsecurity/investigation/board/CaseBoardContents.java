package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationManagerImp;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * What one viewer may see, sorted into the four sections.
 * <p>
 * Gathered in one pass so the hub's counts and the screen behind each button are built from the
 * same moment. Two passes could disagree - a button reading "Unclaimed (3)" opening a list of two -
 * which is exactly the kind of drift the old two-screen split produced.
 */
public final class CaseBoardContents {

    private final @NotNull Map<EmergencyReportDto, Investigation<?, ?>> unclaimed;
    private final @NotNull List<Investigation<?, ?>> yours;
    private final @NotNull List<Investigation<?, ?>> others;
    private final @NotNull List<Investigation<?, ?>> closed;
    /** The closed cases in the order the manager handed them over, before the sort, for {@link #sameCases}. */
    private final @NotNull List<Investigation<?, ?>> closedAsFound;
    private final @NotNull UUID viewerId;
    private final boolean seeOthers;
    private final boolean seeAllClosed;
    private final @NotNull Set<UUID> unclaimedCaseIds = new HashSet<>();
    /**
     * The text the Closed list's find box matches, kept once every name in it has been looked up.
     * Kept for this board only: a case's detectives can change, so a refreshed board builds it again.
     */
    private final @NotNull Map<Investigation<?, ?>, String> searchTexts = new IdentityHashMap<>();
    /** The players each case names, gathered once for this board, for the find text and the names it needs. */
    private final @NotNull Map<Investigation<?, ?>, CaseFacts> facts = new IdentityHashMap<>();
    /** Each player's display name, looked up once however many cases they are in. */
    private final @NotNull Map<UUID, String> names = new HashMap<>();

    private CaseBoardContents(
            @NotNull Map<EmergencyReportDto, Investigation<?, ?>> unclaimed,
            @NotNull List<Investigation<?, ?>> yours,
            @NotNull List<Investigation<?, ?>> others,
            @NotNull List<Investigation<?, ?>> closed,
            @NotNull List<Investigation<?, ?>> closedAsFound,
            @NotNull UUID viewerId,
            boolean seeOthers,
            boolean seeAllClosed) {
        this.unclaimed = unclaimed;
        this.yours = yours;
        this.others = others;
        this.closed = closed;
        this.closedAsFound = closedAsFound;
        this.viewerId = viewerId;
        this.seeOthers = seeOthers;
        this.seeAllClosed = seeAllClosed;
        unclaimed.values().forEach(investigation -> unclaimedCaseIds.add(investigation.uniqueIdentifier()));
    }

    /** Fetches the outstanding reports, then sorts everything the viewer may see. */
    public static @NotNull CompletableFuture<CaseBoardContents> gather(
            @NotNull Player viewer, @NotNull InvestigationHost plugin) {
        return plugin.emergencyManager().allReports()
                .thenApply(reports -> sort(viewer, plugin, new ArrayList<>(reports)));
    }

    /**
     * Re-sorts the cases against the reports already fetched, for a redraw that must not block. Only
     * the names already looked up are carried over. Every other thing is read off the cases again,
     * since a case's status and detectives can change while the board is open. While the closed cases
     * are the same ones, their sorted list is kept as it was: a closed case's death does not move.
     * <p>
     * A viewer who may see only their own cases has them read off the detective index, not off every
     * case there is: Back to the board then costs their cases, not the server's.
     */
    public @NotNull CaseBoardContents refreshed(@NotNull Player viewer, @NotNull InvestigationHost plugin) {
        return sort(viewer, plugin, new ArrayList<>(unclaimed.keySet()), this);
    }

    /** The cases of a first read, with the Closed list sorted. */
    private static @NotNull CaseBoardContents sort(
            @NotNull Player viewer,
            @NotNull InvestigationHost plugin,
            @NotNull List<EmergencyReportDto> reports) {
        Classified found = classify(viewer, plugin, reports);
        return new CaseBoardContents(found.unclaimed(), found.yours(), found.others(),
                CaseFind.newestFirst(found.closed(), Function.identity()), found.closed(),
                viewer.getUniqueId(), found.seeOthers(), found.seeAllClosed());
    }

    private static @NotNull CaseBoardContents sort(
            @NotNull Player viewer,
            @NotNull InvestigationHost plugin,
            @NotNull List<EmergencyReportDto> reports,
            @NotNull CaseBoardContents previous) {
        Classified found = classify(viewer, plugin, reports);
        // The Closed list is newest death first, so a page turn or a new find sorts nothing. A list of
        // the same cases is already in that order: a closed case's death does not move.
        List<Investigation<?, ?>> sortedClosed = sameCases(previous.closedAsFound, found.closed())
                ? previous.closed
                : CaseFind.newestFirst(found.closed(), Function.identity());
        CaseBoardContents contents = new CaseBoardContents(found.unclaimed(), found.yours(), found.others(),
                sortedClosed, found.closed(), viewer.getUniqueId(), found.seeOthers(), found.seeAllClosed());
        contents.names.putAll(previous.names);
        return contents;
    }

    /** The cases the viewer sees, in the section each belongs to. */
    private record Classified(@NotNull Map<EmergencyReportDto, Investigation<?, ?>> unclaimed,
                              @NotNull List<Investigation<?, ?>> yours,
                              @NotNull List<Investigation<?, ?>> others,
                              @NotNull List<Investigation<?, ?>> closed,
                              boolean seeOthers, boolean seeAllClosed) {
    }

    private static @NotNull Classified classify(
            @NotNull Player viewer,
            @NotNull InvestigationHost plugin,
            @NotNull List<EmergencyReportDto> reports) {
        Map<EmergencyReportDto, Investigation<?, ?>> unclaimed = unclaimed(plugin.investigationManager(), reports);
        List<Investigation<?, ?>> yours = new ArrayList<>();
        List<Investigation<?, ?>> others = new ArrayList<>();
        List<Investigation<?, ?>> closed = new ArrayList<>();

        boolean seeOthers = CaseSection.OTHERS.visibleTo(viewer);
        boolean seeAllClosed = CaseSection.CLOSED.widenedFor(viewer);

        for (Investigation<?, ?> investigation : visibleCases(plugin.investigationManager(), viewer.getUniqueId(),
                seeOthers || seeAllClosed)) {
            boolean mine = investigation.isDetective(viewer.getUniqueId());

            if (investigation.status().isClosed()) {
                if (mine || seeAllClosed) {
                    closed.add(investigation);
                }
            } else if (mine) {
                yours.add(investigation);
            } else if (seeOthers && !investigation.detectives().isEmpty()) {
                others.add(investigation);
            }
        }
        return new Classified(unclaimed, yours, others, closed, seeOthers, seeAllClosed);
    }

    /**
     * The cases the board could show: every case for a viewer who may see other detectives', else
     * only those the viewer is a detective on.
     */
    private static @NotNull Collection<Investigation<?, ?>> visibleCases(@NotNull InvestigationManagerImp cases,
                                                                        @NotNull UUID viewerId, boolean seesOthers) {
        // The manager's live view, walked once here: no copy of every case on each open of Home or the board.
        return seesOthers ? cases.investigationsView() : cases.getInvestigationsByDetectiveUniqueIdentifier(viewerId);
    }

    /**
     * Whether the two lists hold the same case objects in the same order. The manager hands the same
     * cases over in the same order while nothing is added or removed, so this needs no set; when the
     * order does change, the list is only sorted again.
     */
    private static boolean sameCases(@NotNull List<Investigation<?, ?>> before,
                                     @NotNull List<Investigation<?, ?>> now) {
        if (before.size() != now.size()) {
            return false;
        }
        for (int index = 0; index < before.size(); index++) {
            if (before.get(index) != now.get(index)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The reports whose case no detective holds, each with its case, in the order given. A report
     * whose case has since been taken is not unclaimed any more, whatever the report row still says.
     * The Unclaimed section and Emergency Calls both read this.
     */
    public static @NotNull Map<EmergencyReportDto, Investigation<?, ?>> unclaimed(
            @NotNull InvestigationManager cases, @NotNull Collection<EmergencyReportDto> reports) {
        Map<EmergencyReportDto, Investigation<?, ?>> unclaimed = new LinkedHashMap<>();
        for (EmergencyReportDto report : reports) {
            Optional<Investigation<?, ?>> investigation = cases.getInvestigation(report.investigationId());
            if (investigation.isPresent() && investigation.orElseThrow().detectives().isEmpty()) {
                unclaimed.put(report, investigation.orElseThrow());
            }
        }
        return unclaimed;
    }

    public int countFor(@NotNull CaseSection section) {
        return switch (section) {
            case UNCLAIMED -> unclaimed.size();
            case YOURS -> yours.size();
            case OTHERS -> others.size();
            case CLOSED -> closed.size();
        };
    }

    /** The cases in a section, in the order they should be listed: the Closed section newest death first. */
    public @NotNull List<Investigation<?, ?>> casesIn(@NotNull CaseSection section) {
        return switch (section) {
            case UNCLAIMED -> new ArrayList<>(unclaimed.values());
            case YOURS -> yours;
            case OTHERS -> others;
            case CLOSED -> closed;
        };
    }

    /**
     * Every case the board holds for this viewer, each once. Yours, Others and Closed never share a
     * case, but a reported case can sit in Unclaimed as well, such as a closed case nobody claimed, so
     * only the reported few are held in a set.
     */
    public @NotNull Collection<Investigation<?, ?>> cases() {
        Set<Investigation<?, ?>> reported = Collections.newSetFromMap(new IdentityHashMap<>());
        reported.addAll(unclaimed.values());
        List<Investigation<?, ?>> cases =
                new ArrayList<>(reported.size() + yours.size() + others.size() + closed.size());
        cases.addAll(reported);
        Stream.of(yours, others, closed)
                .flatMap(List::stream)
                .filter(investigation -> !reported.contains(investigation))
                .forEach(cases::add);
        return cases;
    }

    /**
     * The section this case sits in on the board now, or empty when the board does not show it to
     * this viewer. Read off the case as it stands, by the rule the board was sorted with, so a find
     * by player or reference need not walk every case on the board.
     */
    public @NotNull Optional<CaseSection> sectionOf(@NotNull Investigation<?, ?> investigation) {
        if (investigation.detectives().isEmpty()
                && unclaimedCaseIds.contains(investigation.uniqueIdentifier())) {
            return Optional.of(CaseSection.UNCLAIMED);
        }
        return heldSection(investigation, viewerId, seeOthers, seeAllClosed);
    }

    /**
     * The section {@code investigation} would sit in on {@code viewer}'s board, or empty when the board
     * would not show it to them. For a command that opens one case: it reads no reports, so a case
     * nobody holds that can still be claimed is Unclaimed, as its report would put it.
     */
    public static @NotNull Optional<CaseSection> sectionFor(@NotNull Player viewer, @NotNull Investigation<?, ?> investigation) {
        if (investigation.detectives().isEmpty() && investigation.status().isClaimable()) {
            return Optional.of(CaseSection.UNCLAIMED);
        }
        return heldSection(investigation, viewer.getUniqueId(), CaseSection.OTHERS.visibleTo(viewer),
                CaseSection.CLOSED.widenedFor(viewer));
    }

    /**
     * Whether {@code viewer}'s board shows {@code investigation} as a row they can open, by
     * {@link #sectionFor} and {@link CaseBoardRows#opens}. What a command suggests to them, and what
     * a record summary's Open Investigation asks.
     */
    public static boolean opensFor(@NotNull Player viewer, @NotNull Investigation<?, ?> investigation) {
        return sectionFor(viewer, investigation).map(section -> CaseBoardRows.opens(viewer, section)).orElse(false);
    }

    /** The section of a case that is not Unclaimed, by the rule the board is sorted with, or empty when it is not shown. */
    private static @NotNull Optional<CaseSection> heldSection(@NotNull Investigation<?, ?> investigation, @NotNull UUID viewerId,
                                                              boolean seeOthers, boolean seeAllClosed) {
        boolean mine = investigation.isDetective(viewerId);
        if (investigation.status().isClosed()) {
            return mine || seeAllClosed ? Optional.of(CaseSection.CLOSED) : Optional.empty();
        }
        if (mine) {
            return Optional.of(CaseSection.YOURS);
        }
        return seeOthers && !investigation.detectives().isEmpty() ? Optional.of(CaseSection.OTHERS) : Optional.empty();
    }

    /**
     * The text the Closed list's find box matches for {@code investigation}, from the names
     * {@link #learn} was given. A player not looked up reads as the unknown name, and a text that
     * read one is not kept, so it is built again once their name is in.
     */
    public @NotNull String searchText(@NotNull Investigation<?, ?> investigation) {
        String kept = searchTexts.get(investigation);
        if (kept != null) {
            return kept;
        }
        CaseFacts facts = facts(investigation);
        String text = CaseFind.searchText(facts, id -> names.getOrDefault(id, PlayerNames.unknownName()));
        if (names.keySet().containsAll(facts.players())) {
            searchTexts.put(investigation, text);
        }
        return text;
    }

    /**
     * The players {@code cases} name, victims, suspects and detectives, whose names have not been
     * looked up yet. A find asks this of the cases its filters keep, looks them up off the main
     * thread, and hands them to {@link #learn}.
     */
    public @NotNull Set<UUID> unresolvedNames(@NotNull Collection<? extends Investigation<?, ?>> cases) {
        Set<UUID> unresolved = new LinkedHashSet<>();
        for (Investigation<?, ?> investigation : cases) {
            if (!searchTexts.containsKey(investigation)) {
                unresolved.addAll(facts(investigation).players());
            }
        }
        unresolved.removeAll(names.keySet());
        return unresolved;
    }

    /**
     * Keeps the names a lookup answered, for the rest of this board and the boards refreshed from it.
     * A player nobody knows comes as the unknown name, so is not asked again; a player whose lookup
     * failed is not given, so the next find asks for them again.
     */
    public void learn(@NotNull Map<UUID, String> answered) {
        names.putAll(answered);
    }

    /** The players {@code investigation} names, gathered the first time this board asks. */
    private @NotNull CaseFacts facts(@NotNull Investigation<?, ?> investigation) {
        return facts.computeIfAbsent(investigation, CaseFacts::of);
    }

    /** The report a claimable case came from, so its row can open the screen that claims it. */
    public @NotNull Map<EmergencyReportDto, Investigation<?, ?>> unclaimedReports() {
        return unclaimed;
    }

    public boolean isEmpty() {
        return unclaimed.isEmpty() && yours.isEmpty() && others.isEmpty() && closed.isEmpty();
    }
}
