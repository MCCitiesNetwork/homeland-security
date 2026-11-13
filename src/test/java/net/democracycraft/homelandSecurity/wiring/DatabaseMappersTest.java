package net.democracycraft.homelandSecurity.wiring;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import java.util.List;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseMappers;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The mapper list is written out by hand, because MyBatis cannot list a package inside a plugin
 * jar. A mapper left off it fails at its first call, in production, so the build checks it here.
 */
class DatabaseMappersTest {

    @Test
    @DisplayName("every mapper interface is registered, and everything registered is a mapper")
    void everyMapperIsRegistered() {
        List<String> mappers;
        try (ScanResult scan = new ClassGraph()
                .acceptPackagesNonRecursive(AttackMapper.class.getPackageName())
                .enableClassInfo()
                .scan()) {
            mappers = scan.getAllInterfaces().stream().map(ClassInfo::getName).toList();
        }

        assertThat(DatabaseMappers.ALL.stream().map(Class::getName).toList())
                .as("DatabaseMappers.ALL against the interfaces in the mapper package")
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(mappers);
    }
}
