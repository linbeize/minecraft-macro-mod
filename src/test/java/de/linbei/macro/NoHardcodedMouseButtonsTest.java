package de.linbei.macro;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Mouse button numbers differ by version (26.1/26.2 GLFW: left 0, right 1; 26.3 SDL3: left 1,
 * right 3). Comparing button() to a literal silently breaks one of them, so forbid it and use
 * InputConstants.MOUSE_BUTTON_* instead.
 */
class NoHardcodedMouseButtonsTest {
    private static final Pattern LITERAL = Pattern.compile("button[(][)]\\s*[!=]=\\s*[0-9]");

    @Test
    void noLiteralMouseButtonComparisons() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Stream.concat(Files.walk(Path.of("src/main/java")), Files.walk(Path.of("src/compat")))) {
            offenders = files.filter(p -> p.toString().endsWith(".java")).flatMap(p -> {
                try {
                    return Files.readAllLines(p).stream().filter(l -> LITERAL.matcher(l).find()).map(l -> p + ": " + l.trim());
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }).toList();
        }
        assertTrue(offenders.isEmpty(), "Use InputConstants.MOUSE_BUTTON_*:\n" + String.join("\n", offenders));
    }
}
