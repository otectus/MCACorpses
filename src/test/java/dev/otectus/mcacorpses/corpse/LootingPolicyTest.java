package dev.otectus.mcacorpses.corpse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootingPolicyTest {

    @Test
    void penalizesOnlyFriendlyUnpenalizedNonCreativeItemRemoval() {
        assertTrue(LootingPolicy.shouldPenalize(true, false, false, false, 5, 4));
        assertFalse(LootingPolicy.shouldPenalize(false, false, false, false, 5, 4));
        assertFalse(LootingPolicy.shouldPenalize(true, true, false, false, 5, 4));
        assertFalse(LootingPolicy.shouldPenalize(true, false, true, false, 5, 4));
        assertFalse(LootingPolicy.shouldPenalize(true, false, false, true, 5, 4));
        assertFalse(LootingPolicy.shouldPenalize(true, false, false, false, 5, 5));
        assertFalse(LootingPolicy.shouldPenalize(true, false, false, false, 5, 6));
    }
}
