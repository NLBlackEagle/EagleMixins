package eaglemixins.handlers;

import com.dhanantry.scapeandrunparasites.entity.ai.misc.EntityParasiteBase;
import com.lothrazar.playerbosses.EntityPlayerBoss;
import eaglemixins.config.ForgeConfigHandler;
import eaglemixins.handlers.util.ExplicitDeathLoot;
import eaglemixins.util.Ref;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static eaglemixins.handlers.util.AbyssalRiftSpawn.isAbyssalRiftSpawn;

public class AbyssalRiftHandler {
    private static final UUID atkUUID = UUID.fromString("b1880265-48be-4681-84b2-bf99bc3e16e1");
    private static final UUID hpUUID = UUID.fromString("0629ce1b-fdcf-4432-a9c0-1f51c588c615");
    private static final UUID armorUUID = UUID.fromString("34407975-a8dc-479c-8dcc-70cc914418dc");
    private static final AttributeModifier dmgMod = new AttributeModifier(atkUUID,"AbyssalDmg", ForgeConfigHandler.abyssal.abyssalDmgModifier-1,1);
    private static final AttributeModifier hpMod = new AttributeModifier(hpUUID,"AbyssalHP", ForgeConfigHandler.abyssal.abyssalHPModifier-1,1);
    private static final AttributeModifier armorMod = new AttributeModifier(armorUUID,"AbyssalArmor", ForgeConfigHandler.abyssal.abyssalArmorModifier-1,1);
    /** Final death drops about to be spawned by vanilla, see onDeathItemJoinWorld. Weak so nothing leaks if a spawn fails. */
    private static final Set<EntityItem> ALLOWED_DEATH_DROPS = Collections.newSetFromMap(new WeakHashMap<>());

