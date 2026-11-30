package dev.otectus.mcacorpses.gametest;

import com.mojang.authlib.GameProfile;
import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.InventoryClassifier;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.corpse.McaCorpseSpawner;
import dev.otectus.mcacorpses.corpse.StaffOfLifeRevival;
import dev.otectus.mcacorpses.corpse.VillagerKind;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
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
}
