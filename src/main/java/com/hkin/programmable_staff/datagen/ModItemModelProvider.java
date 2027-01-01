package com.hkin.programmable_staff.datagen;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModItemModelProvider extends ItemModelProvider {

    public ModItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, ProgrammableStaff.MODID, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        ModItems.registeredStaffs().forEach(this::entityStaffItem);
        basicItem(ModItems.SLOT_UPGRADE.get());
        basicItem(ModItems.MANA_BOTTLE.get());
        // Preserve hand-authored layers. A rune with just a same-name texture gets a flat model.
        ModItems.registeredRunes().forEach(rune -> {
            var id = BuiltInRegistries.ITEM.getKey(rune);
            if (!existingFileHelper.exists(id.withPrefix("item/"),
                    net.minecraft.server.packs.PackType.CLIENT_RESOURCES, ".json", "models")) {
                basicItem(rune);
            }
        });
    }

    private void entityStaffItem(Item item) {
        getBuilder(BuiltInRegistries.ITEM.getKey(item).getPath())
                .parent(new ModelFile.UncheckedModelFile("builtin/entity"))
                .transforms()
                .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                .rotation(90.0F, 0.0F, 0.0F)
                .translation(0.0F, -2.0F, 0.0F)
                .scale(1.0F, 1.0F, 1.0F)
                .end()
                .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                .rotation(90.0F, 0.0F, 0.0F)
                .translation(0.0F, -2.0F, 0.0F)
                .scale(1.0F, 1.0F, 1.0F)
                .end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                .rotation(0.0F, 0.0F, 0.0F)
                .translation(0.0F, 0.0F, 0.0F)
                .scale(1.0F, 1.0F, 1.0F)
                .end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                .rotation(0.0F, 0.0F, 0.0F)
                .translation(0.0F, 0.0F, 0.0F)
                .scale(1.0F, 1.0F, 1.0F)
                .end()
                .transform(net.minecraft.world.item.ItemDisplayContext.GROUND)
                .rotation(45.0F, 0.0F, 0.0F)
                .scale(0.5F, 0.5F, 0.5F)
                .end()
                .transform(net.minecraft.world.item.ItemDisplayContext.GUI)
                // The custom renderer draws a front-facing 2D thumbnail in GUI.
                // Any old 3D rotation here turns that quad nearly edge-on.
                .scale(1.0F, 1.0F, 1.0F)
                .end()
                .transform(net.minecraft.world.item.ItemDisplayContext.HEAD)
                .rotation(0.0F, 0.0F, 90.0F)
                .translation(0.0F, 8.0F, 0.0F)
                .end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIXED)
                .rotation(-90.0F, 45.0F, 90.0F)
                .translation(0.0F, 0.0F, -0.5F)
                .end();
    }

}
