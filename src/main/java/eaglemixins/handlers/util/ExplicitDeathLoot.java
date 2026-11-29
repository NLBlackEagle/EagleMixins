package eaglemixins.handlers.util;

import net.minecraft.entity.item.EntityItem;

import javax.annotation.Nullable;
import java.util.List;

public interface ExplicitDeathLoot {
    boolean eaglemixins$hasExplicitDeathLoot();

    /**
     * The drops rolled from the mob's DeathLootTable on death, or null if it didn't roll one
     * (no DeathLootTable, or it hasn't died yet).
     */
    @Nullable
    List<EntityItem> eaglemixins$getExplicitDeathLootDrops();
}
