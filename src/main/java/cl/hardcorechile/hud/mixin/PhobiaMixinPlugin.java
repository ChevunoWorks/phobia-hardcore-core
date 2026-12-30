package cl.hardcorechile.hud.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Ensures optional third-party mod mixins only apply when their target mod is present,
 * keeping Phobia Hardcore Core 100% crash-free and warning-free both in the modpack and standalone.
 */
public class PhobiaMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        FabricLoader loader = FabricLoader.getInstance();
        if (mixinClassName.contains("CosmicHorror")) {
            return loader.isModLoaded("cosmichorror") || loader.isModLoaded("korkumodu");
        }
        if (mixinClassName.contains("Sanity")) {
            return loader.isModLoaded("sanity_renewed");
        }
        if (mixinClassName.contains("HardcoreRevival")) {
            return loader.isModLoaded("hardcorerevival");
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
