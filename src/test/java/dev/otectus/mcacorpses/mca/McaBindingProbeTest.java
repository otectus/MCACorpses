package dev.otectus.mcacorpses.mca;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Replays {@link McaBinding} against every real MCA Reborn jar in {@code mcacorpses.probe.jars}
 * inside isolated classloaders that hide any dev MCA classes.
 */
class McaBindingProbeTest {

    private static final String JARS_PROPERTY = "mcacorpses.probe.jars";
    private static final List<String> MCA_ROOTS = List.of(
            "forge.net.conczin.mca.", "forge.net.mca.", "net.conczin.mca.", "net.mca.");

    @AfterEach
    void reset() {
        McaBinding.resetForProbe();
    }

    @Test
    void everyCoreMemberBindsAgainstAllProbedMcaJars() throws Exception {
        List<Path> jars = probeJars();
        Assumptions.assumeFalse(jars.isEmpty(),
                "No MCA probe jars supplied (" + JARS_PROPERTY + "); run via Gradle.");

        for (Path jar : jars) {
            McaBinding.resetForProbe();
            try (URLClassLoader loader = new URLClassLoader(
                    new URL[]{jar.toUri().toURL()},
                    new HidingClassLoader(McaBindingProbeTest.class.getClassLoader(), MCA_ROOTS))) {
                McaBinding.resolve(loader);
                String jarName = jar.getFileName().toString();
                assertNotNull(McaBinding.packageRoot(), "No MCA package root matched " + jarName);
                assertTrue(McaBinding.allCoreMembersBound(),
                        "Not all core MCA members bound for " + jarName + " (root=" + McaBinding.packageRoot() + ")");
                System.out.println("[mca-probe] " + jarName + " -> " + McaBinding.packageRoot() + " OK");
            }
        }
    }

    private static List<Path> probeJars() {
        String raw = System.getProperty(JARS_PROPERTY, "");
        List<Path> paths = new ArrayList<>();
        for (String entry : raw.split(File.pathSeparator)) {
            if (!entry.isBlank()) {
                Path p = Paths.get(entry.trim());
                if (Files.isRegularFile(p)) {
                    paths.add(p);
                }
            }
        }
        return paths;
    }

    private static final class HidingClassLoader extends ClassLoader {
        private final List<String> prefixes;

        HidingClassLoader(ClassLoader parent, List<String> prefixes) {
            super(parent);
            this.prefixes = prefixes;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            for (String prefix : prefixes) {
                if (name.startsWith(prefix)) {
                    throw new ClassNotFoundException(name);
                }
            }
            return super.loadClass(name, resolve);
        }
    }
}
