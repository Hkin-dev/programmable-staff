package com.hkin.programmable_staff.event;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

/** Vanilla lays out even hidden subtrees, in iteration order. Keep the
 * branches in stable rows, independent of discovery. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class StaffPage {
    private StaffPage() {}

    @SubscribeEvent
    public static void sync(OnDatapackSyncEvent event) {
        var manager = event.getPlayerList().getServer().getAdvancements();
        layout(manager);
    }

    public static void layout(ServerAdvancementManager manager) {
        row(manager, "staff", 0, 1.5f, "root", "apprentice");
        row(manager, "staff", 2, 0, "expand", "repair", "bound");
        row(manager, "staff", 2, 1, "sorcerer", "expert", "master", "mana_1", "mana_2", "mana_3", "mana_4", "mana_5");
        row(manager, "staff", 2, 2, "blank", "craft", "lucky", "summon");
        row(manager, "staff", 2, 3, "tide", "install", "cast", "modify", "dual", "replay", "digit");
        row(manager, "staff", 5, 4, "collision", "timer", "periodic");
        row(manager, "staff", 5, 5, "expire", "nested", "gate", "flowers", "nova", "time");
        row(manager, "staff", 5, 6, "lock", "bounce", "wall", "orbit");
        row(manager, "staff", 5, 7, "tenfold", "focus");
        row(manager, "staff", 5, 8, "mine", "farm", "swiss");
        row(manager, "staff", 5, 9, "collect", "heal");
        row(manager, "staff", 5, 10, "blink", "jump", "warp");
        row(manager, "staff", 5, 11, "combat", "sniper", "wither");
        row(manager, "staff", 7, 12, "missile");
        row(manager, "staff", 6, 13, "pierce", "crowd");
        row(manager, "staff", 6, 14, "strike_1", "strike_2", "strike_3", "strike_4", "strike_5");
        row(manager, "staff", 6, 15, "firepower_1", "firepower_2", "firepower_3", "firepower_4", "firepower_5");
        row(manager, "staff", 6, 16, "defense", "return_blood", "last_heart");
        row(manager, "staff", 6, 17, "dragon", "self_kill");
        row(manager, "staff", 5, 18, "overspend");

        row(manager, "opus", 1, 1, "chaos", "nigredo", "albedo", "citrinitas", "rubedo", "socket", "true_name");
        row(manager, "opus", 2, 0, "tablets");
        row(manager, "opus", 2, 2, "notes");

        row(manager, "sun", 1, 3, "seed", "stone", "ignition", "sacrifice", "child", "air");
        row(manager, "sun", 6, 4, "earth");
        row(manager, "sun", 6, 5, "fire", "warmth", "ten");
        row(manager, "sun", 6, 6, "sun", "zenith", "crown", "collision", "nova", "survive");
        row(manager, "sun", 6, 7, "water", "walk", "descent");
        row(manager, "sun", 6, 8, "corrupt");
        row(manager, "sun", 6, 9, "dark", "inferno", "ascent");
    }

    private static void row(ServerAdvancementManager manager, String branch, int x, float y, String... ids) {
        // Vanilla only scrolls towards positive widget coordinates. Reserve the
        // eleven columns west of the root for the longest solar branch.
        int direction = branch.equals("staff") ? 1 : -1;
        for (String id : ids) {
            var entry = manager.get(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, branch + "/" + id));
            // Data packs can remove an entry or give it a different parent.
            if (entry != null && entry.value().display().isPresent()) {
                var node = manager.tree().get(entry);
                if (node != null && node.root().holder().id().equals(ROOT))
                    entry.value().display().get().setLocation((11 + direction * x) * 1.18f, y);
            }
            x++;
        }
    }

    public static final ResourceLocation ROOT = ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "staff/root");
}
