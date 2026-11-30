package dev.otectus.mcacorpses.corpse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorpseTimerPolicyTest {

    @Test
    void inheritsCorpseDefaultsWhenOverrideIsNegativeOne() {
        var d1 = CorpseTimerPolicy.evaluate(9, -1, false, 10, 5, 100, -1, -1, -1);
        assertFalse(d1.hasAnyOverride());
        assertTrue(d1.shouldBeSkeleton());
        assertFalse(d1.shouldDespawn());
        assertEquals(10, d1.nextAge());
        assertEquals(-1, d1.nextEmptyAge());

        var d2 = CorpseTimerPolicy.evaluate(99, -1, false, 10, 5, 100, -1, -1, -1);
        assertFalse(d2.shouldDespawn());
        var d3 = CorpseTimerPolicy.evaluate(100, -1, false, 10, 5, 100, -1, -1, -1);
        assertTrue(d3.shouldDespawn());
    }

    @Test
    void zeroDisablesSkeletonAndDespawnTimers() {
        var d = CorpseTimerPolicy.evaluate(500000, 10, true, 100, 20, 50, 0, 0, 0);
        assertTrue(d.hasAnyOverride());
        assertFalse(d.shouldBeSkeleton());
        assertFalse(d.shouldDespawn());
    }

    @Test
    void customPositiveOverridesTakePrecedence() {
        var before = CorpseTimerPolicy.evaluate(3, -1, true, 72000, 1200, -1, 5, 3, -1);
        assertFalse(before.shouldBeSkeleton());
        assertFalse(before.shouldDespawn());
        assertEquals(4, before.nextEmptyAge());

        var atSkeletonAndDespawn = CorpseTimerPolicy.evaluate(6, 4, true, 72000, 1200, -1, 5, 3, -1);
        assertTrue(atSkeletonAndDespawn.shouldBeSkeleton());
        assertTrue(atSkeletonAndDespawn.shouldDespawn());
    }
}
