package dev.otectus.mcacorpses.corpse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorpsePolicyTest {

    @Test
    void emptyCorpseSpawningRespectsFlag() {
        assertTrue(CorpsePolicy.shouldSpawn(false, false));
        assertTrue(CorpsePolicy.shouldSpawn(false, true));
        assertFalse(CorpsePolicy.shouldSpawn(true, false));
        assertTrue(CorpsePolicy.shouldSpawn(true, true));
    }

    @Test
    void revivalValidationCoversAllRejections() {
        assertEquals(CorpsePolicy.RevivalRejection.DISABLED,
                CorpsePolicy.canRevive(false, false, false, true, false, true, true));
        assertEquals(CorpsePolicy.RevivalRejection.ALREADY_REVIVED,
                CorpsePolicy.canRevive(true, true, false, true, false, true, true));
        assertEquals(CorpsePolicy.RevivalRejection.ZOMBIE_DISABLED,
                CorpsePolicy.canRevive(true, false, true, false, false, true, true));
        assertEquals(CorpsePolicy.RevivalRejection.SKELETON_DISABLED,
                CorpsePolicy.canRevive(true, false, false, false, true, false, true));
        assertEquals(CorpsePolicy.RevivalRejection.NO_REVIVAL_DATA,
                CorpsePolicy.canRevive(true, false, false, false, false, true, false));
        assertEquals(CorpsePolicy.RevivalRejection.NONE,
                CorpsePolicy.canRevive(true, false, false, false, true, true, true));
    }
}
