package dev.otectus.mcacorpses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.hook.Hooks;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Renders an MCA {@code CorpseEntity} using the deceased villager's detached MCA entity view
 * (including MCA genetics/skin/hair/clothes/age and Townstead visual layers) in Corpse's lying-flat pose.
 */
public final class McaCorpseClientRenderer {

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
        LivingEntity dummy = ClientCorpseRegistry.getOrCreateView(corpse);
        if (dummy == null) {
            return false;
        }

        CorpseBinding.CorpseConfigSnapshot cfg = CorpseBinding.serverConfig();
        boolean showEquipment = cfg.renderEquipment()
                && ConfigAccess.bool(McaCorpsesConfig.CLIENT.renderCorpseEquipment, true);
        syncEquipment(corpse, dummy, showEquipment);
        freezePose(dummy);

        poseStack.pushPose();
        try {
            poseStack.mulPose(Axis.YP.rotationDegrees(-corpse.getYRot()));
            if (cfg.spawnOnFace()) {
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.translate(0.0D, -1.0D, -0.125625D);
            } else {
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                poseStack.translate(0.0D, -1.0D, 0.125625D);
            }

            EntityRenderer<? super LivingEntity> renderer =
                    Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummy);
            renderer.render(dummy, entityYaw, 1.0F, poseStack, bufferSource, packedLight);
            return true;
        } catch (Throwable t) {
            ClientCorpseRegistry.markFailedType(corpse, t);
            return false;
        } finally {
            poseStack.popPose();
        }
    }

    private static void syncEquipment(Entity corpse, LivingEntity dummy, boolean showEquipment) {
        NonNullList<ItemStack> equipment = showEquipment
                ? CorpseBinding.getCorpseEquipment(corpse)
                : NonNullList.create();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack desired = (showEquipment && slot.ordinal() < equipment.size())
                    ? equipment.get(slot.ordinal())
                    : ItemStack.EMPTY;
            if (desired == null) {
                desired = ItemStack.EMPTY;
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
