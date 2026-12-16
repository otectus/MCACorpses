package dev.otectus.mcacorpses.corpse;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.List;

/**
 * Sanitizes captured MCA villager NBT into:
 * 1) a lightweight client-render visual snapshot (strip server bloat, inventories, AI, and proxy flags), and
 * 2) a full server-side revival snapshot (preserve genetics, traits, relationships, residency, Brain, Offers,
 *    Townstead data, while clearing inventories, active effects, death state, and MobCompat proxy links).
 */
public final class SnapshotSanitizer {

    public static final String NATIVE_VIEW = "mcacorpses:native_view";
    public static final String COSMETIC_EQUIPMENT = "mcacorpses:cosmetic_equipment";
    public static final String USE_MCA_VIEW = "mcacorpses:use_mca_view";
    public static final String ROLE_OUTFITS = "mcacorpses:role_outfits";
    public static final String CHARACTER = "mcacorpses:character";

    private static final List<String> COMMON_TRANSIENT_KEYS = List.of(
            "Inventory", "Items", "ArmorItems", "HandItems",
            "ActiveEffects", "active_effects",
            "Passengers", "Motion", "Pos", "Rotation",
            "HurtTime", "DeathTime", "HurtByTimestamp",
            "FallDistance", "Fire", "Air", "OnGround",
            "Invisible", "NoAI", "Silent", "Invulnerable", "NoGravity",
            "Dead", "Leash", "DeathLootTable", "DeathLootTableSeed"
    );

    private static final List<String> CLIENT_EXTRA_STRIP_KEYS = List.of(
            "Brain", "Offers", "UUID", "Health", "Attributes",
            "CanPickUpLoot", "PersistenceRequired", "HomePos",
            "LastRestock", "RestocksToday", "AssignsProfessionWhenSpawned", "Xp"
    );

    private static final String PROXY_SCOREBOARD_TAG = "mcamobcompat_proxy";
    private static final List<String> PROXY_FORGE_DATA_KEYS = List.of(
            "mcamobcompat:guard", "mcamobcompat:tx", "mcamobcompat:generation"
    );

    private SnapshotSanitizer() {
    }

    public static CompoundTag sanitizeForClientRender(CompoundTag rawEntityNbt) {
        if (rawEntityNbt == null) {
            return new CompoundTag();
        }
        CompoundTag copy = rawEntityNbt.copy();
        for (String key : COMMON_TRANSIENT_KEYS) {
            copy.remove(key);
        }
        for (String key : CLIENT_EXTRA_STRIP_KEYS) {
            copy.remove(key);
        }
        stripMobCompatProxyMetadata(copy);
        return copy;
    }

    public static CompoundTag sanitizeNativeView(CompoundTag rawEntityNbt) {
        CompoundTag view = sanitizeForClientRender(rawEntityNbt);
        if (rawEntityNbt.contains("Attributes", Tag.TAG_LIST)) {
            view.put("Attributes", rawEntityNbt.getList("Attributes", Tag.TAG_COMPOUND).copy());
        }
        return view;
    }

    public static CompoundTag sanitizeForRevival(CompoundTag rawEntityNbt) {
        if (rawEntityNbt == null) {
            return new CompoundTag();
        }
        CompoundTag copy = rawEntityNbt.copy();
        for (String key : COMMON_TRANSIENT_KEYS) {
            copy.remove(key);
        }
        stripMobCompatProxyMetadata(copy);
        return copy;
    }

    private static void stripMobCompatProxyMetadata(CompoundTag tag) {
        if (tag.contains("Tags", Tag.TAG_LIST)) {
            ListTag tags = tag.getList("Tags", Tag.TAG_STRING);
            ListTag filtered = new ListTag();
            for (int i = 0; i < tags.size(); i++) {
                String value = tags.getString(i);
                if (!PROXY_SCOREBOARD_TAG.equals(value)) {
                    filtered.add(tags.get(i));
                }
            }
            if (filtered.isEmpty()) {
                tag.remove("Tags");
            } else {
                tag.put("Tags", filtered);
            }
        }
        if (tag.contains("ForgeData", Tag.TAG_COMPOUND)) {
            CompoundTag forgeData = tag.getCompound("ForgeData");
            for (String key : PROXY_FORGE_DATA_KEYS) {
                forgeData.remove(key);
            }
        }
    }
}
