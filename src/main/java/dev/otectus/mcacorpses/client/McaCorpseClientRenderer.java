package dev.otectus.mcacorpses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.SnapshotSanitizer;
import dev.otectus.mcacorpses.hook.Hooks;
import dev.otectus.mcacorpses.integration.mobcompat.MobCompatBridge;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Renders an MCA {@code CorpseEntity} using the deceased villager's detached MCA entity view
 * (including MCA genetics/skin/hair/clothes/age and Townstead visual layers) in Corpse's lying-flat pose.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID, value = Dist.CLIENT)
public final class McaCorpseClientRenderer {

    private static LivingEntity renderingView;

    private McaCorpseClientRenderer() {
    }

    public static boolean renderIfMcaCorpse(
            Entity corpse,
            float entityYaw,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight) {
        Hooks.called(Hooks.CORPSE_RENDERER);
        if (corpse == null || !ConfigAccess.bool(McaCorpsesConfig.CLIENT.renderMcaVillagerCorpses, true)) {
            return false;
        }
        if (CorpseBinding.isSkeleton(corpse)) {
            return false;
        }
        ClientCorpseRegistry.VisualEntry view = ClientCorpseRegistry.getOrCreateView(corpse);
        if (view == null) {
            return false;
        }
        LivingEntity dummy = view.dummy;

        CorpseBinding.CorpseConfigSnapshot cfg = CorpseBinding.serverConfig();
        boolean showEquipment = cfg.renderEquipment()
                && ConfigAccess.bool(McaCorpsesConfig.CLIENT.renderCorpseEquipment, true);
        CompoundTag cosmetic = view.snapshotNbt.getCompound(SnapshotSanitizer.COSMETIC_EQUIPMENT);
        LivingEntity nativeView = view.nativeDummy;
        poseStack.pushPose();
        LivingEntity previousView = renderingView;
        renderingView = dummy;
        try {
            prepareView(corpse, dummy, showEquipment, cosmetic);
            if (nativeView != null && nativeView != dummy) {
                prepareView(corpse, nativeView, showEquipment, cosmetic);
            }
            // Native rigs can be much shorter or taller than the standard MCA model.
            double center = dummy == nativeView ? dummy.getBbHeight() * 0.5D : 1.0D;
            poseStack.mulPose(Axis.YP.rotationDegrees(-corpse.getYRot()));
            if (cfg.spawnOnFace()) {
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.translate(0.0D, -center, -0.125625D);
            } else {
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                poseStack.translate(0.0D, -center, 0.125625D);
            }

            if (nativeView != null && nativeView != dummy && view.snapshotNbt.hasUUID(SnapshotSanitizer.CHARACTER)
                    && MobCompatBridge.renderDetachedCharacter(nativeView, dummy,
                            view.snapshotNbt.getUUID(SnapshotSanitizer.CHARACTER),
                            ConfigAccess.bool(McaCorpsesConfig.CLIENT.renderRoleOutfits, true)
                                    && view.snapshotNbt.getBoolean(SnapshotSanitizer.ROLE_OUTFITS),
                            poseStack, bufferSource, packedLight)) {
                return true;
            }
            EntityRenderer<? super LivingEntity> renderer =
                    Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummy);
            renderer.render(dummy, 0.0F, 1.0F, poseStack, bufferSource, packedLight);
            return true;
        } catch (Throwable t) {
            ClientCorpseRegistry.markFailedView(corpse, t);
            return false;
        } finally {
            renderingView = previousView;
            poseStack.popPose();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hideDetachedNameTag(RenderNameTagEvent event) {
        if (event.getEntity() == renderingView) {
            event.setResult(Event.Result.DENY);
        }
    }

    private static void prepareView(Entity corpse, LivingEntity dummy, boolean showEquipment, CompoundTag cosmetic) {
        syncEquipment(corpse, dummy, showEquipment, cosmetic);
        dummy.setPos(corpse.getX(), corpse.getY(), corpse.getZ());
        freezePose(dummy);
    }

    private static void syncEquipment(Entity corpse, LivingEntity dummy, boolean showEquipment, CompoundTag cosmetic) {
        NonNullList<ItemStack> equipment = showEquipment
                ? CorpseBinding.getCorpseEquipment(corpse)
                : NonNullList.create();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack desired = (showEquipment && slot.ordinal() < equipment.size())
                    ? equipment.get(slot.ordinal())
                    : ItemStack.EMPTY;
            if (showEquipment && desired.isEmpty() && cosmetic.contains(slot.getName())) {
                desired = ItemStack.of(cosmetic.getCompound(slot.getName()));
            }
            ItemStack current = dummy.getItemBySlot(slot);
            if (!ItemStack.matches(current, desired)) {
                dummy.setItemSlot(slot, desired.copy());
            }
        }
    }

    private static void freezePose(LivingEntity dummy) {
        dummy.yBodyRot = 0.0F;
        dummy.yBodyRotO = 0.0F;
        dummy.yHeadRot = 0.0F;
        dummy.yHeadRotO = 0.0F;
        dummy.setYRot(0.0F);
        dummy.yRotO = 0.0F;
        dummy.setXRot(0.0F);
        dummy.xRotO = 0.0F;
        dummy.hurtTime = 0;
        dummy.deathTime = 0;
        dummy.attackAnim = 0.0F;
        dummy.oAttackAnim = 0.0F;
        dummy.walkAnimation.setSpeed(0.0F);
        dummy.setShiftKeyDown(false);
        dummy.setSprinting(false);
    }
}
