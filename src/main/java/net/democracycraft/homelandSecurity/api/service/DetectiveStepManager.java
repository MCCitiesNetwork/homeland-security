package net.democracycraft.homelandSecurity.api.service;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStepProvider;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Walks detectives through their investigations: knows each investigation's step sequence, which
 * step each detective is on, and keeps the current step in their action bar.
 * <p>
 * Detectives enter the system when they log in and leave it when they disconnect. The action bar is
 * on by default and each detective may switch theirs off; with several active investigations it
 * follows the one most recently joined, unless the detective pins one from the steps menu or
 * {@code /hs steps set}. The one thing that moves it on its own is finishing a search: the steps
 * then take up another case of theirs that has not been searched yet, if any is left.
 * <p>
 * The generic methods bind to the investigation the caller holds, mirroring
 * {@code InvestigationManager#getInvestigationsByType}: ask with a {@code MurderInvestigation} and
 * the steps come back as {@code InvestigationStep<MurderInvestigation>}.
 */
public interface DetectiveStepManager {

    /**
     * Registers a provider for one kind of investigation. Providers are consulted in registration
     * order; the first whose investigation class covers the live investigation supplies its steps.
     *
     * @param provider            the provider to add
     * @param <InvestigationType> the investigation kind the provider knows
     */
    <InvestigationType extends Investigation<?, ?>> void registerProvider(@NotNull InvestigationStepProvider<InvestigationType> provider);

    /**
     * The step sequence of an investigation, first to last.
     *
     * @param investigation       the investigation
     * @param <InvestigationType> the investigation's kind, bound from the argument
     * @return the steps, or an empty list when no provider knows this kind
     */
    @NotNull <InvestigationType extends Investigation<?, ?>> List<InvestigationStep<InvestigationType>> getSteps(@NotNull InvestigationType investigation);

    /**
     * The first step the detective has not finished yet.
     *
     * @param detective           the detective
     * @param investigation       the investigation
     * @param <InvestigationType> the investigation's kind, bound from the argument
     * @return a future resolving to the current step, or empty when every step is complete
     */
    @NotNull <InvestigationType extends Investigation<?, ?>> CompletableFuture<Optional<InvestigationStep<InvestigationType>>> getCurrentStep(
            @NotNull Player detective,
            @NotNull InvestigationType investigation
    );

    /**
     * Starts following a player: resolves which of their investigations the action bar should show
     * and begins ticking it. Called on login; safe to call again.
     *
     * @param player the player to follow
     */
    void trackDetective(@NotNull Player player);

    /**
     * Stops following a player and drops their state. Called on disconnect.
     *
     * @param playerUniqueIdentifier the player to drop
     */
    void untrackDetective(@NotNull UUID playerUniqueIdentifier);

    /**
     * Whether this detective's action bar is currently on.
     *
     * @param playerUniqueIdentifier the detective
     * @return true when the bar is shown
     */
    boolean isActionBarEnabled(@NotNull UUID playerUniqueIdentifier);

    /**
     * Switches this detective's action bar on or off. Off clears the bar immediately rather than
     * letting the last frame linger until it fades.
     *
     * @param player  the detective
     * @param enabled whether the bar should show
     */
    void setActionBarEnabled(@NotNull Player player, boolean enabled);

    /**
     * Pins the action bar to one investigation, overriding the most-recently-joined default. The
     * pin only holds while the investigation stays workable; when it closes, the bar falls back to
     * the default again.
     *
     * @param player                        the detective
     * @param investigationUniqueIdentifier the investigation to follow
     */
    void pinInvestigation(@NotNull Player player, @NotNull UUID investigationUniqueIdentifier);

    /**
     * Records that a detective just joined an investigation, making it their action bar's default.
     * Called by the claim flow; an explicit pin still wins.
     *
     * @param playerUniqueIdentifier        the detective
     * @param investigationUniqueIdentifier the investigation they joined
     */
    void notifyJoinedInvestigation(@NotNull UUID playerUniqueIdentifier, @NotNull UUID investigationUniqueIdentifier);

    /**
     * The investigation this detective's action bar is currently following, pin or default.
     *
     * @param playerUniqueIdentifier the detective
     * @return the followed investigation, or empty when none is active
     */
    @NotNull Optional<UUID> getFollowedInvestigation(@NotNull UUID playerUniqueIdentifier);

    /**
     * Records that a detective just finished searching a crime scene, so the steps can move to
     * another case of theirs that has not been searched yet.
     * <p>
     * A search finishing is the one moment a detective is provably free of one scene, and a scene
     * nobody searches goes cold on its own clock. Called by the search minigame once the case has
     * reached {@code SEARCHED}; when nothing they hold is left unsearched this does nothing and the
     * steps carry on to the evidence scanner as before.
     *
     * @param detective                             the detective who ran the search
     * @param searchedInvestigationUniqueIdentifier the case whose scene was just searched
     */
    void notifySearchCompleted(@NotNull Player detective, @NotNull UUID searchedInvestigationUniqueIdentifier);

    /**
     * Recomputes the detective's current step on an investigation now, instead of waiting for the
     * periodic refresh. Called when a screen is about to show step state.
     *
     * @param detective     the detective
     * @param investigation the investigation to refresh
     * @return a future completing once the cached step is up to date
     */
    @NotNull CompletableFuture<Void> refresh(@NotNull Player detective, @NotNull Investigation<?, ?> investigation);
}
