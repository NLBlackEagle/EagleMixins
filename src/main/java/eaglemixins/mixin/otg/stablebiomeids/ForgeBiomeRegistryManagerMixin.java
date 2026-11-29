package eaglemixins.mixin.otg.stablebiomeids;

import com.google.common.collect.BiMap;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pg85.otg.forge.biomes.ForgeBiomeRegistryManager;
import eaglemixins.EagleMixins;
import eaglemixins.util.OTGReservedBiomeIds;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.util.BitSet;

/**
 * Keeps OTG biomes on the saved id stored in biomeids.txt.
 * <p>
 * 1. A brand-new OTG biome picks its id with {@code availabilityMap.nextClearBit(0)}: the lowest id not registered
 * right now. Ids of biomes in other (not yet loaded) dimensions or of removed biomes look free at that moment, so the
 * new biome would steal them. The search here also skips every id recorded in biomeids.txt.
 * <p>
 * 2. OTG registers its biomes only when the world loads, long after every other mod. A mod update that adds biomes
 * (e.g. SRPMixins 2.10 adding its Source biomes) can therefore end up on an id an OTG biome already uses in the save.
 * OTG then moves its own biome to a new id, and every generated chunk storing the old id shows the other mod's biome.
 * Here the other mod's biome is moved instead: it's new to this world, so no chunk refers to it yet.
 */
@Mixin(ForgeBiomeRegistryManager.class)
public abstract class ForgeBiomeRegistryManagerMixin {

    @Unique private static final String OTG_NAMESPACE = "openterraingenerator";
    @Unique private static Field eaglemixins$idsField;

    @Shadow(remap = false) public abstract BitSet getBiomeRegistryAvailabiltyMap();

    @Inject(
            method = "registerForgeBiomeWithId(ILnet/minecraft/util/ResourceLocation;Lnet/minecraft/world/biome/Biome;)I",
            at = @At("HEAD"),
            remap = false
    )
    private void eaglemixins_reclaimSavedId(int id, ResourceLocation registryKey, Biome biome, CallbackInfoReturnable<Integer> cir) {
        if (id < 0) return;
        if (!(ForgeRegistries.BIOMES instanceof ForgeRegistry)) return;
        ForgeRegistry<Biome> registry = (ForgeRegistry<Biome>) ForgeRegistries.BIOMES;

        Biome occupant = registry.getValue(id);
        if (occupant == null || occupant == biome) return;
        ResourceLocation occupantKey = occupant.getRegistryName();
        // Two OTG biomes on one id is a different problem, keep OTG's own handling for it
        if (occupantKey == null || OTG_NAMESPACE.equals(occupantKey.getNamespace())) return;

        BitSet availability = getBiomeRegistryAvailabiltyMap();
        BiMap<Integer, Biome> ids = eaglemixins$getIds(registry);
        if (availability == null || ids == null) return;

        int newId = eaglemixins$nextUnreservedId(availability, 0);
        if (newId < 0) {
            EagleMixins.LOGGER.warn("Saved biome id {} of {} is taken by {}, but there is no free id to move {} to. OTG will move {} instead", id, registryKey, occupantKey, occupantKey, registryKey);
            return;
        }

        ids.remove(id);
        ids.put(newId, occupant);
        availability.set(newId);
        availability.set(id); // stays taken, OTG puts its biome here next
        EagleMixins.LOGGER.warn("Saved biome id {} belongs to {} in this world (biomeids.txt) but was taken by {}. Moved {} to id {}", id, registryKey, occupantKey, occupantKey, newId);
    }

    @WrapOperation(
            method = "registerForgeBiomeWithId(ILnet/minecraft/util/ResourceLocation;Lnet/minecraft/world/biome/Biome;)I",
            at = @At(value = "INVOKE", target = "Ljava/util/BitSet;nextClearBit(I)I"),
            remap = false
    )
    private int eaglemixins_skipReservedSavedIds(BitSet availability, int fromIndex, Operation<Integer> original, int requestedId, ResourceLocation registryKey) {
        int vanillaPick = original.call(availability, fromIndex);
        int id = eaglemixins$nextUnreservedId(availability, fromIndex);

        if (id < 0) {
            EagleMixins.LOGGER.warn("No unreserved biome id left for {}, falling back to OTG's pick {} (it may overlap an id stored in biomeids.txt)", registryKey, vanillaPick);
            return vanillaPick;
        }
        if (id != vanillaPick) {
            EagleMixins.LOGGER.info("Assigned saved biome id {} to new biome {} (skipped ids reserved in biomeids.txt)", id, registryKey);
        }
        return id;
    }

    /** Lowest id that is neither registered nor recorded in biomeids.txt, or -1 if there is none. */
    @Unique
    private static int eaglemixins$nextUnreservedId(BitSet availability, int fromIndex) {
        int limit = ForgeBiomeRegistryManager.JEID ? Integer.MAX_VALUE : 256;
        int id = availability.nextClearBit(fromIndex);
        while (id >= 0 && id < limit && OTGReservedBiomeIds.isReserved(id)) {
            id = availability.nextClearBit(id + 1);
        }
        return id >= 0 && id < limit ? id : -1;
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static BiMap<Integer, Biome> eaglemixins$getIds(ForgeRegistry<Biome> registry) {
        try {
            if (eaglemixins$idsField == null) {
                Field field = ForgeRegistry.class.getDeclaredField("ids");
                field.setAccessible(true);
                eaglemixins$idsField = field;
            }
            return (BiMap<Integer, Biome>) eaglemixins$idsField.get(registry);
        } catch (ReflectiveOperationException e) {
            EagleMixins.LOGGER.error("Could not access the Forge biome registry ids", e);
            return null;
        }
    }
}
