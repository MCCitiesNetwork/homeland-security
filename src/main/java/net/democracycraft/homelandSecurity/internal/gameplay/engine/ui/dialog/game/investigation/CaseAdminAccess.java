package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

/**
 * Which Case Admin controls a viewer gets. The screen asks this when it is built, and each handler
 * asks it again on click.
 *
 * @param adminTools  the viewer holds {@code homelandsecurity.admin.tools}
 * @param setStatus   the viewer holds {@code homelandsecurity.investigation.status}, which
 *                    {@code /hs admin investigation status} also asks for
 * @param caseLive    the screen may change the case: it was not opened read-only, and the case is
 *                    still the one in play
 * @param eraserReady the record eraser is built, so a delete can take the case off the records
 */
record CaseAdminAccess(boolean adminTools, boolean setStatus, boolean caseLive, boolean eraserReady) {

    /** The Case Admin button on the case screen, and the screen itself. */
    boolean mayOpen() {
        return adminTools && caseLive;
    }

    /** The status option and Save Status. */
    boolean maySetStatus() {
        return mayOpen() && setStatus;
    }

    /** The add box, Add Detective, and a Remove button per detective. */
    boolean mayManageDetectives() {
        return mayOpen();
    }

    /** Item clues, and Give Items on it. {@code /hs admin investigation clues} needs only the admin node. */
    boolean mayHandOutClues() {
        return mayOpen();
    }

    /** A Set Progress button per detective, and the form it opens. */
    boolean maySetProgress() {
        return mayOpen();
    }

    /** Delete Case. */
    boolean mayDelete() {
        return mayOpen() && eraserReady;
    }
}
