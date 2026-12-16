package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.assertj.core.api.Assertions;

import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.MainClasses;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.database.DatabaseMappers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The mapper list is written out by hand, because MyBatis cannot list a package inside a plugin
 * jar. A mapper left off it fails at its first call, in production, so the build checks it here.
 */
class DatabaseMappersTest {


    /**
     * The only names a mapper statement may join to its text with {@code +}. Each is SQL shared by
     * several statements, where a copy in each would drift from the others.
     */
    private static final Set<String> SHARED_FRAGMENTS = Set.of(
            // A select's column list, one per mapper, for the statements that read a whole row.
            "COLUMNS", "PLAYER_COLUMNS", "TAMEABLE_COLUMNS",
            // The rule that no mapper writes the void filter itself.
            "LiveCases.IN_SCOPE",
            // A wanted entry's columns and its table: four selects read the same entry.
            "SELECT_ENTRIES");

    private static final String MYBATIS_ANNOTATIONS = "org.apache.ibatis.annotations.";

    /**
     * Every MariaDB mapper of the plugin, found by what it is: an interface with a method that carries a
     * MyBatis annotation, which is where the SQL is. Read from the class files first, so no interface is
     * loaded that names a library absent from the tests.
     */
    private static List<Class<?>> vendorMappers() {
        try (ScanResult scan = MainClasses.scanMembers()) {
            return scan.getAllInterfaces().stream()
                    .filter(DatabaseMappersTest::carriesSql)
                    .<Class<?>>map(type -> {
                        try {
                            return Class.forName(type.getName());
                        } catch (ClassNotFoundException e) {
                            throw new IllegalStateException("cannot load " + type.getName(), e);
                        }
                    })
                    .toList();
        }
    }

    /**
     * Every neutral mapper of the plugin: an interface named {@code XMapper} with no MyBatis annotation,
     * which a MariaDB mapper extends and carries the SQL for. Read from the class files, by name, so
     * nothing is loaded.
     */
    private static List<String> neutralMappers() {
        try (ScanResult scan = MainClasses.scanMembers()) {
            return scan.getAllInterfaces().stream()
                    .filter(type -> type.getSimpleName().endsWith("Mapper"))
                    .filter(type -> !carriesSql(type))
                    .map(ClassInfo::getName)
                    .toList();
        }
    }

    /** Whether an interface has a method that carries a MyBatis annotation, which is where the SQL is. */
    private static boolean carriesSql(ClassInfo type) {
        return type.getDeclaredMethodInfo().stream()
                .anyMatch(method -> method.getAnnotationInfo().stream()
                        .anyMatch(annotation -> annotation.getName().startsWith(MYBATIS_ANNOTATIONS)));
    }

    /** The source file of every MariaDB mapper, in whichever module and feature package it lives. */
    private static List<Path> mariaMapperSources() throws IOException {
        List<Path> found = new ArrayList<>();
        for (Path root : Modules.mainJava()) {
            found.addAll(mariaMapperSourcesUnder(root));
        }
        Assertions.assertThat(found).as("MariaDB mapper sources found").isNotEmpty();
        return found;
    }

