package eaglemixins.mixin.itemphysic;

import com.creativemd.itemphysic.physics.ClientPhysic;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.lang.reflect.Method;

/**
 * ItemPhysic calls Render.getTeamColor(Entity) reflectively as getTeamColor.invoke(entity) with no arguments,
 * so every glowing dropped item throws and logs a stack trace each frame. Call it on the renderer with the entity.
 */
@Mixin(value = ClientPhysic.class, remap = false)
public abstract class ClientPhysicMixin_TeamColor {

    @WrapOperation(
            method = "doRender",
            at = @At(value = "INVOKE", target = "Ljava/lang/reflect/Method;invoke(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;")
    )
    private static Object eaglemixins$fixTeamColorInvoke(Method method, Object target, Object[] args, Operation<Object> original,
                                                         @Local(argsOnly = true) RenderEntityItem renderer,
                                                         @Local(argsOnly = true) Entity entity) {
        return original.call(method, renderer, new Object[]{entity});
    }
}
