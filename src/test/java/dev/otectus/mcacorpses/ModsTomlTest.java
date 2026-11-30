package dev.otectus.mcacorpses;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validates META-INF/mods.toml against MCA add-on family dependency & load-ordering rules.
 */
class ModsTomlTest {

    @Test
    void modsTomlFollowsFamilyRules() throws IOException {
        String projectDir = System.getProperty("mcacorpses.projectDir", ".");
        Path tomlPath = Paths.get(projectDir, "src", "main", "resources", "META-INF", "mods.toml");
        String content = Files.readString(tomlPath);

        assertFalse(content.contains("modId=\"architectury\""), "Must never declare architectury");
        assertFalse(content.contains("versionRange=\"\""), "Empty versionRange fails Forge parsing");

        assertBlock(content, "mca", true, "[7.6,8)", "AFTER");
        assertBlock(content, "corpse", true, "[1.20.1-1.0.0,)", "AFTER");
        assertBlock(content, "mcamobcompat", false, "[0.3,)", "AFTER");
        assertBlock(content, "townstead", false, "[0.7.5,0.9)", "AFTER");
        assertBlock(content, "mcareputation", false, "[0.6,)", "AFTER");
        assertBlock(content, "mcacrime", false, "[0.7,)", "AFTER");
        assertBlock(content, "recruits", false, "[0,)", "AFTER");
        assertBlock(content, "workers", false, "[0,)", "AFTER");
        assertBlock(content, "guardvillagers", false, "[0,)", "AFTER");
        assertBlock(content, "curios", false, "[0,)", "AFTER");
    }

    private static void assertBlock(String content, String modId, boolean mandatory, String range, String ordering) {
        Pattern blockPattern = Pattern.compile(
                "\\[\\[dependencies\\.\\$\\{mod_id}]]\\s*modId=\"" + Pattern.quote(modId) + "\"([\\s\\S]*?)(?=\\[\\[|\\z)");
        Matcher m = blockPattern.matcher(content);
        assertTrue(m.find(), "Missing dependency block for " + modId);
        String body = m.group(1);
        assertTrue(body.contains("mandatory=" + mandatory), modId + " mandatory mismatch");
        assertTrue(body.contains("versionRange=\"" + range + "\""), modId + " versionRange mismatch");
        assertTrue(body.contains("ordering=\"" + ordering + "\""), modId + " ordering mismatch");
    }
}
