package com.hkin.programmable_staff.content;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.Exploration;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.item.RuneItem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.*;

public final class ExplorationLoot extends LootModifier {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ProgrammableStaff.MODID);
    private static final MapCodec<ExplorationLoot> CODEC = RecordCodecBuilder.mapCodec(i ->
            codecStart(i).and(Codec.floatRange(0, 1).fieldOf("chance").forGetter((ExplorationLoot m) -> m.chance))
                    .apply(i, ExplorationLoot::new));
    static { TYPES.register("exploration", () -> CODEC); }

    private final float chance;
    private ExplorationLoot(LootItemCondition[] conditions, float chance) {
        super(conditions);
        this.chance = chance;
    }

    @Override public MapCodec<ExplorationLoot> codec() { return CODEC; }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        var pool = Pools.BY_TABLE.get(context.getQueriedLootTableId());
        if (pool != null && context.getRandom().nextFloat() < chance) {
            var random = context.getRandom();
            loot.add(pool.get(random.nextInt(pool.size())).roll(random));
        }
        return loot;
    }

    // Resolve rune items after registry freeze. Multiple chests can share a design.
    private static final class Pools {
        static final Map<ResourceLocation, List<Design>> BY_TABLE = load();

        static Map<ResourceLocation, List<Design>> load() {
            var result = new HashMap<ResourceLocation, List<Design>>();
            var ids = new HashSet<String>();
            for (var row : Definition.entries("exploration")) {
                String id = row.text("id");
                int anchor = row.integer("signature");
                var runes = row.strings("runes").stream().map(key -> {
                    var rune = ModItems.getRuneId(ModItems.ref("rune_" + key).get());
                    if (rune == null || !RuneItem.find(rune).available()) throw row.error("Unavailable rune: " + key);
                    return rune;
                }).toList();
                var sources = row.strings("sources");
                row.finish();
                if (!ids.add(id) || runes.size() != 3 || anchor < 0 || anchor >= 3 || sources.isEmpty())
                    throw row.error("Invalid exploration staff " + id);
                var design = new Design(id, anchor, runes);
                for (String name : sources)
                    result.computeIfAbsent(ResourceLocation.parse(name), k -> new ArrayList<>()).add(design);
            }
            result.replaceAll((key, value) -> List.copyOf(value));
            return Map.copyOf(result);
        }
    }

    public static Map<ResourceLocation, List<Design>> pools() { return Pools.BY_TABLE; }

    public record Design(String id, int signature, List<ResourceLocation> runes) {
        public ItemStack roll(RandomSource random) {
            var stack = new ItemStack(ModItems.ref("master_staff").get());
            int count = 1 + random.nextInt(3);
            int capacity = ((StaffItem) stack.getItem()).stats().slots() + count;
            // Uniform subset of the final physical grid, including both ends.
            int mask = 0;
            while (Integer.bitCount(mask) < count) mask |= 1 << random.nextInt(capacity);
            // Preserve thematic order without moving the selected slots.
            int chosen = 1 << signature;
            if (count == 2) chosen |= 1 << ((signature + 1 + random.nextInt(2)) % 3);
            if (count == 3) chosen = 7;
            var slots = new ArrayList<ResourceLocation>(Collections.nCopies(capacity, StaffData.EMPTY_SLOT));
            for (int bits = mask; bits != 0; bits &= bits - 1) {
                slots.set(Integer.numberOfTrailingZeros(bits), runes.get(Integer.numberOfTrailingZeros(chosen)));
                chosen &= chosen - 1;
            }
            stack.set(DataComponents.ITEM_NAME, Component.translatable("exploration.programmable_staff." + id));
            stack.set(ModDataComponents.EXPLORATION.get(),
                    new Exploration(mask, (random.nextInt(9) - 4) * 20, random.nextInt(5) - 2,
                            1 + random.nextInt(StaffCatalog.appearanceCount())));
            stack.set(ModDataComponents.STAFF_DATA.get(), new StaffData(-1, 0, 0, 0, List.copyOf(slots)));
            return stack;
        }
    }
}