    // Give paras in abyssal rift different stats
    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinWorldEvent event){
        if(!(event.getEntity() instanceof EntityParasiteBase)) return;
        EntityParasiteBase parasite = (EntityParasiteBase) event.getEntity();
        if(parasite.world.isRemote) return;
        if(Ref.entityIsInAbyssalRift(parasite)) {
            if(!parasite.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).hasModifier(dmgMod))
                parasite.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).applyModifier(dmgMod);
            if(!parasite.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).hasModifier(hpMod))
                parasite.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).applyModifier(hpMod);
            if(!parasite.getEntityAttribute(SharedMonsterAttributes.ARMOR).hasModifier(armorMod))
                parasite.getEntityAttribute(SharedMonsterAttributes.ARMOR).applyModifier(armorMod);
        }
    }

    /**
     * Some mobs spawn items straight into the world while dying (in their own onDeath or a LivingDeathEvent handler),
     * never going through the drop list. In Abyssal Rift those are removed: an item that appears next to a dying mob
     * the DeathLootTable rule applies to, and that isn't one of the drops enforceDeathLootTableOnly let through.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeathItemJoinWorld(EntityJoinWorldEvent event) {
        if (!(event.getEntity() instanceof EntityItem)) return;
        if (event.getWorld().isRemote || event.getWorld().provider.getDimension() != 0) return;
        EntityItem item = (EntityItem) event.getEntity();
        if (ALLOWED_DEATH_DROPS.remove(item)) return;
        if (!ForgeConfigHandler.abyssal.onlyDeathLootTableDrops) return;
        if (item.getThrower() != null) return; //Thrown by a player
        if (!Ref.entityIsInAbyssalRift(item)) return;

        AxisAlignedBB around = new AxisAlignedBB(item.posX, item.posY, item.posZ, item.posX, item.posY, item.posZ).grow(3);
        List<EntityLiving> dying = event.getWorld().getEntitiesWithinAABB(EntityLiving.class, around,
                mob -> mob != null && mob.getHealth() <= 0 && isDeathLootRestricted(mob));
        if (!dying.isEmpty()) event.setCanceled(true);
    }

    private static boolean isDeathLootRestricted(EntityLiving mob) {
        if (!(mob instanceof ExplicitDeathLoot)) return false; //"Track Death Loot Table" off: the drops are never whitelisted
        if (mob instanceof EntityPlayerBoss && isAbyssalRiftSpawn(mob)) return true;
        return !ForgeConfigHandler.abyssal.isAlwaysDropping(EntityList.getKey(mob));
    }

    // Cancel Shivaxi Playerboss drops and Enchanted Books with a chance
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getDrops().isEmpty()) return;
        EntityLivingBase entity = event.getEntityLiving();
        if (entity.dimension != 0) return;

        if (entity instanceof EntityPlayerBoss && isAbyssalRiftSpawn(entity)) {
            event.setCanceled(true);
            return;
        }

        //Only in Abyssal Rift
        if (!Ref.entityIsInAbyssalRift(entity)) return;

        //Only mobs with a DeathLootTable (or on the always-drop list) drop anything, and only what that table rolled
        if (ForgeConfigHandler.abyssal.onlyDeathLootTableDrops && !(entity instanceof EntityPlayer)
                && !ForgeConfigHandler.abyssal.isAlwaysDropping(EntityList.getKey(entity))) {
            if (!hasDeathLootTable(entity)) {
                event.setCanceled(true);
                return;
            }
            //Drops that aren't from the DeathLootTable are removed in enforceDeathLootTableOnly, after every handler ran
        }

        //Not for Infernal Mobs
        if (entity.getEntityData().hasKey("InfernalMobsMod")) return;

        //Reduce enchanted book drops
        List<EntityItem> itemsToRemove = new ArrayList<>();
        for (EntityItem drop : event.getDrops())
            if (drop.getItem().getItem().equals(Items.ENCHANTED_BOOK))
                if (entity.getRNG().nextFloat() < ForgeConfigHandler.abyssal.chanceEnchants)
                    itemsToRemove.add(drop);
        event.getDrops().removeAll(itemsToRemove);
    }

    /**
     * DeathLootTable (set by spawners, structures, /summon) is cleared by vanilla in dropLoot, before LivingDropsEvent,
     * so EntityLivingMixin_ExplicitDeathLoot remembers it. With "Track Death Loot Table" off there's no way to tell,
     * so every mob counts as having one: the option then does nothing instead of wiping every drop.
     */
    private static boolean hasDeathLootTable(EntityLivingBase entity) {
        if (!(entity instanceof EntityLiving)) return false;
        if (!(entity instanceof ExplicitDeathLoot)) return true;
        return ((ExplicitDeathLoot) entity).eaglemixins$hasExplicitDeathLoot();
    }

    /**
     * Called by EntityLivingBaseMixin_DeathLootOnly with the final drops, after every LivingDropsEvent handler ran.
     * In Abyssal Rift, removes every drop that wasn't rolled from the mob's DeathLootTable: equipment, and items other
     * mods added. If the table was never rolled (a mob that overrides dropLoot), nothing from it dropped, so nothing is kept.
     */
    public static void enforceDeathLootTableOnly(EntityLivingBase entity, List<EntityItem> drops) {
        filterDeathLootTableOnly(entity, drops);
        ALLOWED_DEATH_DROPS.addAll(drops); //Vanilla spawns these next, don't let onDeathItemJoinWorld remove them
    }

    private static void filterDeathLootTableOnly(EntityLivingBase entity, List<EntityItem> drops) {
        if (!ForgeConfigHandler.abyssal.onlyDeathLootTableDrops) return;
        if (drops.isEmpty() || entity.dimension != 0) return;
        if (!(entity instanceof ExplicitDeathLoot)) return; //Players and other non-EntityLiving, see hasDeathLootTable
        if (!Ref.entityIsInAbyssalRift(entity)) return;
        if (ForgeConfigHandler.abyssal.isAlwaysDropping(EntityList.getKey(entity))) return;

        List<EntityItem> lootTableDrops = ((ExplicitDeathLoot) entity).eaglemixins$getExplicitDeathLootDrops();
        if (lootTableDrops == null) {
            drops.clear();
            return;
        }
        Set<EntityItem> keep = Collections.newSetFromMap(new IdentityHashMap<>());
        keep.addAll(lootTableDrops);
        drops.removeIf(drop -> !keep.contains(drop));
    }
}
