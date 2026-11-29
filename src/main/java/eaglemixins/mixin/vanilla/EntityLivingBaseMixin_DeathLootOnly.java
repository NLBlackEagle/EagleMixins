package eaglemixins.mixin.vanilla;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eaglemixins.handlers.AbyssalRiftHandler;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;

/**
 * Filters the drops after every LivingDropsEvent handler ran, right before they're spawned.
 * Filtering inside a LivingDropsEvent handler isn't enough: handlers that run after it can still add drops.
 */
@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseMixin_DeathLootOnly {

    @WrapOperation(
            method = "onDeath",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/ForgeHooks;onLivingDrops(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/util/DamageSource;Ljava/util/ArrayList;IZ)Z", remap = false)
    )
    private boolean eaglemixins$onlyDeathLootTableDrops(EntityLivingBase entity, DamageSource source, ArrayList<EntityItem> drops, int lootingLevel, boolean recentlyHit, Operation<Boolean> original) {
        boolean canceled = original.call(entity, source, drops, lootingLevel, recentlyHit);
        if (!canceled) AbyssalRiftHandler.enforceDeathLootTableOnly(entity, drops);
        return canceled;
    }
}
