package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import java.util.List;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NestedLoopScannerTest {

    private static List<Integer> scan(String body) {
        return NestedLoopScanner.innerLoopLines("class A {\n void m(java.util.List<String> xs, int n, boolean c) {\n" + body + "\n }\n}\n");
    }

    @Test
    @DisplayName("a for inside a for, and a while inside a for, are found on the inner line")
    void nested() {
        Assertions.assertThat(scan("for (int i = 0; i < n; i++) {\n for (int j = 0; j < n; j++) { }\n}")).containsExactly(4);
        Assertions.assertThat(scan("for (int i = 0; i < n; i++) {\n while (c) { }\n}")).containsExactly(4);
        Assertions.assertThat(scan("for (String s : xs) {\n for (String t : xs) { }\n}")).containsExactly(4);
    }

    @Test
    @DisplayName("braceless bodies count")
    void braceless() {
        Assertions.assertThat(scan("for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) f();")).containsExactly(3);
        Assertions.assertThat(scan("for (int i = 0; i < n; i++)\n if (c)\n  while (c) f();")).containsExactly(5);
    }

    @Test
    @DisplayName("a loop in a lambda or a local class inside a loop counts")
    void lambdaAndClass() {
        Assertions.assertThat(scan("for (String s : xs) {\n Runnable r = () -> {\n  while (c) { }\n };\n}")).containsExactly(5);
        Assertions.assertThat(scan("for (String s : xs) {\n new Object() { void k() {\n  for (;;) { }\n } };\n}")).containsExactly(5);
    }

    @Test
    @DisplayName("a loop after a loop, or in a stream in a loop, is not nested")
    void notNested() {
        Assertions.assertThat(scan("for (String s : xs) { }\nfor (String s : xs) { }\nwhile (c) { }")).isEmpty();
        Assertions.assertThat(scan("for (String s : xs) { xs.forEach(x -> f()); }")).isEmpty();
    }

    @Test
    @DisplayName("comments, strings, text blocks and chars hold no loop")
    void notCode() {
        Assertions.assertThat(scan("for (String s : xs) {\n // for (;;) {}\n /* while (c) {} */\n"
                + " String t = \"for (;;) {}\"; char q = 'f'; String u = \"\"\"\n  for (;;) { }\n  \"\"\";\n}")).isEmpty();
    }

    @Test
    @DisplayName("the while of a do-while is not a second loop")
    void doWhile() {
        Assertions.assertThat(scan("do {\n f();\n} while (c);")).isEmpty();
        Assertions.assertThat(scan("do {\n for (;;) { }\n} while (c);")).containsExactly(4);
    }

    @Test
    @DisplayName("a loop in a switch inside a loop counts")
    void switchInLoop() {
        Assertions.assertThat(scan("for (int i = 0; i < n; i++) {\n switch (i) {\n  case 1:\n   while (c) { }\n   break;\n  default:\n }\n}"))
                .containsExactly(6);
    }

    @Test
    @DisplayName("source that does not parse is refused, not read in part")
    void unparsable() {
        Assertions.assertThatThrownBy(() -> scan("for (String s : xs) { for (;;) { }"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Could not parse");
    }

    @Test
    @DisplayName("a source named by a Windows path, with backslashes and a space, is read and keeps its name")
    void windowsPath() {
        String name = "api\\src\\main\\java\\My Folder\\A.java";
        String source = "class A {\n void m(boolean c) {\n for (;;) {\n  while (c) { }\n }\n }\n}\n";
        Assertions.assertThat(NestedLoopScanner.innerLoopLines(Map.of(name, source))).containsExactly(Map.entry(name, List.of(4)));
    }
}
