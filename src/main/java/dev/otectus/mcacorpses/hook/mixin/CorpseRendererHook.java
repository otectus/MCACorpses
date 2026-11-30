package dev.otectus.mcacorpses.hook.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.otectus.mcacorpses.client.McaCorpseClientRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks into Corpse mod's {@code CorpseRenderer#render} to draw MCA villager corpses using the
 * deceased villager's exact MCA model and appearance.
 */
@Pseudo
@Mixin(targets = "de.maxhenkel.corpse.entities.CorpseRenderer", remap = false)
public abstract class CorpseRendererHook extends EntityRenderer<Entity> {

    protected CorpseRendererHook(EntityRendererProvider.Context context) {
        super(context);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void mcacorpses$renderMcaCorpse(
            @Coerce Entity corpse,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci) {
        if (McaCorpseClientRenderer.renderIfMcaCorpse(corpse, entityYaw, poseStack, bufferSource, packedLight)) {
            super.render(corpse, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
            ci.cancel();
        }
    }
}
