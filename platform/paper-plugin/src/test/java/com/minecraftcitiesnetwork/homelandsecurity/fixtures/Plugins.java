package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import org.mockito.Answers;
import org.mockito.Mockito;

/**
 * A stand-in for the plugin, for a test that has to hand one over.
 * <p>
 * The plugin is every feature's host at once, and a class asks it for itself under another name:
 * {@code plugin()} for the scheduler, {@code recordHost()} to open a record screen. A plain mock
 * answers each of those with null. This one answers with itself, as the real plugin does, and
 * leaves everything else for the test to stub.
 * <p>
 * A new test of one feature's class is better served by a mock of that feature's host, such as
 * {@code JailHost}: it is small, and it says what the class under test may ask for.
 */
public final class Plugins {

    private Plugins() {
    }

    public static HomelandSecurity mock() {
        return Mockito.mock(HomelandSecurity.class, invocation -> {
            Class<?> returned = invocation.getMethod().getReturnType();
            if (returned.isInterface() && returned.isInstance(invocation.getMock())
                    && invocation.getMethod().getParameterCount() == 0) {
                return invocation.getMock();
            }
            return Answers.RETURNS_DEFAULTS.answer(invocation);
        });
    }
}
