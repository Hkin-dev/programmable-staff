package com.hkin.programmable_staff.event;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.*;
import java.util.*;

@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class StaffProgress {
    private StaffProgress() {}
    private static final String DROP="programmable_staff:natural_summon", TOOLS="programmable_staff:utility";
    private static final Map<String, ResourceLocation> IDS = new HashMap<>();
    public static final int[] MANA = {600,800,1200,2000,3600};
    public static final int[] POWERS = {100,1000,10000,100000,1000000};

    public static void give(Entity actor, String key) {
        if (!(actor instanceof ServerPlayer player)) return;
        var id = IDS.computeIfAbsent(key,k -> ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"staff/"+k));
        var entry = player.server.getAdvancements().get(id);
        if (entry != null && !player.getAdvancements().getOrStartProgress(entry).isDone())
            player.getAdvancements().award(entry, "found");
    }

    public static void series(Entity actor, String name, int[] thresholds, double value) {
        for (int i=0; i<thresholds.length && value>=thresholds[i]; i++) give(actor,name+"_"+(i+1));
    }

    @SubscribeEvent public static void craft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getCrafting().getItem() instanceof SpellRuneItem) give(event.getEntity(),"craft");
    }

    @SubscribeEvent public static void anvil(AnvilRepairEvent event) {
        var in=event.getLeft();
        var out=event.getOutput();
        if (in.getItem() instanceof StaffItem && out.is(in.getItem()) && out.getDamageValue()<in.getDamageValue())
            give(event.getEntity(),"repair");
    }

    public static void tool(Entity user, ItemStack staff, int bit) {
        if (!(user instanceof ServerPlayer)) return;
        int old=staff.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(TOOLS);
        if ((old & bit)==0) CustomData.update(DataComponents.CUSTOM_DATA,staff,t->t.putInt(TOOLS,old|bit));
        if ((old|bit)==31) give(user,"swiss");
    }

    public static void mined(Entity user, ItemStack staff, BlockState block, ToolRuneItem tool) {
        switch (tool.toolKind()) {
            case PICKAXE -> {
                if (block.is(BlockTags.MINEABLE_WITH_PICKAXE)) tool(user,staff,1);
                if (block.is(Tags.Blocks.ORES) && tool.isCorrectForDrops(block)) give(user,"mine");
            }
            case AXE -> { if (block.is(BlockTags.LOGS)) tool(user,staff,2); }
            case SHOVEL -> { if (block.is(BlockTags.MINEABLE_WITH_SHOVEL)) tool(user,staff,4); }
            default -> {}
        }
    }

    public static void teleport(Entity actor, Vec3 origin) {
        double distance=origin.distanceToSqr(actor.position());
        if (distance>=10000) give(actor,"blink");
        if (distance>=1000000) give(actor,"jump");
        if (distance>=100000000) give(actor,"warp");
    }

    public static void natural(ItemEntity drop) { drop.getPersistentData().putBoolean(DROP,true); }
    public static void pickup(Entity player,ItemEntity item) {
        if (item.getPersistentData().getBoolean(DROP)) {
            item.getPersistentData().remove(DROP);
            give(player,"lucky");
        }
    }
    @SubscribeEvent public static void picked(ItemEntityPickupEvent.Post event) {
        pickup(event.getPlayer(),event.getItemEntity());
    }
}