    private static List<Path> mariaMapperSourcesUnder(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(file -> {
                String name = file.getFileName().toString();
                return name.startsWith("Maria") && name.endsWith("Mapper.java");
            }).toList();
        }
    }

    /** The neutral interface a Maria mapper extends. It extends exactly one, which the first test holds. */
    private static Class<?> neutralOf(Class<?> vendor) {
        Class<?>[] contracts = vendor.getInterfaces();
        Assertions.assertThat(contracts)
                .as(vendor.getSimpleName() + " extends one neutral mapper and nothing else")
                .hasSize(1);
        return contracts[0];
    }

    /** Every method of every registered mapper that carries SQL. */
    private static Stream<Method> statements() {
        return DatabaseMappers.ALL.stream()
                .flatMap(vendor -> Arrays.stream(vendor.getDeclaredMethods()))
                .filter(method -> sqlOf(method).isPresent());
    }

    private static String where(Method method) {
        return method.getDeclaringClass().getSimpleName() + "." + method.getName();
    }

    private static Optional<String> sqlOf(Method method) {
        if (method.isAnnotationPresent(Select.class)) {
            return Optional.of(String.join(" ", method.getAnnotation(Select.class).value()));
        }
        if (method.isAnnotationPresent(Insert.class)) {
            return Optional.of(String.join(" ", method.getAnnotation(Insert.class).value()));
        }
        if (method.isAnnotationPresent(Update.class)) {
            return Optional.of(String.join(" ", method.getAnnotation(Update.class).value()));
        }
        if (method.isAnnotationPresent(Delete.class)) {
            return Optional.of(String.join(" ", method.getAnnotation(Delete.class).value()));
        }
        return Optional.empty();
    }

    @Test
    @DisplayName("every mapper has one MariaDB interface, and that is what is registered")
    void everyMapperIsRegistered() {
        List<Class<?>> vendor = vendorMappers();

        Assertions.assertThat(vendor)
                .as("the interfaces that carry MyBatis annotations; a scan that finds none has stopped reading the classes")
                .isNotEmpty()
                .allSatisfy(type -> Assertions.assertThat(type.getSimpleName()).as("a MariaDB mapper's name").startsWith("Maria"));
        Assertions.assertThat(DatabaseMappers.ALL)
                .as("DatabaseMappers.ALL against the MariaDB mapper interfaces in the plugin")
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(vendor);
        Assertions.assertThat(vendor.stream().<Class<?>>map(DatabaseMappersTest::neutralOf).toList())
                .as("each neutral mapper is extended by exactly one Maria interface")
                .doesNotHaveDuplicates()
                .allSatisfy(type -> Assertions.assertThat(type.getSimpleName()).as("a neutral mapper's name").endsWith("Mapper"));

        Map<String, Long> extendedBy = DatabaseMappers.ALL.stream()
                .collect(Collectors.groupingBy(registered -> neutralOf(registered).getName(), Collectors.counting()));
        List<String> neutral = neutralMappers();
        Assertions.assertThat(neutral)
                .as("the neutral mapper interfaces; a scan that finds none has stopped reading the classes")
                .isNotEmpty();
        Assertions.assertThat(neutral.stream().filter(name -> extendedBy.getOrDefault(name, 0L) != 1L).toList())
                .as("neutral mappers that are not extended by exactly one registered Maria mapper. One that none extends "
                        + "has no SQL anywhere, and fails at its first call in production")
                .isEmpty();
    }

    @Test
    @DisplayName("the SQL is on the MariaDB interface, for every method, and nowhere else")
    void theSqlIsOnTheVendorInterface() {
        List<String> wrong = DatabaseMappers.ALL.stream()
                .flatMap(vendor -> Arrays.stream(neutralOf(vendor).getDeclaredMethods())
                        .map(contract -> misplacedSql(vendor, contract)))
                .flatMap(Optional::stream)
                .toList();
        Assertions.assertThat(wrong).isEmpty();
    }

    private static Optional<String> misplacedSql(Class<?> vendor, Method contract) {
        if (sqlOf(contract).isPresent()) {
            return Optional.of(contract.getDeclaringClass().getSimpleName() + "." + contract.getName() + " carries SQL");
        }
        try {
            if (sqlOf(vendor.getDeclaredMethod(contract.getName(), contract.getParameterTypes())).isEmpty()) {
                return Optional.of(vendor.getSimpleName() + "." + contract.getName() + " has no SQL");
            }
            return Optional.empty();
        } catch (NoSuchMethodException missing) {
            return Optional.of(vendor.getSimpleName() + " does not override " + contract.getName());
        }
    }

    private static final Pattern PLACEHOLDER = Pattern.compile("[#$]\\{\\s*([A-Za-z_][A-Za-z0-9_]*)(?:\\.([A-Za-z_][A-Za-z0-9_]*))?");
    private static final Pattern LOOP_VARIABLE = Pattern.compile("(?:item|index)\\s*=\\s*[\"']([A-Za-z_][A-Za-z0-9_]*)[\"']");

    @Test
    @DisplayName("every parameter is named, and every placeholder names a parameter and a component it has")
    void everyPlaceholderNamesAParameter() {
        // A placeholder nothing fills is found only when its statement runs, and not every statement
        // has a database test of its own.
        List<String> wrong = statements().flatMap(method -> unfilledPlaceholders(method).stream()).toList();
        Assertions.assertThat(wrong).isEmpty();
    }

    private static List<String> unfilledPlaceholders(Method method) {
        String sql = sqlOf(method).orElseThrow();
        List<String> wrong = new ArrayList<>();
        Map<String, Class<?>> parameters = new HashMap<>();
        for (Parameter parameter : method.getParameters()) {
            Param name = parameter.getAnnotation(Param.class);
            if (name == null) {
                wrong.add(where(method) + ": a parameter has no @Param");
            } else {
                parameters.put(name.value(), parameter.getType());
            }
        }
        Set<String> loopVariables = LOOP_VARIABLE.matcher(sql).results()
                .map(found -> found.group(1))
                .collect(Collectors.toSet());
        Matcher placeholders = PLACEHOLDER.matcher(sql);
        while (placeholders.find()) {
            String root = placeholders.group(1);
            if (!loopVariables.contains(root)) {
                unfilled(method, parameters.get(root), root, placeholders.group(2)).ifPresent(wrong::add);
            }
        }
        return wrong;
    }

    private static Optional<String> unfilled(Method method, Class<?> type, String root, String property) {
        if (type == null) {
            return Optional.of(where(method) + ": #{" + root + "} names no parameter");
        }
        if (type.isRecord() && property == null) {
            return Optional.of(where(method) + ": #{" + root + "} is a whole " + type.getSimpleName());
        }
        if (type.isRecord() && Arrays.stream(type.getRecordComponents())
                .noneMatch(component -> component.getName().equals(property))) {
            return Optional.of(where(method) + ": " + type.getSimpleName() + " has no " + property);
        }
        return Optional.empty();
    }

    /** The entity a select fills: its return type, or the element of the list or Optional it returns. */
    private static Optional<Class<?>> entityOf(Method method) {
        Class<?> returned = method.getReturnType();
        if (method.getGenericReturnType() instanceof ParameterizedType generic
                && generic.getActualTypeArguments()[0] instanceof Class<?> element) {
            returned = element;
        }
        return returned.isRecord() ? Optional.of(returned) : Optional.empty();
    }

    private static Stream<Method> entitySelects() {
        return statements().filter(method -> method.isAnnotationPresent(Select.class) && entityOf(method).isPresent());
    }

    @Test
    @DisplayName("every select of an entity says which column fills which component, all of them, in order")
    void everyEntitySelectListsItsColumns() {
        List<String> wrong = entitySelects()
                .map(DatabaseMappersTest::constructorArgsMismatch)
                .flatMap(Optional::stream)
                .toList();
        Assertions.assertThat(wrong).isEmpty();
    }

    private static Optional<String> constructorArgsMismatch(Method method) {
        Class<?> entity = entityOf(method).orElseThrow();
        ConstructorArgs args = method.getAnnotation(ConstructorArgs.class);
        if (args == null) {
            return Optional.of(where(method) + " returns " + entity.getSimpleName() + " with no @ConstructorArgs");
        }
        List<String> declared = Arrays.stream(args.value())
                .map(arg -> arg.column() + ":" + arg.javaType().getName()).toList();
        List<String> components = Arrays.stream(entity.getRecordComponents())
                .map(component -> component.getName() + ":" + component.getType().getName()).toList();
        return declared.equals(components)
                ? Optional.empty()
                : Optional.of(where(method) + ": @ConstructorArgs " + declared + " against " + components);
    }

    @Test
    @DisplayName("every column an entity select names in @ConstructorArgs is one the select returns")
    void everyArgColumnIsSelected() {
        // The column of an @Arg is held to the component's name above. This holds it to the SQL: a
        // column the select does not return fails the query, the first time it runs.
        List<String> wrong = entitySelects()
                .flatMap(method -> Arrays.stream(method.getAnnotation(ConstructorArgs.class).value())
                        .filter(arg -> !isSelected(selectList(sqlOf(method).orElseThrow()), arg.column()))
                        .map(arg -> where(method) + " does not select " + arg.column()))
                .toList();
        Assertions.assertThat(wrong).isEmpty();
    }

    @Test
    @DisplayName("a column is selected as an item or an alias, never by being used inside an expression")
    void selectedMeansAnItemOfTheList() {
        String list = " i.`status`, `createdAtEpochMs`, IF(`settled`, 1, 0) AS `flag`, COUNT(*) AS total ";
        Assertions.assertThat(isSelected(list, "status")).isTrue();
        Assertions.assertThat(isSelected(list, "createdAtEpochMs")).isTrue();
        Assertions.assertThat(isSelected(list, "flag")).isTrue();
        Assertions.assertThat(isSelected(list, "total")).isTrue();
        Assertions.assertThat(isSelected(list, "settled")).as("used only inside IF").isFalse();
    }

    /** What a select returns: the text between its first SELECT and the FROM after it. */
    private static String selectList(String sql) {
        Matcher select = Pattern.compile("\\bSELECT\\b", Pattern.CASE_INSENSITIVE).matcher(sql);
        Assertions.assertThat(select.find()).as(sql).isTrue();
        Matcher from = Pattern.compile("\\bFROM\\b", Pattern.CASE_INSENSITIVE).matcher(sql);
        Assertions.assertThat(from.find(select.end())).as(sql).isTrue();
        return sql.substring(select.end(), from.start());
    }

    /**
     * Selected as an item of the list by its own name, backticked or not and with a table's alias in
     * front or not, or as the alias an item is given. A column used only inside an expression, as in
     * {@code IF(`x`, 1, 0) AS `flag`}, is not one the select returns.
     */
    private static boolean isSelected(String selectList, String name) {
        String column = Pattern.quote(name);
        Pattern named = Pattern.compile("(?:[A-Za-z_][A-Za-z0-9_]*\\.)?`?" + column + "`?", Pattern.CASE_INSENSITIVE);
        Pattern aliased = Pattern.compile(".*\\sAS\\s+`?" + column + "`?", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        return selectItems(selectList).stream()
                .anyMatch(item -> named.matcher(item).matches() || aliased.matcher(item).matches());
    }

    /** The items of a select list: split at each comma outside parentheses, and trimmed. */
    private static List<String> selectItems(String selectList) {
        List<String> items = new ArrayList<>();
        StringBuilder item = new StringBuilder();
        int depth = 0;
        for (char c : selectList.toCharArray()) {
            depth += c == '(' ? 1 : c == ')' ? -1 : 0;
            if (c == ',' && depth == 0) {
                items.add(item.toString().strip());
                item.setLength(0);
            } else {
                item.append(c);
            }
        }
        items.add(item.toString().strip());
        return items;
    }

    private static final Pattern STATEMENT_ANNOTATION = Pattern.compile("@(Select|Insert|Update|Delete)\\(");
    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)*");

    @Test
    @DisplayName("a statement joins nothing to its text but the shared fragments")
    void statementsJoinOnlyTheSharedFragments() throws IOException {
        // The annotation's value is a constant by the time it is compiled, so the joins are read from
        // the source. A statement built from anything else has text no reader of the mapper can see.
        Map<Path, List<String>> joined;
        joined = mariaMapperSources().stream()
                .collect(Collectors.toMap(file -> file, DatabaseMappersTest::joinedNames));
        List<String> wrong = joined.entrySet().stream()
                .flatMap(file -> file.getValue().stream()
                        .filter(name -> !SHARED_FRAGMENTS.contains(name))
                        .map(name -> file.getKey().getFileName() + " joins " + name))
                .sorted()
                .toList();
        Assertions.assertThat(wrong)
                .as("only " + SHARED_FRAGMENTS + " may be joined into a mapper statement with +. Write the SQL "
                        + "in the statement's text block, or add a fragment here, with a reason, when several statements share it")
                .isEmpty();
        Assertions.assertThat(joined.values().stream().flatMap(List::stream).collect(Collectors.toSet()))
                .as("every shared fragment is still joined somewhere; take a stale one off the list")
                .containsAll(SHARED_FRAGMENTS);
    }

    /** The names outside string literals in each statement annotation's value. */
    private static List<String> joinedNames(Path file) {
        String source;
        try {
            source = Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return STATEMENT_ANNOTATION.matcher(source).results()
                .flatMap(annotation -> namesOutsideLiterals(source, annotation.end()).stream())
                .toList();
    }

    /** Reads from just inside an annotation's parenthesis to the one that closes it. */
    private static List<String> namesOutsideLiterals(String source, int start) {
        StringBuilder code = new StringBuilder();
        int depth = 1;
        int at = start;
        while (depth > 0) {
            if (source.startsWith("\"\"\"", at)) {
                at = source.indexOf("\"\"\"", at + 3) + 3;
                code.append(' ');
            } else if (source.charAt(at) == '"') {
                at = endOfLiteral(source, at + 1);
                code.append(' ');
            } else {
                char c = source.charAt(at++);
                depth += c == '(' ? 1 : c == ')' ? -1 : 0;
                code.append(depth > 0 ? c : ' ');
            }
        }
        return NAME.matcher(code).results()
                .map(found -> found.group())
                .toList();
    }

    private static int endOfLiteral(String source, int at) {
        int index = at;
        while (source.charAt(index) != '"') {
            index += source.charAt(index) == '\\' ? 2 : 1;
        }
        return index + 1;
    }
}
