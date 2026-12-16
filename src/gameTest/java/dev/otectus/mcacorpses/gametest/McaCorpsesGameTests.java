package dev.otectus.mcacorpses.gametest;

import com.mojang.authlib.GameProfile;
import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.InventoryClassifier;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.corpse.McaCorpseSpawner;
import dev.otectus.mcacorpses.corpse.StaffOfLifeRevival;
import dev.otectus.mcacorpses.corpse.SnapshotSanitizer;
import dev.otectus.mcacorpses.corpse.VillagerKind;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.mca.McaEntities;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

@GameTestHolder(McaCorpses.MOD_ID)
@PrefixGameTestTemplate(false)
public final class McaCorpsesGameTests {

    private McaCorpsesGameTests() {
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    private static Mob spawnMcaEntity(GameTestHelper h, net.minecraft.resources.ResourceLocation id, Vec3 relPos) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        h.assertTrue(type != null, "Missing entity type " + id);
        Entity created = type.create(h.getLevel());
        h.assertTrue(created instanceof Mob, id + " did not create a Mob");
        Mob mob = (Mob) created;
        Vec3 abs = h.absoluteVec(relPos);
        mob.moveTo(abs.x, abs.y, abs.z, 0.0F, 0.0F);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static List<Entity> findCorpses(GameTestHelper h) {
        AABB box = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(12, 8, 12)));
        return h.getLevel().getEntities((Entity) null, box, CorpseBinding::isCorpseEntity);
    }

    private static List<ItemEntity> findDrops(GameTestHelper h) {
        AABB box = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(12, 8, 12)));
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, box);
    }

    private static ServerPlayer fakePlayer(GameTestHelper h, String name) {
        ServerPlayer player = FakePlayerFactory.get(h.getLevel(),
                new GameProfile(UUID.nameUUIDFromBytes(("mcacorpses-test-" + name).getBytes()), name));
        player.moveTo(h.absoluteVec(new Vec3(5.5, 1.0, 7.5)));
        player.getAbilities().instabuild = false;
        return player;
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void villagerDeathSpawnsCorpseWithInventory(GameTestHelper h) {
        floor(h);
        Mob villager = spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        villager.setCustomName(Component.literal("Alden"));
        h.assertTrue(villager instanceof InventoryCarrier, "MCA villager must implement InventoryCarrier");
        ((InventoryCarrier) villager).getInventory().setItem(0, new ItemStack(Items.EMERALD, 7));

        villager.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);

        h.runAfterDelay(5, () -> {
            List<Entity> corpses = findCorpses(h);
            h.assertTrue(corpses.size() == 1, "Expected 1 corpse, found " + corpses.size());
            Entity corpse = corpses.get(0);
            McaCorpseData data = McaCorpseData.read(corpse);
            h.assertTrue(data != null, "Corpse missing mcacorpses:data");
            h.assertTrue(data.kind() == VillagerKind.VILLAGER, "Unexpected kind: " + data.kind());
            h.assertTrue(villager.getUUID().equals(data.villagerUuid()), "UUID mismatch");

            Object death = CorpseBinding.getDeath(corpse);
            h.assertTrue(death != null, "Corpse missing Death object");
            int emeralds = CorpseBinding.deathList(death, "main").stream()
                    .filter(s -> s.is(Items.EMERALD))
                    .mapToInt(ItemStack::getCount)
                    .sum();
            h.assertTrue(emeralds == 7, "Expected 7 emeralds in corpse, got " + emeralds);
            h.assertTrue(findDrops(h).isEmpty(), "Expected zero ground ItemEntity drops");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void villagerDeathHeadstonePlacementRespectsConfig(GameTestHelper h) throws ReflectiveOperationException {
        floor(h);
        Block headstone = BuiltInRegistries.BLOCK.get(McaCorpses.location("mca", "cross_headstone"));
        Mob first = spawnRememberedVillager(h);
        BlockPos center = first.blockPosition();
        first.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);
        BlockPos placed = BlockPos.findClosestMatch(center, 2, 2,
                        pos -> h.getLevel().getBlockState(pos).is(headstone))
                .orElseThrow(() -> new AssertionError("MCA should place a headstone by default"));
        h.getLevel().removeBlock(placed, false);

        Mob second = spawnRememberedVillager(h);
        ConfigAccess.override(McaCorpsesConfig.SERVER.disableMcaHeadstones, true,
                () -> second.hurt(h.getLevel().damageSources().genericKill(), 1000.0F));
        h.assertTrue(BlockPos.findClosestMatch(center, 2, 2,
                pos -> h.getLevel().getBlockState(pos).is(headstone)).isEmpty(),
                "MCA placed a headstone while disableMcaHeadstones was enabled");
        h.assertTrue(McaBinding.isDeceasedInFamilyTree(h.getLevel(), second.getUUID()).orElse(false),
                "MCA should still record the villager's death");
        h.runAfterDelay(5, () -> {
            h.assertTrue(findCorpses(h).stream().map(McaCorpseData::read)
                            .anyMatch(data -> data != null && second.getUUID().equals(data.villagerUuid())),
                    "Villager should still leave a corpse");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void villagerDeathHeadstoneFillingRespectsConfig(GameTestHelper h) throws ReflectiveOperationException {
        floor(h);
        Block headstone = BuiltInRegistries.BLOCK.get(McaCorpses.location("mca", "cross_headstone"));
        BlockPos pos = new BlockPos(7, 1, 5);
        h.setBlock(pos, headstone);
        var grave = h.getBlockEntity(pos);
        var hasEntity = grave.getClass().getMethod("hasEntity");

        Mob first = spawnRememberedVillager(h);
        ConfigAccess.override(McaCorpsesConfig.SERVER.disableMcaHeadstones, true,
                () -> first.hurt(h.getLevel().damageSources().genericKill(), 1000.0F));
        h.assertTrue(h.getBlockState(pos).is(headstone) && !(boolean) hasEntity.invoke(grave),
                "An existing headstone should stay empty while disableMcaHeadstones is enabled");

        Mob second = spawnRememberedVillager(h);
        second.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);
        h.assertTrue((boolean) hasEntity.invoke(grave), "MCA should fill the existing headstone by default");
        h.succeed();
    }

    private static Mob spawnRememberedVillager(GameTestHelper h) throws ReflectiveOperationException {
        Mob villager = spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        Object relationships = villager.getClass().getMethod("getRelationships").invoke(villager);
        Object entry = relationships.getClass().getMethod("getFamilyEntry").invoke(relationships);
        entry.getClass().getMethod("addChild", UUID.class).invoke(entry, UUID.randomUUID());
        return villager;
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void emptyVillagerDeathRespectsConfig(GameTestHelper h) {
        floor(h);
        Mob v1 = spawnMcaEntity(h, McaEntities.FEMALE_VILLAGER, new Vec3(3.5, 1.0, 5.5));
        ConfigAccess.override(McaCorpsesConfig.SERVER.spawnEmptyCorpses, false,
                () -> v1.hurt(h.getLevel().damageSources().genericKill(), 1000.0F));

        h.runAfterDelay(5, () -> {
            h.assertTrue(findCorpses(h).isEmpty(), "Empty corpse should not spawn when spawnEmptyCorpses=false");

            Mob v2 = spawnMcaEntity(h, McaEntities.FEMALE_VILLAGER, new Vec3(7.5, 1.0, 5.5));
            ConfigAccess.override(McaCorpsesConfig.SERVER.spawnEmptyCorpses, true,
                    () -> v2.hurt(h.getLevel().damageSources().genericKill(), 1000.0F));

            h.runAfterDelay(5, () -> {
                h.assertTrue(findCorpses(h).size() == 1,
                        "Empty corpse should spawn when spawnEmptyCorpses=true");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void zombieVillagerDeathSpawnsHostileCorpse(GameTestHelper h) {
        floor(h);
        Mob zombie = spawnMcaEntity(h, McaEntities.MALE_ZOMBIE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);

        h.runAfterDelay(5, () -> {
            List<Entity> corpses = findCorpses(h);
            h.assertTrue(corpses.size() == 1, "Expected 1 zombie corpse, found " + corpses.size());
            McaCorpseData data = McaCorpseData.read(corpses.get(0));
            h.assertTrue(data != null, "Missing mcacorpses:data");
            h.assertTrue(data.kind() == VillagerKind.ZOMBIE_VILLAGER, "Expected ZOMBIE_VILLAGER");
            h.assertTrue(data.hostile(), "Zombie villager corpse must be marked hostile");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void staffOfLifeRevivesVillagerAndRestoresItems(GameTestHelper h) {
        floor(h);
        Mob villager = spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        villager.setCustomName(Component.literal("Bram"));
        ((InventoryCarrier) villager).getInventory().setItem(0, new ItemStack(Items.BREAD, 5));
        UUID originalUuid = villager.getUUID();
        villager.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);

        h.runAfterDelay(5, () -> {
            List<Entity> corpses = findCorpses(h);
            h.assertTrue(corpses.size() == 1, "Expected 1 corpse before revival");
            Entity corpse = corpses.get(0);
            McaCorpseData data = McaCorpseData.read(corpse);
            h.assertTrue(data != null, "Missing corpse data");

            ServerPlayer player = fakePlayer(h, "reviver");
            var veto = new Object() {
                boolean cancelled;
                @SubscribeEvent
                public void onJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
                    if (event.getLevel() == h.getLevel() && originalUuid.equals(event.getEntity().getUUID())) {
                        event.setCanceled(true);
                        cancelled = true;
                    }
                }
            };
            MinecraftForge.EVENT_BUS.register(veto);
            try {
                var blocked = StaffOfLifeRevival.tryRevive(player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, corpse, data);
                h.assertTrue(veto.cancelled && !blocked.success(), "The join veto must prevent revival");
                h.assertTrue(!corpse.isRemoved() && !data.revived() && !McaCorpseData.read(corpse).revived(),
                        "Refused spawn must leave the corpse eligible for retry");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(veto);
            }
            StaffOfLifeRevival.RevivalResult first =
                    StaffOfLifeRevival.tryRevive(player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, corpse, data);
            h.assertTrue(first.success(), "First revival failed: " + first.translationKey());
            h.assertTrue(corpse.isRemoved(), "Corpse must be discarded after revival");

            Entity revived = first.revivedEntity();
            h.assertTrue(revived != null && revived.isAlive(), "Revived villager must be alive");
            h.assertTrue(originalUuid.equals(revived.getUUID()), "Revived UUID must match deceased villager");
            int bread = ((InventoryCarrier) revived).getInventory().countItem(Items.BREAD);
            h.assertTrue(bread == 5, "Expected 5 bread restored, got " + bread);

            StaffOfLifeRevival.RevivalResult second =
                    StaffOfLifeRevival.tryRevive(player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, corpse, data);
            h.assertTrue(!second.success(), "Second revival on already revived corpse must fail");
            h.succeed();
        });
    }

    @AfterBatch(batch = "timers")
    public static void clearTimerPins(net.minecraft.server.level.ServerLevel ignored) {
        ConfigAccess.unpin(McaCorpsesConfig.SERVER.villagerSkeletonTime);
        ConfigAccess.unpin(McaCorpsesConfig.SERVER.villagerEmptyDespawnTime);
    }

    @GameTest(template = "empty", batch = "timers", timeoutTicks = 80)
    public static void timerOverridesControlSkeletonAndDespawn(GameTestHelper h) {
        floor(h);
        ConfigAccess.pin(McaCorpsesConfig.SERVER.villagerSkeletonTime, 5);
        ConfigAccess.pin(McaCorpsesConfig.SERVER.villagerEmptyDespawnTime, 12);

        McaCorpseData data = new McaCorpseData(
                "mca:male_villager",
                UUID.randomUUID(),
                "TimerTest",
                VillagerKind.VILLAGER,
                false,
                null,
                OptionalInt.empty(),
                null,
                new CompoundTag(),
                new CompoundTag());
        InventoryClassifier.CorpseInventoryLayout emptyLayout = InventoryClassifier.classify(
                VillagerKind.VILLAGER, Map.of(), List.of(), List.of(), Set.of(), false, false);
        Entity corpse = McaCorpseSpawner.spawn(
                h.getLevel(), h.absoluteVec(new Vec3(5.5, 1.0, 5.5)), 0.0F, data, emptyLayout);
        h.assertTrue(corpse != null, "Failed to spawn test corpse");

        h.runAfterDelay(7, () -> {
            h.assertTrue(!corpse.isRemoved(), "Corpse despawned too early");
            h.assertTrue(CorpseBinding.isSkeleton(corpse), "Corpse did not turn into skeleton at tick 5");
            h.runAfterDelay(10, () -> {
                h.assertTrue(corpse.isRemoved(), "Empty corpse did not despawn after emptyDespawnTime=12");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void hiddenProxyDoesNotSpawnCorpse(GameTestHelper h) {
        floor(h);
        Mob proxy = spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        proxy.addTag("mcamobcompat_proxy");
        proxy.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);

        h.runAfterDelay(5, () -> {
            h.assertTrue(findCorpses(h).isEmpty(), "Hidden proxy must never spawn a standalone corpse");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void corpseNonOwnerAccessPermitted(GameTestHelper h) {
        floor(h);
        Mob villager = spawnMcaEntity(h, McaEntities.FEMALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        ((InventoryCarrier) villager).getInventory().setItem(0, new ItemStack(Items.APPLE, 3));
        villager.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);

        h.runAfterDelay(5, () -> {
            List<Entity> corpses = findCorpses(h);
            h.assertTrue(corpses.size() == 1, "Expected 1 corpse");
            Entity corpse = corpses.get(0);

            ServerPlayer player = fakePlayer(h, "looter");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            ConfigAccess.override(McaCorpsesConfig.SERVER.allowNonOwnerAccess, true, () -> {
                var event = new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, corpse);
                MinecraftForge.EVENT_BUS.post(event);
                // Even if Corpse's own onlyOwnerAccess is false (meaning Corpse handles it directly),
                // opening via CorpseBinding must succeed without error.
                h.assertTrue(CorpseBinding.openCorpseGui(player, corpse), "openCorpseGui failed");
            });
            h.assertTrue(player.containerMenu != player.inventoryMenu,
                    "Expected player containerMenu to open for MCA corpse");
            player.closeContainer();
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void finalForgeDropsAndLateMcaInventoryAreCapturedOnce(GameTestHelper h) {
        floor(h);
        Mob villager = spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        ((InventoryCarrier) villager).getInventory().setItem(0, new ItemStack(Items.EMERALD, 7));
        killWithFinalDropListener(villager, false);
        h.runAfterDelay(5, () -> {
            Entity corpse = onlyCorpse(h);
            h.assertTrue(count(corpse, Items.EMERALD) == 10, "Expected 7 carried and 3 modified-event emeralds");
            h.assertTrue(findDrops(h).isEmpty(), "Transferred drops also spawned on the ground");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void finalForgeCancellationLeavesOnlyMcaCarriedInventory(GameTestHelper h) {
        floor(h);
        Mob villager = spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        ((InventoryCarrier) villager).getInventory().setItem(0, new ItemStack(Items.EMERALD, 7));
        killWithFinalDropListener(villager, true);
        h.runAfterDelay(5, () -> {
            h.assertTrue(count(onlyCorpse(h), Items.EMERALD) == 7, "Canceled Forge drops became lootable");
            h.assertTrue(findDrops(h).isEmpty(), "Expected nothing on the ground");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void finalDropsPreserveTheOriginalLootingLevel(GameTestHelper h) {
        floor(h);
        Mob villager = spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        ServerPlayer attacker = fakePlayer(h, "looting_enchantment");
        ItemStack weapon = new ItemStack(Items.IRON_SWORD);
        weapon.enchant(Enchantments.MOB_LOOTING, 3);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        FinalDropListener listener = new FinalDropListener(villager, false);
        MinecraftForge.EVENT_BUS.register(listener);
        try {
            villager.hurt(villager.damageSources().playerAttack(attacker), 1000.0F);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
        h.runAfterDelay(5, () -> {
            h.assertTrue(listener.looting == 3, "Forge did not receive the original Looting level");
            h.assertTrue(count(onlyCorpse(h), Items.EMERALD) == 3, "Looting fixture's drop was lost");
            h.assertTrue(findDrops(h).isEmpty(), "The Looting fixture's drop was duplicated");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void crimeEquipmentAndTradeStockTransferExactlyOnce(GameTestHelper h) {
        if (!ModList.get().isLoaded("mcacrime")) {
            h.succeed();
            return;
        }
        floor(h);
        Villager villager = (Villager) spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        villager.setAge(0);
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER));
        villager.getOffers().clear();
        villager.getOffers().add(new MerchantOffer(new ItemStack(Items.EMERALD), new ItemStack(Items.BOOK, 4),
                3, 0, 0.0F));
        ItemStack held = new ItemStack(Items.IRON_HOE);
        villager.setItemSlot(EquipmentSlot.MAINHAND, held);
        ((InventoryCarrier) villager).getInventory().setItem(0, held.copy());
        ItemStack cursed = new ItemStack(Items.IRON_HELMET);
        cursed.enchant(Enchantments.VANISHING_CURSE, 1);
        villager.setItemSlot(EquipmentSlot.HEAD, cursed);
        villager.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);
        h.runAfterDelay(5, () -> {
            Entity corpse = onlyCorpse(h);
            h.assertTrue(count(corpse, Items.BOOK) == 4, "Crime's stocked trade output must appear once");
            h.assertTrue(count(corpse, Items.IRON_HOE) == 2, "Two independent identical hoes must both remain");
            h.assertTrue(count(corpse, Items.IRON_HELMET) == 0, "Vanishing gear became lootable");
            h.assertTrue(findDrops(h).isEmpty(), "Crime loot appeared both on the ground and in a corpse");
            McaCorpseData data = McaCorpseData.read(corpse);
            var offers = new net.minecraft.world.item.trading.MerchantOffers(data.revivalNbt().getCompound("Offers"));
            h.assertTrue(offers.size() == 1 && offers.get(0).isOutOfStock(),
                    "Revival would restore the already-dropped trade stock");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void witchCorpseUsesGenericAdapterAndNativeEquipmentPolicy(GameTestHelper h) {
        if (!ModList.get().isLoaded("mcamobcompat")) {
            h.succeed();
            return;
        }
        floor(h);
        Mob witch = spawnMcaEntity(h, EntityType.getKey(EntityType.WITCH), new Vec3(5.5, 1.0, 5.5));
        witch.setNoAi(true);
        witch.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        witch.setDropChance(EquipmentSlot.HEAD, 0.0F);
        Mob identity = linkCharacter(h, witch);
        witch.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);

        h.runAfterDelay(5, () -> {
            Entity corpse = onlyCorpse(h);
            McaCorpseData data = McaCorpseData.read(corpse);
            h.assertTrue(data.kind() == VillagerKind.BRIDGED_CHARACTER, "Witch must use generic adapter support");
            h.assertTrue(data.hostile() && identity.getUUID().equals(data.villagerUuid()), "Wrong character identity");
            h.assertTrue(data.snapshotNbt().getBoolean(SnapshotSanitizer.USE_MCA_VIEW), "Missing MCA appearance");
            h.assertTrue("minecraft:witch".equals(data.snapshotNbt().getCompound(SnapshotSanitizer.NATIVE_VIEW)
                    .getString("id")), "Missing native fallback");
            h.assertTrue(count(corpse, Items.DIAMOND_HELMET) == 0, "A visual-only helmet became lootable");
            h.assertTrue(data.snapshotNbt().getCompound(SnapshotSanitizer.COSMETIC_EQUIPMENT)
                    .contains(EquipmentSlot.HEAD.getName()), "Missing visual-only helmet");
            h.assertTrue(findDrops(h).isEmpty(), "Native loot escaped the corpse");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void actorDeathBeforeProxyCreationRetainsAdapterPolicy(GameTestHelper h) {
        if (!ModList.get().isLoaded("mcamobcompat")) {
            h.succeed();
            return;
        }
        floor(h);
        Mob witch = spawnMcaEntity(h, EntityType.getKey(EntityType.WITCH), new Vec3(5.5, 1.0, 5.5));
        witch.hurt(witch.damageSources().genericKill(), 1000.0F);
        ConfigAccess.override(McaCorpsesConfig.SERVER.enableBridgedPillagers, false, () -> {
            Mob pillager = spawnMcaEntity(h, EntityType.getKey(EntityType.PILLAGER), new Vec3(7.5, 1.0, 5.5));
            pillager.hurt(pillager.damageSources().genericKill(), 1000.0F);
        });
        h.runAfterDelay(5, () -> {
            McaCorpseData data = McaCorpseData.read(onlyCorpse(h));
            h.assertTrue(witch.getUUID().equals(data.villagerUuid()), "Missing identity must use the actor's UUID");
            h.assertTrue(data.hostile(), "The missing proxy erased the Witch adapter's hostile standing");
            h.assertTrue(!data.snapshotNbt().getBoolean(SnapshotSanitizer.USE_MCA_VIEW),
                    "An actor without a proxy must use its native appearance");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nativeAppearanceAndDisabledAdaptersFollowMobCompatSettings(GameTestHelper h) {
        if (!ModList.get().isLoaded("mcamobcompat")) {
            h.succeed();
            return;
        }
        floor(h);
        Mob witch = spawnMcaEntity(h, EntityType.getKey(EntityType.WITCH), new Vec3(5.5, 1.0, 5.5));
        witch.setNoAi(true);
        linkCharacter(h, witch);
        var appearance = mobConfig("witchesAppearance");
        var enabled = mobConfig("witchesEnabled");
        setTemporarily(appearance, "NATIVE", () -> witch.hurt(witch.damageSources().genericKill(), 1000.0F));

        setTemporarily(enabled, false, () -> {
            Mob disabled = spawnMcaEntity(h, EntityType.getKey(EntityType.WITCH), new Vec3(7.5, 1.0, 5.5));
            disabled.setNoAi(true);
            disabled.hurt(disabled.damageSources().genericKill(), 1000.0F);
        });
        h.runAfterDelay(5, () -> {
            McaCorpseData data = McaCorpseData.read(onlyCorpse(h));
            h.assertTrue(!data.snapshotNbt().getBoolean(SnapshotSanitizer.USE_MCA_VIEW),
                    "Mob Compat's NATIVE mode was ignored");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void enlistedGuardMergesApprovedIdentityAndNativeLoot(GameTestHelper h) {
        if (!ModList.get().isLoaded("mcacrime") || !ModList.get().isLoaded("mcamobcompat")
                || !ModList.get().isLoaded("guardvillagers")) {
            h.succeed();
            return;
        }
        floor(h);
        Villager villager = (Villager) spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        villager.setAge(0);
        ServerPlayer player = fakePlayer(h, "enlister");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Mob actor;
        try {
            Class<?> transitions = Class.forName("dev.otectus.mcamobcompat.character.CharacterTransitions");
            Object outcome = transitions.getMethod("enlistGuard", ServerPlayer.class, Villager.class)
                    .invoke(null, player, villager);
            actor = (Mob) outcome.getClass().getMethod("actor").invoke(outcome);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not enlist an MCA guard", failure);
        }
        h.assertTrue(actor != null, "Mob Compat refused enlisted guard fixture");
        actor.setNoAi(true);
        ((InventoryCarrier) villager).getInventory().setItem(0, new ItemStack(Items.EMERALD, 7));
        villager.getOffers().clear();
        villager.getOffers().add(new MerchantOffer(new ItemStack(Items.EMERALD), new ItemStack(Items.BOOK, 4),
                3, 0, 0.0F));
        killWithFinalDropListener(actor, false);
        h.runAfterDelay(5, () -> {
            Entity corpse = onlyCorpse(h);
            h.assertTrue(McaCorpseData.read(corpse).villagerUuid().equals(villager.getUUID()),
                    "Corpse lost the enlisted villager's identity");
            h.assertTrue(count(corpse, Items.EMERALD) == 10, "Native loot and civilian possessions failed to merge");
            h.assertTrue(count(corpse, Items.BOOK) == 4, "Crime loot from the enlisted identity failed to merge");
            h.assertTrue(findDrops(h).isEmpty(), "Relayed death loot appeared on the ground");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void ownedRecruitRetainsOwnerAndNativeInventory(GameTestHelper h) {
        if (!ModList.get().isLoaded("mcamobcompat") || !ModList.get().isLoaded("recruits")) {
            h.succeed();
            return;
        }
        floor(h);
        Mob recruit = spawnMcaEntity(h, McaCorpses.location("recruits", "recruit"), new Vec3(5.5, 1.0, 5.5));
        recruit.setNoAi(true);
        ServerPlayer owner = fakePlayer(h, "recruit_owner");
        try {
            recruit.getClass().getMethod("setOwnerUUID", Optional.class).invoke(recruit, Optional.of(owner.getUUID()));
            Container inventory = (Container) recruit.getClass().getMethod("getInventory").invoke(recruit);
            inventory.setItem(9, new ItemStack(Items.APPLE, 3));
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Failed to create an owned recruit fixture", failure);
        }
        linkCharacter(h, recruit);
        recruit.hurt(recruit.damageSources().genericKill(), 1000.0F);
        h.runAfterDelay(5, () -> {
            Entity corpse = onlyCorpse(h);
            h.assertTrue(owner.getUUID().equals(McaCorpseData.read(corpse).owner()), "Native recruit owner was lost");
            h.assertTrue(count(corpse, Items.APPLE) == 3, "Native recruit inventory did not transfer exactly once");
            h.assertTrue(findDrops(h).isEmpty(), "Recruit inventory also appeared on the ground");
            h.assertTrue(CorpseBinding.openCorpseGui(owner, corpse), "Owner cannot open corpse");
            var menu = owner.containerMenu;
            int apple = menu.slots.stream().filter(slot -> slot.getItem().is(Items.APPLE))
                    .findFirst().orElseThrow().index;
            menu.clicked(apple, 0, ClickType.PICKUP, owner);
            h.assertTrue(!McaCorpseData.read(corpse).hasLooted(owner.getUUID()), "Owner was credited with theft");
            owner.closeContainer();
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nativeRecruitCorpseStockSurvivesDisabledMobLoot(GameTestHelper h) {
        if (!ModList.get().isLoaded("mcamobcompat") || !ModList.get().isLoaded("recruits")) {
            h.succeed();
            return;
        }
        floor(h);
        Mob recruit = spawnMcaEntity(h, McaCorpses.location("recruits", "recruit"), new Vec3(5.5, 1.0, 5.5));
        recruit.setNoAi(true);
        try {
            Container inventory = (Container) recruit.getClass().getMethod("getInventory").invoke(recruit);
            inventory.setItem(9, new ItemStack(Items.SPONGE, 3));
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Failed to stock the recruit inventory", failure);
        }
        linkCharacter(h, recruit);
        var rule = h.getLevel().getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        boolean previous = rule.get();
        rule.set(false, h.getLevel().getServer());
        try {
            recruit.hurt(recruit.damageSources().genericKill(), 1000.0F);
        } finally {
            rule.set(previous, h.getLevel().getServer());
        }
        h.runAfterDelay(5, () -> {
            h.assertTrue(count(onlyCorpse(h), Items.SPONGE) == 3, "Native corpse stock disappeared with doMobLoot off");
            h.assertTrue(findDrops(h).isEmpty(), "Native corpse stock became loose drops");
            h.succeed();
        });
    }

    private static net.minecraftforge.common.ForgeConfigSpec.ConfigValue<?> mobConfig(String field) {
        try {
            Class<?> config = Class.forName("dev.otectus.mcamobcompat.McaMobCompatConfig");
            Object server = config.getField("SERVER").get(null);
            return (net.minecraftforge.common.ForgeConfigSpec.ConfigValue<?>) server.getClass().getField(field).get(server);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Missing Mob Compat fixture setting " + field, failure);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setTemporarily(net.minecraftforge.common.ForgeConfigSpec.ConfigValue option,
                                       Object value, Runnable task) {
        Object previous = option.get();
        Object replacement = value instanceof String key && previous instanceof Enum member
                ? Enum.valueOf(member.getDeclaringClass(), key) : value;
        try {
            Class<?> access = Class.forName("dev.otectus.mcamobcompat.util.ConfigAccess");
            access.getMethod("override", net.minecraftforge.common.ForgeConfigSpec.ConfigValue.class,
                    Object.class, Runnable.class).invoke(null, option, replacement, task);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not apply the Mob Compat fixture setting", failure);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void vanillaClickAttributesLootToTheActualPlayer(GameTestHelper h) {
        floor(h);
        Mob villager = spawnMcaEntity(h, McaEntities.MALE_VILLAGER, new Vec3(5.5, 1.0, 5.5));
        ((InventoryCarrier) villager).getInventory().setItem(0, new ItemStack(Items.APPLE, 3));
        villager.hurt(h.getLevel().damageSources().genericKill(), 1000.0F);
        h.runAfterDelay(5, () -> {
            Entity corpse = onlyCorpse(h);
            ServerPlayer observer = fakePlayer(h, "observer");
            ServerPlayer looter = fakePlayer(h, "clicker");
            h.assertTrue(CorpseBinding.openCorpseGui(observer, corpse), "Observer cannot open corpse");
            h.assertTrue(CorpseBinding.openCorpseGui(looter, corpse), "Looter cannot open corpse");
            var menu = looter.containerMenu;
            int apple = menu.slots.stream().filter(slot -> slot.getItem().is(Items.APPLE))
                    .findFirst().orElseThrow().index;
            menu.clicked(apple, 0, ClickType.PICKUP, looter);
            McaCorpseData data = McaCorpseData.read(corpse);
            h.assertTrue(data.hasLooted(looter.getUUID()), "Click did not count as looting");
            h.assertTrue(!data.hasLooted(observer.getUUID()), "Concurrent observer was charged for the looter's click");
            observer.closeContainer();
            looter.closeContainer();
            h.succeed();
        });
    }

    private static Mob linkCharacter(GameTestHelper h, Mob actor) {
        try {
            Class<?> proxy = Class.forName("dev.otectus.mcamobcompat.bridge.GuardProxy");
            Object identity = proxy.getMethod("createImmediate", net.minecraft.server.level.ServerLevel.class, Mob.class)
                    .invoke(null, h.getLevel(), actor);
            if (identity instanceof Mob mob) {
                return mob;
            }
            throw new IllegalStateException("Mob Compat did not link " + actor.getType());
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Failed to create a Mob Compat character", failure);
        }
    }

    public static final class FinalDropListener {
        private final Mob target;
        private final boolean cancel;
        private int looting;

        FinalDropListener(Mob target, boolean cancel) {
            this.target = target;
            this.cancel = cancel;
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void onDrops(LivingDropsEvent event) {
            if (event.getEntity() == target) {
                looting = event.getLootingLevel();
                event.getDrops().add(new ItemEntity(target.level(), target.getX(), target.getY(), target.getZ(),
                        new ItemStack(Items.EMERALD, 3)));
                event.setCanceled(cancel);
            }
        }
    }

    private static void killWithFinalDropListener(Mob villager, boolean cancel) {
        FinalDropListener listener = new FinalDropListener(villager, cancel);
        MinecraftForge.EVENT_BUS.register(listener);
        try {
            villager.hurt(villager.damageSources().genericKill(), 1000.0F);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }

    private static Entity onlyCorpse(GameTestHelper h) {
        List<Entity> corpses = findCorpses(h);
        h.assertTrue(corpses.size() == 1, "Expected exactly one corpse, found " + corpses.size());
        return corpses.get(0);
    }

    private static int count(Entity corpse, Item item) {
        Object death = CorpseBinding.getDeath(corpse);
        return List.of("main", "armor", "offhand", "additional").stream()
                .flatMap(section -> CorpseBinding.deathList(death, section).stream())
                .filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }
}
