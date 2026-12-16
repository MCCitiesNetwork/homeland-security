package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import java.io.File;
import java.nio.file.Path;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

/** The classes the plugin's own build wrote, in api, core and the plugin, without the test classes that share their packages. */
public final class MainClasses {

    private static final String PACKAGE = "com.minecraftcitiesnetwork.homelandsecurity";

    private MainClasses() {
    }

    /** A scan of every module's main classes with their fields, methods and annotations read as well. The caller closes it. */
    public static @NotNull ScanResult scanMembers() {
        return new ClassGraph().overrideClasspath(outputs()).acceptPackages(PACKAGE).enableAllInfo()
                .ignoreClassVisibility().ignoreFieldVisibility().ignoreMethodVisibility().scan();
    }

    /** A scan of every module's main classes. The caller closes it. */
    public static @NotNull ScanResult scan() {
        return new ClassGraph().overrideClasspath(outputs()).acceptPackages(PACKAGE).enableClassInfo().ignoreClassVisibility().scan();
    }

    private static @NotNull String outputs() {
        return Modules.mainClasses().stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
    }
}
