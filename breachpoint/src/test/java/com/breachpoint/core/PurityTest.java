package com.breachpoint.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** The rules in core must stay free of Minecraft so they can be unit tested and reused by every mode. */
class PurityTest {
    @Test void coreHasNoMinecraftImports() throws IOException {
        Path core = Path.of(System.getProperty("bp.projectDir", "."), "src/main/java/com/breachpoint/core");
        assertTrue(Files.isDirectory(core));
        List<String> bad;
        try (Stream<Path> files = Files.walk(core)) {
            bad = files.filter(p -> p.toString().endsWith(".java")).filter(p -> {
                try {
                    String s = Files.readString(p);
                    return s.contains("import net.minecraft") || s.contains("import net.neoforged") || s.contains("import com.tacz");
                } catch (IOException e) { throw new RuntimeException(e); }
            }).map(Path::toString).toList();
        }
        assertEquals(List.of(), bad);
    }
}
