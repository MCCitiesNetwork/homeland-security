package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.LongestJailTime;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.Parsed;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ShippedConfigs;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.OptionalLong;
import java.util.function.Predicate;

/**
 * Who is held to {@code max-jail-time-hours}, and how far: the policy every form asks before it takes
 * a jail time.
 */
class JailTimeLimitTest {

    private static final String JAILING = "game-config/jailing-config.yml";

    /** An officer who may jail, and nothing more. */
    private static final Predicate<String> OFFICER = HomelandSecurityPermission.JAIL_PLAYER.permission()::equals;

    /** Staff with the admin tools, whom the admin commands hold to no limit either. */
    private static final Predicate<String> STAFF = HomelandSecurityPermission.ADMIN_TOOLS.permission()::equals;

    /** Two charges of 48 hours each, as the jailing form adds them up. */
    private static final long TWO_48_HOUR_CHARGES = 2 * 48 * 60;

    @TempDir
    Path dataFolder;

    /** The shipped jail settings, with {@code max-jail-time-hours} written as {@code hours}. */
    private JailingSettings settings(int hours) throws IOException {
        Path file = dataFolder.resolve(JAILING);
        Files.createDirectories(file.getParent());
        String shipped = Files.readString(Modules.plugin().resolve("src/main/resources").resolve(JAILING));
        Files.writeString(file, shipped.replaceFirst("(?m)^max-jail-time-hours: .*$", "max-jail-time-hours: " + hours));
        return ShippedConfigs.read(dataFolder, JAILING, JailingSettings.class);
    }

    private static String note(JailTimeLimit limit) {
        return PlainTextComponentSerializer.plainText().serialize(limit.tags().get("%max_note%"));
    }

    @Test
    @DisplayName("an officer is held to the limit, and its note and label name it as typed")
    void anOfficerIsHeldToTheLimit() throws IOException {
        JailingSettings settings = settings(72);

        JailTimeLimit limit = JailTimeLimit.of(settings, OFFICER);

        Assertions.assertThat(limit.longest().read("72h")).isEqualTo(new Parsed.Ok<>(Duration.ofHours(72)));
        Assertions.assertThat(limit.longest().read("73h")).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(limit.isCapped()).isTrue();
        Assertions.assertThat(limit.placeholders()).containsEntry("%max%", "72h");
        Assertions.assertThat(note(limit)).isEqualTo(" Longest allowed: 72h.");
    }

    @Test
    @DisplayName("staff with the admin tools are held to nothing, and are told of no limit")
    void staffAreHeldToNothing() throws IOException {
        JailingSettings settings = settings(72);

        JailTimeLimit limit = JailTimeLimit.of(settings, STAFF);

        Assertions.assertThat(limit.longest()).isEqualTo(LongestJailTime.NONE);
        Assertions.assertThat(limit.isCapped()).isFalse();
        Assertions.assertThat(note(limit)).isEmpty();
    }

    @Test
    @DisplayName("0 hours is no limit, for an officer too")
    void zeroIsNoLimit() throws IOException {
        JailingSettings settings = settings(0);

        JailTimeLimit limit = JailTimeLimit.of(settings, OFFICER);

        Assertions.assertThat(limit.longest()).isEqualTo(LongestJailTime.NONE);
        Assertions.assertThat(note(limit)).isEmpty();
    }

    @Test
    @DisplayName("an officer jailing for two 48h charges is not refused the 4d the form starts at")
    void theJailingFormTakesWhatItPutInTheBox() throws IOException {
        JailingSettings settings = settings(72);
        JailTimeLimit perCharge = JailTimeLimit.of(settings, OFFICER);
        Assertions.assertThat(perCharge.longest().read("48h")).as("each charge was within the limit").isInstanceOf(Parsed.Ok.class);
        String prefilled = JailTimeBox.prefill(TWO_48_HOUR_CHARGES);
        Assertions.assertThat(prefilled).isEqualTo("4d");

        JailTimeLimit onTheForm = perCharge.coveringCharges(TWO_48_HOUR_CHARGES);

        Assertions.assertThat(onTheForm.longest().read(prefilled)).isEqualTo(new Parsed.Ok<>(Duration.ofHours(96)));
        Assertions.assertThat(onTheForm.longest().read("100h")).as("a longer time the officer types").isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(onTheForm.placeholders()).containsEntry("%max%", "4d");
        Assertions.assertThat(note(onTheForm)).isEqualTo(" Longest allowed: 4d.");
    }

