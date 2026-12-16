package dev.otectus.mcacorpses;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Forge configuration specifications for MCA: Corpses (COMMON, SERVER, CLIENT).
 */
public final class McaCorpsesConfig {

    public static final Common COMMON;
    public static final ForgeConfigSpec COMMON_SPEC;

    public static final Server SERVER;
    public static final ForgeConfigSpec SERVER_SPEC;

    public static final Client CLIENT;
    public static final ForgeConfigSpec CLIENT_SPEC;

    static {
        var commonPair = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON = commonPair.getLeft();
        COMMON_SPEC = commonPair.getRight();

        var serverPair = new ForgeConfigSpec.Builder().configure(Server::new);
        SERVER = serverPair.getLeft();
        SERVER_SPEC = serverPair.getRight();

        var clientPair = new ForgeConfigSpec.Builder().configure(Client::new);
        CLIENT = clientPair.getLeft();
        CLIENT_SPEC = clientPair.getRight();
    }

    private McaCorpsesConfig() {
    }

    public static final class Common {
        public final ForgeConfigSpec.BooleanValue debugLogging;
        public final ForgeConfigSpec.BooleanValue enableMobCompat;
        public final ForgeConfigSpec.BooleanValue enableTownstead;
        public final ForgeConfigSpec.BooleanValue enableCurios;
        public final ForgeConfigSpec.BooleanValue enableCrime;
        public final ForgeConfigSpec.BooleanValue enableReputation;

        Common(ForgeConfigSpec.Builder builder) {
            builder.push("general");
            debugLogging = builder
                    .comment("Enable verbose diagnostic logging for MCA: Corpses.")
                    .define("debugLogging", false);
            builder.pop();

            builder.push("integrations");
            enableMobCompat = builder
                    .comment("Integrate with MCA: Mob Compatibility bridged characters (guards, recruits, workers, traders, pillagers).")
                    .define("enableMobCompat", true);
            enableTownstead = builder
                    .comment("Integrate with Townstead assigned armor and revival state resets.")
                    .define("enableTownstead", true);
            enableCurios = builder
                    .comment("Collect remaining Curios slots on standalone MCA villager corpses when Curios is installed. Approved Forge drops use captureLivingDrops.")
                    .define("enableCurios", true);
            enableCrime = builder
                    .comment("Report looting friendly villager corpses to MCA: Crime when installed.")
                    .define("enableCrime", true);
            enableReputation = builder
                    .comment("Report looting and Staff of Life revival events to MCA: Reputation when installed.")
                    .define("enableReputation", true);
            builder.pop();
        }
    }

    public static final class Server {
        public final ForgeConfigSpec.BooleanValue enableVillagerCorpses;
        public final ForgeConfigSpec.BooleanValue enableZombieVillagerCorpses;
        public final ForgeConfigSpec.BooleanValue disableMcaHeadstones;
        public final ForgeConfigSpec.BooleanValue spawnEmptyCorpses;
        public final ForgeConfigSpec.BooleanValue allowNonOwnerAccess;
        public final ForgeConfigSpec.BooleanValue dropUnownedGuardEquipment;
        public final ForgeConfigSpec.BooleanValue captureLivingDrops;
        public final ForgeConfigSpec.BooleanValue syncLootedEquipmentVisuals;
        public final ForgeConfigSpec.IntValue villagerSkeletonTime;
        public final ForgeConfigSpec.IntValue villagerEmptyDespawnTime;
        public final ForgeConfigSpec.IntValue villagerForceDespawnTime;

        public final ForgeConfigSpec.BooleanValue enableBridgedGuards;
        public final ForgeConfigSpec.BooleanValue enableBridgedRecruits;
        public final ForgeConfigSpec.BooleanValue enableBridgedWorkers;
        public final ForgeConfigSpec.BooleanValue enableBridgedTraders;
        public final ForgeConfigSpec.BooleanValue enableBridgedPillagers;
        public final ForgeConfigSpec.BooleanValue mergeEnlistedCivilianInventory;

