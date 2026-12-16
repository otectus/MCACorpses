package dev.otectus.mcacorpses.corpse;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.integration.reputation.ReputationBridge;
import dev.otectus.mcacorpses.integration.townstead.TownsteadCompat;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Handles reviving an MCA villager directly from their corpse using MCA's Staff of Life
 * (or operator command), while guarding against duplicate tombstones and restoring remaining items.
 */
public final class StaffOfLifeRevival {

    private static final int TOMBSTONE_SEARCH_RADIUS = 192;

    public record RevivalResult(boolean success, Entity revivedEntity, String translationKey) {
    }

    private StaffOfLifeRevival() {
    }

    public static RevivalResult tryRevive(
            ServerPlayer player,
            InteractionHand hand,
            ItemStack staffStack,
            Entity corpse,
            McaCorpseData data) {

        if (corpse == null || data == null || !(corpse.level() instanceof ServerLevel level)) {
            return new RevivalResult(false, null, "mcacorpses.revive.failed");
        }

        boolean skeleton = CorpseBinding.isSkeleton(corpse);
        boolean hasData = data.revivalNbt() != null && !data.revivalNbt().isEmpty();
        CorpsePolicy.RevivalRejection rejection = CorpsePolicy.canRevive(
                ConfigAccess.bool(McaCorpsesConfig.SERVER.enableStaffOfLifeRevival, true),
                data.revived(),
                data.kind().isZombie(),
                ConfigAccess.bool(McaCorpsesConfig.SERVER.allowRevivingZombieCorpses, false),
                skeleton,
                ConfigAccess.bool(McaCorpsesConfig.SERVER.allowRevivingSkeletonCorpses, true),
                hasData);

        if (rejection != CorpsePolicy.RevivalRejection.NONE) {
            String key = switch (rejection) {
                case DISABLED -> null;
                case ALREADY_REVIVED -> "mcacorpses.revive.already_revived";
                case ZOMBIE_DISABLED -> "mcacorpses.revive.zombie_disabled";
                case SKELETON_DISABLED -> "mcacorpses.revive.skeleton_disabled";
                case NO_REVIVAL_DATA -> "mcacorpses.revive.no_data";
                default -> "mcacorpses.revive.failed";
            };
            if (player != null && key != null) {
                player.displayClientMessage(Component.translatable(key), true);
            }
            return new RevivalResult(false, null, key);
        }

        // Guard against cloning a villager already alive, and finish discarding any dying body
        // still playing its 20-tick death animation so the canonical UUID is free.
        Entity existing = level.getEntity(data.villagerUuid());
        if (existing != null) {
            boolean dying = !existing.isAlive()
                    || (existing instanceof LivingEntity livingExisting && livingExisting.isDeadOrDying());
            if (dying) {
                existing.discard();
            } else {
                data.setRevived(true);
                McaCorpseData.write(corpse, data);
                if (player != null) {
                    player.displayClientMessage(
                            Component.translatable("mcacorpses.revive.already_alive", displayName(data)), true);
                }
                return new RevivalResult(false, null, "mcacorpses.revive.already_alive");
            }
        }

        Optional<Boolean> deceasedOpt = McaBinding.isDeceasedInFamilyTree(level, data.villagerUuid());
        if (deceasedOpt.isPresent() && !deceasedOpt.get()) {
            data.setRevived(true);
            McaCorpseData.write(corpse, data);
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("mcacorpses.revive.already_alive", displayName(data)), true);
            }
            return new RevivalResult(false, null, "mcacorpses.revive.already_alive");
        }

        Entity revived = instantiateFromData(level, corpse, data);
        if (revived == null) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("mcacorpses.revive.failed", displayName(data)), true);
            }
            return new RevivalResult(false, null, "mcacorpses.revive.failed");
        }

        if (!level.addFreshEntity(revived)) {
            // Loading MCA villager data can mark the family member alive before Forge accepts the spawn.
            if (level.getEntity(data.villagerUuid()) == null) {
                McaBinding.setDeceasedInFamilyTree(level, data.villagerUuid(), true);
            }
            return new RevivalResult(false, null, "mcacorpses.revive.failed");
        }
        data.setRevived(true);
        McaCorpseData.write(corpse, data);

        if (ConfigAccess.bool(McaCorpsesConfig.SERVER.restoreRemainingCorpseItems, true)) {
            restoreCorpseInventory(level, corpse, revived);
        }

        McaBinding.setDeceasedInFamilyTree(level, data.villagerUuid(), false);
        if (ConfigAccess.bool(McaCorpsesConfig.SERVER.clearMatchingTombstone, true)) {
            int cleared = McaBinding.clearMatchingTombstones(
                    level, corpse.blockPosition(), data.villagerUuid(), TOMBSTONE_SEARCH_RADIUS);
            if (cleared > 0) {
                McaCorpses.debug("Cleared {} matching tombstone(s) after corpse revival of {}",
                        cleared, data.villagerUuid());
            }
        }
        TownsteadCompat.onVillagerRevived(revived);

        spawnRevivalEffects(level, corpse);

        if (player != null && staffStack != null && !staffStack.isEmpty() && !player.getAbilities().instabuild) {
            InteractionHand usedHand = hand == null ? InteractionHand.MAIN_HAND : hand;
            staffStack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(usedHand));
        }

        corpse.discard();

        if (player != null) {
            player.displayClientMessage(
                    Component.translatable("mcacorpses.revive.success", displayName(data)), true);
        }

        if (player != null
                && !data.hostile()
                && ConfigAccess.bool(McaCorpsesConfig.COMMON.enableReputation, true)
                && ConfigAccess.bool(McaCorpsesConfig.SERVER.enableReputationHooks, true)
                && ConfigAccess.bool(McaCorpsesConfig.SERVER.rewardRevivingFriendlyCorpses, true)) {
            ReputationBridge.recordVillagerRevived(level, player, corpse, data);
        }

        return new RevivalResult(true, revived, "mcacorpses.revive.success");
    }

    private static Entity instantiateFromData(ServerLevel level, Entity corpse, McaCorpseData data) {
        ResourceLocation typeId = ResourceLocation.tryParse(data.villagerEntityType());
        if (typeId == null) {
            typeId = McaCorpses.location("mca", data.kind().isZombie() ? "male_zombie_villager" : "male_villager");
        }
        Optional<EntityType<?>> optType = BuiltInRegistries.ENTITY_TYPE.getOptional(typeId);
        if (optType.isEmpty()) {
            return null;
        }
        Entity created = optType.get().create(level);
        if (created == null) {
            return null;
        }

        CompoundTag revivalNbt = SnapshotSanitizer.sanitizeForRevival(data.revivalNbt());
        revivalNbt.putUUID("UUID", data.villagerUuid());
        created.load(revivalNbt);
        created.setUUID(data.villagerUuid());
        created.moveTo(corpse.getX(), corpse.getY(), corpse.getZ(), corpse.getYRot(), 0.0F);
        created.setDeltaMovement(0.0, 0.0, 0.0);

        if (created instanceof LivingEntity living) {
            living.setHealth(living.getMaxHealth());
            living.removeAllEffects();
        }
        return created;
    }

    private static void restoreCorpseInventory(ServerLevel level, Entity corpse, Entity revived) {
        Object death = CorpseBinding.getDeath(corpse);
        if (death == null) {
            return;
        }
        NonNullList<ItemStack> armor = CorpseBinding.deathList(death, "armor");
        NonNullList<ItemStack> offhand = CorpseBinding.deathList(death, "offhand");
        NonNullList<ItemStack> main = CorpseBinding.deathList(death, "main");
        NonNullList<ItemStack> additional = CorpseBinding.deathList(death, "additional");

        Container targetContainer = null;
        if (revived instanceof InventoryCarrier carrier) {
            targetContainer = carrier.getInventory();
        } else {
            targetContainer = McaBinding.zombieInventory(revived);
        }

        List<ItemStack> overflow = new ArrayList<>();
        Set<EquipmentSlot> assignedArmor = TownsteadCompat.assignedArmorSlots(revived);
        if (revived instanceof LivingEntity living) {
            restoreArmorSlot(living, EquipmentSlot.FEET, armor, 0, assignedArmor, targetContainer, overflow);
            restoreArmorSlot(living, EquipmentSlot.LEGS, armor, 1, assignedArmor, targetContainer, overflow);
            restoreArmorSlot(living, EquipmentSlot.CHEST, armor, 2, assignedArmor, targetContainer, overflow);
            restoreArmorSlot(living, EquipmentSlot.HEAD, armor, 3, assignedArmor, targetContainer, overflow);
        }
        if (!offhand.isEmpty()) {
            if (targetContainer != null) {
                insertOrCollect(targetContainer, offhand.get(0), overflow);
            } else if (revived instanceof LivingEntity living) {
                applySlot(living, EquipmentSlot.OFFHAND, offhand, 0, overflow);
            }
        }

        for (ItemStack stack : main) {
            insertOrCollect(targetContainer, stack, overflow);
        }
        for (ItemStack extra : additional) {
            insertOrCollect(targetContainer, extra, overflow);
        }

        for (ItemStack drop : overflow) {
            if (!drop.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, revived.getX(), revived.getY() + 0.25, revived.getZ(), drop));
            }
        }

        // Clear Death lists so corpse holds nothing left if anything inspects it before discard.
        clearList(main);
        clearList(armor);
        clearList(offhand);
        additional.clear();
    }

    private static void restoreArmorSlot(
            LivingEntity living,
            EquipmentSlot slot,
            NonNullList<ItemStack> list,
            int idx,
            Set<EquipmentSlot> assignedArmor,
            Container targetContainer,
            List<ItemStack> overflow) {
        if (idx >= list.size()) {
            return;
        }
        ItemStack stack = list.get(idx);
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if ((assignedArmor != null && assignedArmor.contains(slot)) || targetContainer == null) {
            applySlot(living, slot, list, idx, overflow);
        } else {
            insertOrCollect(targetContainer, stack, overflow);
        }
    }

    private static void applySlot(
            LivingEntity living,
            EquipmentSlot slot,
            NonNullList<ItemStack> list,
            int idx,
            List<ItemStack> overflow) {
        if (idx >= list.size()) {
            return;
        }
        ItemStack stack = list.get(idx);
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (living.getItemBySlot(slot).isEmpty()) {
            living.setItemSlot(slot, stack.copy());
        } else {
            overflow.add(stack.copy());
        }
    }

    private static void insertOrCollect(Container container, ItemStack stack, List<ItemStack> overflow) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        ItemStack remaining = stack.copy();
        if (container != null) {
            for (int i = 0; i < container.getContainerSize() && !remaining.isEmpty(); i++) {
                ItemStack existing = container.getItem(i);
                if (existing.isEmpty()) {
                    container.setItem(i, remaining.copy());
                    remaining = ItemStack.EMPTY;
                    break;
                } else if (ItemStack.isSameItemSameTags(existing, remaining)
                        && existing.getCount() < existing.getMaxStackSize()) {
                    int space = existing.getMaxStackSize() - existing.getCount();
                    int move = Math.min(space, remaining.getCount());
                    existing.grow(move);
                    remaining.shrink(move);
                }
            }
            container.setChanged();
        }
        if (!remaining.isEmpty()) {
            overflow.add(remaining);
        }
    }

    private static void clearList(NonNullList<ItemStack> list) {
        for (int i = 0; i < list.size(); i++) {
            list.set(i, ItemStack.EMPTY);
        }
    }

    private static void spawnRevivalEffects(ServerLevel level, Entity corpse) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.setVisualOnly(true);
            bolt.moveTo(corpse.getX(), corpse.getY(), corpse.getZ());
            level.addFreshEntity(bolt);
        }
        level.playSound(null, corpse.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                corpse.getX(), corpse.getY() + 0.5, corpse.getZ(), 24, 0.4, 0.5, 0.4, 0.15);
        level.sendParticles(ParticleTypes.SOUL,
                corpse.getX(), corpse.getY() + 0.4, corpse.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
    }

    private static String displayName(McaCorpseData data) {
        return data.villagerName().isBlank() ? "Villager" : data.villagerName();
    }
}
