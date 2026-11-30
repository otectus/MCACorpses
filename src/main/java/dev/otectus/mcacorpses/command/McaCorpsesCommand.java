package dev.otectus.mcacorpses.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.corpse.StaffOfLifeRevival;
import dev.otectus.mcacorpses.event.CorpseLifecycleHandler;
import dev.otectus.mcacorpses.hook.Hooks;
import dev.otectus.mcacorpses.integration.crime.CrimeBridge;
import dev.otectus.mcacorpses.integration.curios.CuriosCompat;
import dev.otectus.mcacorpses.integration.guardvillagers.GuardVillagersCompat;
import dev.otectus.mcacorpses.integration.mobcompat.MobCompatBridge;
import dev.otectus.mcacorpses.integration.recruits.RecruitsCompat;
import dev.otectus.mcacorpses.integration.reputation.ReputationBridge;
import dev.otectus.mcacorpses.integration.townstead.TownsteadCompat;
import dev.otectus.mcacorpses.mca.McaBinding;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.List;

/**
 * Operator diagnostics and utility commands under {@code /mcacorpses}.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID)
public final class McaCorpsesCommand {

    private static final int DEFAULT_INSPECT_RADIUS = 16;
    private static final int DEFAULT_CLEAR_RADIUS = 32;

    private McaCorpsesCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(McaCorpses.MOD_ID)
                .then(Commands.literal("status")
                        .executes(ctx -> status(ctx.getSource())))
                .then(Commands.literal("inspect")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> inspect(ctx.getSource())))
                .then(Commands.literal("revive")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> revive(ctx.getSource())))
                .then(Commands.literal("clear")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> clear(ctx.getSource(), DEFAULT_CLEAR_RADIUS, false))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 256))
                                .executes(ctx -> clear(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "radius"), false))
                                .then(Commands.argument("force", BoolArgumentType.bool())
                                        .executes(ctx -> clear(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "radius"),
                                                BoolArgumentType.getBool(ctx, "force")))))));
    }

    private static int status(CommandSourceStack source) {
        String version = ModList.get().getModContainerById(McaCorpses.MOD_ID)
                .map(c -> c.getModInfo().getVersion().toString())
                .orElse("0.1.0");
        source.sendSuccess(() -> Component.translatable("mcacorpses.command.status.header", version), false);
        source.sendSuccess(() -> Component.translatable(
                "mcacorpses.command.status.bindings",
                String.valueOf(McaBinding.packageRoot()),
                String.valueOf(CorpseBinding.isAvailable()),
                CorpseLifecycleHandler.activeCorpseCount()), false);
        source.sendSuccess(() -> Component.translatable(
                "mcacorpses.command.status.hooks",
                Hooks.armed(Hooks.CORPSE_RENDERER),
                Hooks.armed(Hooks.RECRUITS_CORPSE_SPAWNER)), false);
        source.sendSuccess(() -> Component.translatable(
                "mcacorpses.command.status.integrations",
                MobCompatBridge.isAvailable(),
                TownsteadCompat.isAvailable(),
                CuriosCompat.isAvailable(),
                RecruitsCompat.isAvailable(),
                GuardVillagersCompat.isAvailable(),
                CrimeBridge.isAvailable(),
                ReputationBridge.isAvailable()), false);
        return 1;
    }

    private static int inspect(CommandSourceStack source) {
        Entity corpse = findNearestCorpse(source, DEFAULT_INSPECT_RADIUS);
        if (corpse == null) {
            source.sendFailure(Component.translatable("mcacorpses.command.none_nearby", DEFAULT_INSPECT_RADIUS));
            return 0;
        }
        McaCorpseData data = McaCorpseData.read(corpse);
        if (data == null) {
            return 0;
        }
        int itemCount = countCorpseItems(corpse);
        source.sendSuccess(() -> Component.literal(String.format(
                "MCA Corpse [%s] uuid=%s kind=%s type=%s hostile=%s skeleton=%s age=%d emptyAge=%d revived=%s items=%d outfit=%s",
                data.villagerName(),
                data.villagerUuid(),
                data.kind(),
                data.villagerEntityType(),
                data.hostile(),
                CorpseBinding.isSkeleton(corpse),
                data.mcaAge(),
                data.mcaEmptyAge(),
                data.revived(),
                itemCount,
                data.roleOutfit() == null ? "none" : data.roleOutfit())), false);
        return 1;
    }

    private static int revive(CommandSourceStack source) {
        Entity corpse = findNearestCorpse(source, DEFAULT_INSPECT_RADIUS);
        if (corpse == null) {
            source.sendFailure(Component.translatable("mcacorpses.command.none_nearby", DEFAULT_INSPECT_RADIUS));
            return 0;
        }
        McaCorpseData data = McaCorpseData.read(corpse);
        if (data == null) {
            return 0;
        }
        ServerPlayer player = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        StaffOfLifeRevival.RevivalResult result =
                StaffOfLifeRevival.tryRevive(player, null, ItemStack.EMPTY, corpse, data);
        if (!result.success()) {
            if (result.translationKey() != null) {
                source.sendFailure(Component.translatable(result.translationKey(), data.villagerName()));
            }
            return 0;
        }
        if (player == null) {
            source.sendSuccess(() -> Component.translatable("mcacorpses.revive.success", data.villagerName()), true);
        }
        return 1;
    }

    private static int clear(CommandSourceStack source, int radius, boolean force) {
        ServerLevel level = source.getLevel();
        Vec3 pos = source.getPosition();
        AABB box = new AABB(pos, pos).inflate(radius);
        List<Entity> targets = level.getEntities((Entity) null, box, e ->
                McaCorpseData.isMcaCorpse(e) && (force || CorpseBinding.isEmpty(e)));
        int removed = 0;
        for (Entity target : targets) {
            target.discard();
            removed++;
        }
        final int total = removed;
        source.sendSuccess(() -> Component.translatable("mcacorpses.command.cleared", total), true);
        return total;
    }

    private static Entity findNearestCorpse(CommandSourceStack source, int radius) {
        ServerLevel level = source.getLevel();
        Vec3 pos = source.getPosition();
        AABB box = new AABB(pos, pos).inflate(radius);
        return level.getEntities((Entity) null, box, McaCorpseData::isMcaCorpse).stream()
                .min(Comparator.comparingDouble(e -> e.position().distanceToSqr(pos)))
                .orElse(null);
    }

    private static int countCorpseItems(Entity corpse) {
        Object death = CorpseBinding.getDeath(corpse);
        if (death == null) {
            return 0;
        }
        return countNonEmpty(CorpseBinding.deathList(death, "main"))
                + countNonEmpty(CorpseBinding.deathList(death, "armor"))
                + countNonEmpty(CorpseBinding.deathList(death, "offhand"))
                + countNonEmpty(CorpseBinding.deathList(death, "additional"));
    }

    private static int countNonEmpty(NonNullList<ItemStack> stacks) {
        int total = 0;
        for (ItemStack s : stacks) {
            if (s != null && !s.isEmpty()) {
                total++;
            }
        }
        return total;
    }
}
