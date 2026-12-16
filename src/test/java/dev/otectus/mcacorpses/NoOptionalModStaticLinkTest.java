package dev.otectus.mcacorpses;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies no compiled class in main references MCA, Corpse, or any optional mod outside the
 * explicitly allowlisted reflective bridges and optional Mixin hooks.
 */
class NoOptionalModStaticLinkTest {

    private static final String[] FORBIDDEN = {
            "de/maxhenkel/corpse",
            "forge/net/mca", "net/conczin/mca", "net/mca/",
            "dev/architectury",
            "com/aetherianartificer/townstead",
            "dev/otectus/mcamobcompat",
            "dev/otectus/mcacrime",
            "dev/otectus/mcareputation",
            "com/talhanation",
            "tallestegg/guardvillagers",
            "top/theillusivec4/curios",
            "dev.architectury"
    };

    static final Map<String, Set<String>> DOTTED_ALLOWLIST = dottedAllowlist();

    private static Map<String, Set<String>> dottedAllowlist() {
        Map<String, Set<String>> map = new LinkedHashMap<>();
        Set<String> mca = Set.of(
                "dev/otectus/mcacorpses/mca/McaBinding.class",
                "dev/otectus/mcacorpses/hook/mixin/McaHeadstoneHook.class");
        map.put("forge.net.mca", mca);
        map.put("net.conczin.mca", mca);
        map.put("net.mca.", mca);
        map.put("de.maxhenkel.corpse", Set.of(
                "dev/otectus/mcacorpses/corpse/CorpseBinding.class",
                "dev/otectus/mcacorpses/hook/mixin/CorpseRendererHook.class",
                "dev/otectus/mcacorpses/hook/mixin/CorpseTransferHook.class"));
        map.put("com.talhanation.recruits", Set.of(
                "dev/otectus/mcacorpses/integration/recruits/RecruitsCompat.class",
                "dev/otectus/mcacorpses/hook/mixin/RecruitsCorpseHook.class"));
        map.put("com.aetherianartificer.townstead", Set.of(
                "dev/otectus/mcacorpses/integration/townstead/TownsteadCompat.class"));
        map.put("tallestegg.guardvillagers", Set.of(
                "dev/otectus/mcacorpses/integration/guardvillagers/GuardVillagersCompat.class"));
        map.put("top.theillusivec4.curios", Set.of(
                "dev/otectus/mcacorpses/integration/curios/CuriosCompat.class"));
        map.put("dev.otectus.mcamobcompat", Set.of(
                "dev/otectus/mcacorpses/integration/mobcompat/MobCompatBridge.class"));
        map.put("dev.otectus.mcacrime", Set.of(
                "dev/otectus/mcacorpses/integration/crime/CrimeBridge.class"));
        map.put("dev.otectus.mcareputation", Set.of(
                "dev/otectus/mcacorpses/integration/reputation/ReputationBridge.class"));
        return map;
    }

    @Test
    void noCompiledClassReferencesAForeignTypeOutsideAllowlist() throws IOException {
        Path classesRoot = classesRoot();
        assertTrue(Files.isDirectory(classesRoot), "Missing compiled main classes at " + classesRoot);

        List<String> violations = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        try (Stream<Path> walk = Files.walk(classesRoot)) {
            walk.filter(p -> p.toString().endsWith(".class")).forEach(path -> {
                String relative = classesRoot.relativize(path).toString().replace('\\', '/');
                seen.add(relative);
                byte[] bytes;
                try {
                    bytes = Files.readAllBytes(path);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
                for (String root : FORBIDDEN) {
                    if (contains(bytes, root.getBytes(StandardCharsets.UTF_8))) {
                        violations.add(relative + " -> " + root);
                    }
                }
                for (Map.Entry<String, Set<String>> entry : DOTTED_ALLOWLIST.entrySet()) {
                    if (!entry.getValue().contains(relative)
                            && contains(bytes, entry.getKey().getBytes(StandardCharsets.UTF_8))) {
                        violations.add(relative + " -> " + entry.getKey());
                    }
                }
            });
        }

        assertEquals(List.of(), violations, "Unexpected foreign class references found");

        List<String> missingAllowlisted = new ArrayList<>();
        for (Set<String> set : DOTTED_ALLOWLIST.values()) {
            for (String allowed : set) {
                if (!seen.contains(allowed)) {
                    missingAllowlisted.add(allowed);
                }
            }
        }
        assertEquals(List.of(), missingAllowlisted, "Orphaned allowlist entries");
    }

    private static Path classesRoot() {
        String projectDir = System.getProperty("mcacorpses.projectDir", ".");
        return Paths.get(projectDir, "build", "classes", "java", "main");
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
