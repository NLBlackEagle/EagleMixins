package eaglemixins.compat;

import fermiumbooter.FermiumRegistryAPI;
import net.minecraft.item.ItemStack;
import srpmixins.capability.adaptation.CapabilityAdaptationHandler;
import srpmixins.capability.adaptation.ICapabilityAdaptation;
import srpmixins.config.ConfigHandler;

public class SRPMixinsUtil {

    // SRPMixins 2.10.x keeps adaptations in a capability, 2.11+ in the armor's own nbt
    private static final boolean HAS_ADAPTATION_CAPABILITY = FermiumRegistryAPI.isModVersionInRange("srpmixins", "[2.10,2.11)");

    public static void copyAdaptations(ItemStack from, ItemStack to) {
        if (HAS_ADAPTATION_CAPABILITY) AdaptationCapability.copy(from, to);
    }

    // Separate class so that the SRPMixins classes are only loaded if they exist
    private static class AdaptationCapability {
        private static void copy(ItemStack from, ItemStack to) {
            if (!ConfigHandler.tweaks.adaptation.overhaulAdaptation) return;
            ICapabilityAdaptation adaCap = from.getCapability(CapabilityAdaptationHandler.CAP_ADAPTATION, null);
            ICapabilityAdaptation adaCapNew = to.getCapability(CapabilityAdaptationHandler.CAP_ADAPTATION, null);
            if (adaCap != null && adaCapNew != null) adaCapNew.copyAdaptationsFrom(adaCap);
        }
    }
}
