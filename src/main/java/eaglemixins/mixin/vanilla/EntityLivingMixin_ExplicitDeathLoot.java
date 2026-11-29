package eaglemixins.mixin.vanilla;

import eaglemixins.handlers.util.ExplicitDeathLoot;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

@Mixin(EntityLiving.class)
public abstract class EntityLivingMixin_ExplicitDeathLoot implements ExplicitDeathLoot {
    @Shadow private ResourceLocation deathLootTable;
    @Unique private boolean eaglemixins$rolledExplicitDeathLoot;
    @Unique private int eaglemixins$dropsBeforeLoot;
    @Unique @Nullable private List<EntityItem> eaglemixins$explicitDeathLootDrops;

    // Vanilla clears deathLootTable while rolling it, before LivingDropsEvent fires, so remember it here
    @Inject(method = "dropLoot", at = @At("HEAD"))
    private void eaglemixins$captureExplicitDeathLoot(CallbackInfo ci) {
        eaglemixins$rolledExplicitDeathLoot = deathLootTable != null;
        eaglemixins$dropsBeforeLoot = ((EntityLiving) (Object) this).capturedDrops.size();
        eaglemixins$explicitDeathLootDrops = null;
    }

    // The loot table items are dropped right before dropEquipment, everything after that (equipment, other mods) isn't from the table
    @Inject(method = "dropLoot", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLiving;dropEquipment(ZI)V"))
    private void eaglemixins$captureExplicitDeathLootDrops(CallbackInfo ci) {
        if (!eaglemixins$rolledExplicitDeathLoot) return;
        List<EntityItem> captured = ((EntityLiving) (Object) this).capturedDrops;
        int from = Math.min(eaglemixins$dropsBeforeLoot, captured.size());
        eaglemixins$explicitDeathLootDrops = new ArrayList<>(captured.subList(from, captured.size()));
    }

    @Override
    public boolean eaglemixins$hasExplicitDeathLoot() {
        return eaglemixins$rolledExplicitDeathLoot || deathLootTable != null;
    }

    @Override
    @Nullable
    public List<EntityItem> eaglemixins$getExplicitDeathLootDrops() {
        return eaglemixins$explicitDeathLootDrops;
    }
}
