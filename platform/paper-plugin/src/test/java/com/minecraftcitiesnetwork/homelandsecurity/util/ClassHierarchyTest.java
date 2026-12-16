package com.minecraftcitiesnetwork.homelandsecurity.util;

import java.util.HashSet;
import java.util.Set;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import org.assertj.core.api.Assertions;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** What the registries' hierarchy walk answers for a class. */
class ClassHierarchyTest {

    interface Marker {
    }

    interface Mid extends AttackDto, Marker {
    }

    interface Other extends AttackDto {
    }

    abstract static class Base implements Mid {
    }

    abstract static class Leaf extends Base implements Comparable<Leaf>, Other {
    }

    abstract static class Plain implements Marker {
    }

    private static @NotNull Set<Class<?>> walk(@NotNull Class<?> start) {
        return new HashSet<Class<?>>(ClassHierarchy.<AttackDto>within(AttackDto.class, start));
    }

    @Test
    @DisplayName("a class gives itself, its superclasses and every interface that extends the bound")
    void aClassGivesItsWholeLineUpToTheBound() {
        Assertions.assertThat(walk(Leaf.class)).containsExactlyInAnyOrder(Leaf.class, Base.class, Mid.class, Other.class, AttackDto.class);
    }

    @Test
    @DisplayName("an interface gives itself and the interfaces it extends up to the bound")
    void anInterfaceGivesItsSuperInterfaces() {
        Assertions.assertThat(walk(Mid.class)).containsExactlyInAnyOrder(Mid.class, AttackDto.class);
        Assertions.assertThat(walk(AttackDto.class)).containsExactly(AttackDto.class);
    }

    @Test
    @DisplayName("types outside the bound are left out")
    void unrelatedTypesAreLeftOut() {
        Set<Class<?>> types = walk(Leaf.class);
        Assertions.assertThat(types).doesNotContain(Object.class, Marker.class, Comparable.class);
    }

    @Test
    @DisplayName("a class that is not under the bound gives nothing")
    void outsideTheBoundGivesNothing() {
        Assertions.assertThat(walk(Plain.class)).isEmpty();
        Assertions.assertThat(walk(Object.class)).isEmpty();
        Assertions.assertThat(walk(String.class)).isEmpty();
    }
}
