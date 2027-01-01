package com.hkin.programmable_staff.alchemy;

import com.hkin.programmable_staff.content.ExplorationLoot;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.List;

public final class OpusLoot extends LootModifier {
    private static final MapCodec<OpusLoot> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, OpusLoot::new));
    static void bootstrap() { ExplorationLoot.TYPES.register("opus", () -> CODEC); }
    private OpusLoot(LootItemCondition[] conditions) { super(conditions); }
    @Override public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }

    public static int fragment(ResourceLocation table, RandomSource random) {
        if (!table.getNamespace().equals("minecraft")) return 0;
        int[] group = switch (table.getPath()) {
            case "archaeology/trail_ruins_common", "archaeology/trail_ruins_rare" -> new int[]{1,3,11,13};
            case "archaeology/desert_pyramid" -> new int[]{2,4,8};
            case "archaeology/desert_well" -> new int[]{6,10};
            case "archaeology/ocean_ruin_cold" -> new int[]{5,9};
            case "archaeology/ocean_ruin_warm" -> new int[]{7,12};
            default -> null;
        };
        return group != null && random.nextInt(8) == 0 ? group[random.nextInt(group.length)] : 0;
    }

    private static final List<String> CHESTS = List.of("chests/abandoned_mineshaft","chests/stronghold_library",
            "chests/nether_bridge","chests/end_city_treasure","chests/woodland_mansion");
    private static final String KEY = "book.programmable_staff.alchemist_note.";
    private static final List<String> TITLES = List.of("裂隙之下","盈月","八与一","原点","真名");

    public static ItemStack note(int n) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.ITEM_NAME, Component.translatable(KEY + n + ".title"));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("残页：" + TITLES.get(n - 1)), "佚名", 0,
                List.of(Filterable.passThrough(Component.translatable(KEY + n + ".page.1"))), true));
        return book;
    }

    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        var key = context.getQueriedLootTableId();
        if (key != null && key.getNamespace().equals("minecraft")) {
            int i = CHESTS.indexOf(key.getPath());
            if (i >= 0 && context.getRandom().nextInt(5) == 0) loot.add(note(i + 1));
        }
        return loot;
    }
}
