package dev.otectus.mcacorpses.corpse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Replays {@link CorpseBinding} against the real Corpse jar and verifies the Mixin target methods
 * in CorpseRenderer and Villager Recruits' RecruitCorpseSpawner.
 */
class CorpseBindingProbeTest {

    private static final String CORPSE_PROP = "mcacorpses.probe.corpse";
    private static final String RECRUITS_PROP = "mcacorpses.probe.recruits";

    @AfterEach
    void reset() {
        CorpseBinding.resetForProbe();
    }

    @Test
    void corpseBindingAndHookTargetsResolve() throws Exception {
        Path corpseJar = singleJar(CORPSE_PROP);
        Assumptions.assumeTrue(corpseJar != null, "No Corpse probe jar supplied; run via Gradle.");

        CorpseBinding.resetForProbe();
        try (URLClassLoader loader = new URLClassLoader(
                new URL[]{corpseJar.toUri().toURL()},
                new HidingClassLoader(CorpseBindingProbeTest.class.getClassLoader(), List.of("de.maxhenkel.corpse.")))) {
            CorpseBinding.resolve(loader);
            assertTrue(CorpseBinding.allCoreMembersBound(),
                    "CorpseBinding failed to bind one or more core members in " + corpseJar.getFileName());

            Class<?> rendererClass = Class.forName("de.maxhenkel.corpse.entities.CorpseRenderer", false, loader);
            Method renderMethod = null;
            for (Method m : rendererClass.getDeclaredMethods()) {
                if ("render".equals(m.getName()) && m.getParameterCount() == 6) {
                    renderMethod = m;
                    break;
                }
            }
            assertNotNull(renderMethod, "CorpseRenderer#render(6 args) hook target missing");
            System.out.println("[corpse-probe] " + corpseJar.getFileName() + " OK");
        }
    }

    @Test
    void recruitsCorpseSpawnerHookTargetResolves() throws Exception {
        Path corpseJar = singleJar(CORPSE_PROP);
        Path recruitsJar = singleJar(RECRUITS_PROP);
        Assumptions.assumeTrue(corpseJar != null && recruitsJar != null,
                "No Corpse/Recruits probe jars supplied; run via Gradle.");

        try (URLClassLoader loader = new URLClassLoader(
                new URL[]{corpseJar.toUri().toURL(), recruitsJar.toUri().toURL()},
                new HidingClassLoader(CorpseBindingProbeTest.class.getClassLoader(),
                        List.of("de.maxhenkel.corpse.", "com.talhanation.recruits.")))) {
            Class<?> spawner = Class.forName("com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner", false, loader);
            Method spawnCorpse = null;
            for (Method m : spawner.getDeclaredMethods()) {
                if ("spawnCorpse".equals(m.getName()) && m.getParameterCount() == 1) {
                    spawnCorpse = m;
                    break;
                }
            }
            assertNotNull(spawnCorpse, "RecruitCorpseSpawner#spawnCorpse hook target missing");
            System.out.println("[recruits-probe] " + recruitsJar.getFileName() + " OK");
        }
    }

    private static Path singleJar(String prop) {
        String raw = System.getProperty(prop, "");
        for (String entry : raw.split(File.pathSeparator)) {
            if (!entry.isBlank()) {
                Path p = Paths.get(entry.trim());
                if (Files.isRegularFile(p)) {
                    return p;
                }
            }
        }
        return null;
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