        public final ForgeConfigSpec.BooleanValue enableStaffOfLifeRevival;
        public final ForgeConfigSpec.BooleanValue allowRevivingZombieCorpses;
        public final ForgeConfigSpec.BooleanValue allowRevivingSkeletonCorpses;
        public final ForgeConfigSpec.BooleanValue restoreRemainingCorpseItems;
        public final ForgeConfigSpec.BooleanValue clearMatchingTombstone;

        public final ForgeConfigSpec.BooleanValue enableCrimeHooks;
        public final ForgeConfigSpec.BooleanValue enableReputationHooks;
        public final ForgeConfigSpec.BooleanValue penalizeLootingFriendlyCorpses;
        public final ForgeConfigSpec.BooleanValue rewardRevivingFriendlyCorpses;
        public final ForgeConfigSpec.DoubleValue witnessRadius;
        public final ForgeConfigSpec.BooleanValue requireLineOfSightForWitnesses;

        Server(ForgeConfigSpec.Builder builder) {
            builder.push("corpses");
            enableVillagerCorpses = builder
                    .comment("Spawn an MCA corpse when a living MCA villager dies.")
                    .define("enableVillagerCorpses", true);
            enableZombieVillagerCorpses = builder
                    .comment("Spawn an MCA corpse when an MCA zombie villager dies.")
                    .define("enableZombieVillagerCorpses", true);
            disableMcaHeadstones = builder
                    .comment("Prevent MCA Reborn from placing headstones or filling nearby empty ones when villagers die.")
                    .define("disableMcaHeadstones", false);
            spawnEmptyCorpses = builder
                    .comment("Spawn a corpse even if the villager died carrying no items or equipment.")
                    .define("spawnEmptyCorpses", true);
            allowNonOwnerAccess = builder
                    .comment("Allow any player to open MCA villager corpses even when Corpse's onlyOwnerAccess is enabled.")
                    .define("allowNonOwnerAccess", true);
            dropUnownedGuardEquipment = builder
                    .comment("Include unowned default MCA guard gear on standalone MCA villager corpses. Crime and bridged mob corpses use approved death drops.")
                    .define("dropUnownedGuardEquipment", false);
            captureLivingDrops = builder
                    .comment("Absorb LivingDropsEvent items (such as Curios and modded drops) into the corpse instead of dropping them on the ground.")
                    .define("captureLivingDrops", true);
            syncLootedEquipmentVisuals = builder
                    .comment("Update the rendered armor/weapons on an MCA corpse in real time as items are looted from its GUI.")
                    .define("syncLootedEquipmentVisuals", true);
            villagerSkeletonTime = builder
                    .comment("Ticks before an MCA villager corpse turns into a skeleton (-1 = inherit Corpse config, 0 = never turn into a skeleton, >0 = custom ticks).")
                    .defineInRange("villagerSkeletonTime", -1, -1, Integer.MAX_VALUE);
            villagerEmptyDespawnTime = builder
                    .comment("Ticks after becoming empty before an MCA villager corpse despawns (-1 = inherit Corpse config, 0 = never despawn when empty, >0 = custom ticks).")
                    .defineInRange("villagerEmptyDespawnTime", -1, -1, Integer.MAX_VALUE);
            villagerForceDespawnTime = builder
                    .comment("Ticks before an MCA villager corpse forcibly despawns regardless of contents (-1 = inherit Corpse config, 0 = never force despawn, >0 = custom ticks).")
                    .defineInRange("villagerForceDespawnTime", -1, -1, Integer.MAX_VALUE);
            builder.pop();

            builder.push("bridged_characters");
            enableBridgedGuards = builder
                    .comment("Spawn unified MCA corpses for Guard Villagers guards bridged by MCA: Mob Compatibility.")
                    .define("enableBridgedGuards", true);
            enableBridgedRecruits = builder
                    .comment("Spawn unified MCA corpses for Villager Recruits bridged by MCA: Mob Compatibility (suppresses Recruits' duplicate corpse).")
                    .define("enableBridgedRecruits", true);
            enableBridgedWorkers = builder
                    .comment("Spawn unified MCA corpses for Villager Workers bridged by MCA: Mob Compatibility.")
                    .define("enableBridgedWorkers", true);
            enableBridgedTraders = builder
                    .comment("Spawn unified MCA corpses for Wandering Traders bridged by MCA: Mob Compatibility.")
                    .define("enableBridgedTraders", true);
            enableBridgedPillagers = builder
                    .comment("Spawn unified MCA corpses for Pillagers bridged by MCA: Mob Compatibility.")
                    .define("enableBridgedPillagers", true);
            mergeEnlistedCivilianInventory = builder
                    .comment("Include approved loot from an enlisted character’s linked MCA identity alongside the native actor’s drops.")
                    .define("mergeEnlistedCivilianInventory", true);
            builder.pop();

            builder.push("revival");
            enableStaffOfLifeRevival = builder
                    .comment("Allow right-clicking an MCA villager corpse with MCA's Staff of Life to revive the villager directly.")
                    .define("enableStaffOfLifeRevival", true);
            allowRevivingZombieCorpses = builder
                    .comment("Allow using the Staff of Life to revive MCA zombie villager corpses.")
                    .define("allowRevivingZombieCorpses", false);
            allowRevivingSkeletonCorpses = builder
                    .comment("Allow reviving MCA villager corpses even after they have decayed into a skeleton.")
                    .define("allowRevivingSkeletonCorpses", true);
            restoreRemainingCorpseItems = builder
                    .comment("Restore remaining items from the corpse back into the revived villager's inventory.")
                    .define("restoreRemainingCorpseItems", true);
            clearMatchingTombstone = builder
                    .comment("Clear any nearby MCA village tombstone holding the same villager UUID upon corpse revival to prevent duplicate revivals.")
                    .define("clearMatchingTombstone", true);
            builder.pop();

            builder.push("social");
            enableCrimeHooks = builder
                    .comment("Notify MCA: Crime when a player loots a friendly villager's corpse.")
                    .define("enableCrimeHooks", true);
            enableReputationHooks = builder
                    .comment("Notify MCA: Reputation when a player loots or revives a friendly villager's corpse.")
                    .define("enableReputationHooks", true);
            penalizeLootingFriendlyCorpses = builder
                    .comment("Record theft/reputation penalty when taking items from a friendly villager corpse.")
                    .define("penalizeLootingFriendlyCorpses", true);
            rewardRevivingFriendlyCorpses = builder
                    .comment("Record positive reputation when reviving a friendly villager corpse with the Staff of Life.")
                    .define("rewardRevivingFriendlyCorpses", true);
            witnessRadius = builder
                    .comment("Radius in blocks around a corpse within which living MCA villagers can witness corpse looting.")
                    .defineInRange("witnessRadius", 16.0, 1.0, 64.0);
            requireLineOfSightForWitnesses = builder
                    .comment("Require living villagers to have line of sight to the corpse/looter to count as witnesses.")
                    .define("requireLineOfSightForWitnesses", true);
            builder.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue renderMcaVillagerCorpses;
        public final ForgeConfigSpec.BooleanValue renderRoleOutfits;
        public final ForgeConfigSpec.BooleanValue renderCorpseEquipment;

        Client(ForgeConfigSpec.Builder builder) {
            builder.push("rendering");
            renderMcaVillagerCorpses = builder
                    .comment("Render MCA villager corpses using the deceased villager's exact MCA model, skin, clothing, and layers.")
                    .define("renderMcaVillagerCorpses", true);
            renderRoleOutfits = builder
                    .comment("Apply MCA: Mob Compatibility role outfits onto bridged character corpses when rendering.")
                    .define("renderRoleOutfits", true);
            renderCorpseEquipment = builder
                    .comment("Render the armor and held items remaining in the corpse onto the MCA villager model.")
                    .define("renderCorpseEquipment", true);
            builder.pop();
        }
    }
}