    @Test
    @DisplayName("charges that add up to less than the limit leave it as it is, and staff stay unlimited")
    void chargesUnderTheLimitChangeNothing() throws IOException {
        JailingSettings settings = settings(72);

        Assertions.assertThat(JailTimeLimit.of(settings, OFFICER).coveringCharges(90).placeholders()).containsEntry("%max%", "72h");
        Assertions.assertThat(JailTimeLimit.of(settings, STAFF).coveringCharges(TWO_48_HOUR_CHARGES)).isEqualTo(JailTimeLimit.NONE);
    }

    @Test
    @DisplayName("charges past what the box can read are held to the longest it reads, which can be typed")
    void aTotalPastTheCeilingIsClamped() throws IOException {
        JailTimeLimit onTheForm = JailTimeLimit.of(settings(72), OFFICER).coveringCharges(Long.MAX_VALUE);

        Assertions.assertThat(onTheForm.placeholders()).containsEntry("%max%", "365000d");
        Assertions.assertThat(onTheForm.longest().read("365000d")).isInstanceOf(Parsed.Ok.class);
        Assertions.assertThat(TypedAmounts.duration("365001d")).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(TypedAmounts.LONGEST_READABLE_MINUTES).isEqualTo(Duration.ofDays(365_000).toMinutes());
    }

    @Test
    @DisplayName("a form built with no record read opens empty, so an officer is held to the 72h cap")
    void noRecordReadKeepsTheLimit() throws IOException {
        JailingSettings settings = settings(72);

        JailTimeLimit limit = JailTimeLimit.forJailing(settings, OFFICER, OptionalLong.empty(), OptionalLong.of(96 * 60));

        Assertions.assertThat(limit).isEqualTo(JailTimeLimit.of(settings, OFFICER));
        Assertions.assertThat(limit.longest().read("99999d")).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(limit.longest().read("72h")).isEqualTo(new Parsed.Ok<>(Duration.ofHours(72)));
        Assertions.assertThat(JailTimeLimit.forJailing(settings, STAFF, OptionalLong.empty(), OptionalLong.empty()))
                .as("staff are still held to nothing").isEqualTo(JailTimeLimit.NONE);
    }

    @Test
    @DisplayName("a configured limit past what the box can read is held to the longest it reads")
    void aConfiguredLimitPastTheCeilingIsClamped() throws IOException {
        JailTimeLimit limit = JailTimeLimit.of(settings(9_000_000), OFFICER);

        Assertions.assertThat(limit.placeholders()).containsEntry("%max%", "365000d");
        Assertions.assertThat(limit.longest().read("365000d")).isInstanceOf(Parsed.Ok.class);
        Assertions.assertThat(note(limit)).isEqualTo(" Longest allowed: 365000d.");
    }

    @Test
    @DisplayName("a limit is capped by its shape, whatever text it names")
    void cappedIsReadOffTheShape() {
        Assertions.assertThat(new JailTimeLimit(LongestJailTime.upTo(Duration.ofHours(72)), "", "").isCapped()).isTrue();
        Assertions.assertThat(JailTimeLimit.NONE.isCapped()).isFalse();
    }

    @Test
    @DisplayName("a charge filed after the form opened raises the limit when it is sent")
    void chargesFiledWhileTheFormIsOpenCount() throws IOException {
        JailingSettings settings = settings(72);
        JailTimeLimit atOpening = JailTimeLimit.forJailing(settings, OFFICER, OptionalLong.of(48 * 60), OptionalLong.of(48 * 60));
        JailTimeLimit atSend = JailTimeLimit.forJailing(settings, OFFICER, OptionalLong.of(48 * 60), OptionalLong.of(TWO_48_HOUR_CHARGES));

        Assertions.assertThat(atOpening.longest().read("4d")).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(atSend.longest().read("4d")).isEqualTo(new Parsed.Ok<>(Duration.ofDays(4)));
        Assertions.assertThat(JailTimeLimit.forJailing(settings, OFFICER, OptionalLong.of(TWO_48_HOUR_CHARGES), OptionalLong.of(60))
                .longest().read("4d")).as("never below what the box opened with").isInstanceOf(Parsed.Ok.class);
    }
}
