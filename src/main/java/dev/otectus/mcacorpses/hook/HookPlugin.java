package dev.otectus.mcacorpses.hook;

import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mixin config plugin for MCA: Corpses' optional hooks.
 * Skips absent optional-mod targets cleanly and verifies injected call sites in {@link Hooks}.
 */
public final class HookPlugin implements IMixinConfigPlugin {

    private static final Map<String, String> OWNERS = Map.of(
            "CorpseRendererHook", "corpse",
            "CorpseTransferHook", "corpse",
            "McaHeadstoneHook", "mca",
            "RecruitsCorpseHook", "recruits");

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String owner = OWNERS.get(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1));
        return owner == null || applies(present(owner, targetClassName));
    }

    static boolean applies(Boolean present) {
        return present == null || present;
    }

    static Boolean present(String ownerModId, String targetClassName) {
        try {
            LoadingModList mods = LoadingModList.get();
            if (mods == null) {
                return null;
            }
            ModFileInfo file = mods.getModFileById(ownerModId);
            if (file == null) {
                return Boolean.FALSE;
            }
            return Files.exists(file.getFile().findResource(targetClassName.replace('.', '/') + ".class"));
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        for (Map.Entry<String, Integer> found : countHandlers(targetClass).entrySet()) {
            Hooks.recordInjections(found.getKey(), targetClassName, found.getValue());
        }
    }

    static Map<String, Integer> countHandlers(ClassNode targetClass) {
        Map<String, Integer> counts = new HashMap<>();
        if (targetClass == null || targetClass.methods == null) {
            return counts;
        }
        for (MethodNode method : targetClass.methods) {
            if (method.instructions == null) {
                continue;
            }
            for (AbstractInsnNode instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && call.owner.equals(targetClass.name)) {
                    for (String handler : Hooks.HANDLERS.keySet()) {
                        if (call.name.contains(handler)) {
                            counts.merge(handler, 1, Integer::sum);
                        }
                    }
                }
            }
        }
        return counts;
    }
}
