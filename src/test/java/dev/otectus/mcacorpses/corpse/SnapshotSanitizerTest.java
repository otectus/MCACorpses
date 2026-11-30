package dev.otectus.mcacorpses.corpse;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotSanitizerTest {

    @Test
    void clientSnapshotStripsServerBloatAndProxyTagsWhileKeepingVisuals() {
        CompoundTag raw = sampleVillagerNbt();

        CompoundTag client = SnapshotSanitizer.sanitizeForClientRender(raw);
        assertFalse(client.contains("Inventory"));
        assertFalse(client.contains("Brain"));
        assertFalse(client.contains("Offers"));
        assertFalse(client.contains("Invisible"));
        assertFalse(client.contains("NoAI"));
        assertFalse(client.contains("UUID"));
        assertFalse(client.contains("mcamobcompat_proxy"));
        assertTrue(client.contains("genetics"));
        assertTrue(client.contains("clothes"));
        assertTrue(client.getCompound("ForgeData").contains("townstead:species"));
        assertFalse(client.getCompound("ForgeData").contains("mcamobcompat:guard"));
        assertEquals(1, client.getList("Tags", 8).size());
        assertEquals("custom_tag", client.getList("Tags", 8).getString(0));
    }

    @Test
    void revivalSnapshotKeepsBrainAndOffersWhileClearingInventoryAndProxyState() {
        CompoundTag raw = sampleVillagerNbt();

        CompoundTag revival = SnapshotSanitizer.sanitizeForRevival(raw);
        assertTrue(revival.contains("Brain"));
        assertTrue(revival.contains("Offers"));
        assertTrue(revival.contains("genetics"));
        assertFalse(revival.contains("Inventory"));
        assertFalse(revival.contains("ActiveEffects"));
        assertFalse(revival.contains("Invisible"));
        assertFalse(revival.getCompound("ForgeData").contains("mcamobcompat:guard"));
        assertEquals(1, revival.getList("Tags", 8).size());
    }

    private static CompoundTag sampleVillagerNbt() {
        CompoundTag raw = new CompoundTag();
        raw.put("Inventory", new ListTag());
        raw.put("Brain", new CompoundTag());
        raw.put("Offers", new CompoundTag());
        raw.put("ActiveEffects", new ListTag());
        raw.putBoolean("Invisible", true);
        raw.putBoolean("NoAI", true);
        raw.putUUID("UUID", java.util.UUID.randomUUID());
        raw.put("genetics", new CompoundTag());
        raw.putString("clothes", "mca:skins/clothing/normal/1.png");

        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf("mcamobcompat_proxy"));
        tags.add(StringTag.valueOf("custom_tag"));
        raw.put("Tags", tags);

        CompoundTag forgeData = new CompoundTag();
        forgeData.putString("townstead:species", "human");
        forgeData.putUUID("mcamobcompat:guard", java.util.UUID.randomUUID());
        raw.put("ForgeData", forgeData);
        return raw;
    }
}
