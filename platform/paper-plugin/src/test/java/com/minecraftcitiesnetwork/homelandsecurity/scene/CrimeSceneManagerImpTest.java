package com.minecraftcitiesnetwork.homelandsecurity.scene;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import org.assertj.core.api.Assertions;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class CrimeSceneManagerImpTest {

    /** A scene type of its own, below the interface the manager knows, and with no base class of ours. */
    interface ArenaScene extends MurderCrimeScene {
    }

    private static void call(@NotNull CrimeSceneManagerImp manager, @NotNull String method, @NotNull CrimeScene<?> scene) throws Exception {
        Method m = CrimeSceneManagerImp.class.getDeclaredMethod(method, CrimeScene.class);
        m.setAccessible(true);
        try {
            m.invoke(manager, scene);
        } catch (InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
    }

    @Test
    @DisplayName("a scene removed from the manager is in no type's list afterwards")
    void aRemovedSceneIsInNoTypeList() throws Exception {
        CrimeSceneManagerImp manager = new CrimeSceneManagerImp(Plugins.mock());
        MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        ArenaScene scene = Mockito.mock(ArenaScene.class);
        Mockito.when(scene.investigation()).thenReturn(investigation);

        call(manager, "registerScene", scene);
        Assertions.assertThat(manager.getScenesByType(ArenaScene.class)).containsExactly(scene);
        Assertions.assertThat(manager.getScenesByType(MurderCrimeScene.class)).containsExactly(scene);
        Assertions.assertThat(manager.getScenesByType(CrimeScene.class)).containsExactly(scene);

        call(manager, "removeFromTypeIndex", scene);

        Assertions.assertThat(manager.getScenesByType(ArenaScene.class)).as("ArenaScene").isEmpty();
        Assertions.assertThat(manager.getScenesByType(MurderCrimeScene.class)).as("MurderCrimeScene").isEmpty();
        Assertions.assertThat(manager.getScenesByType(CrimeScene.class)).as("CrimeScene").isEmpty();
    }
}
