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
        apprenticeStaffItem(ModItems.APPRENTICE_STAFF.get());
        materialStaffItem(ModItems.SORCERER_STAFF.get());
        materialStaffItem(ModItems.EXPERT_STAFF.get());
        materialStaffItem(ModItems.MASTER_STAFF.get());
        for (var numberedStaff : ModItems.NUMBERED_STAFFS) {
            materialStaffItem(numberedStaff.get());
        }
        entityStaffItem(ModItems.GALE_STAFF.get());
        entityStaffItem(ModItems.WEAVER_STAFF.get());
        entityStaffItem(ModItems.SIEGE_STAFF.get());
        entityStaffItem(ModItems.CONDUIT_STAFF.get());
        entityStaffItem(ModItems.CHAOS_STAFF.get());
        entityStaffItem(ModItems.TEST_STAFF.get());

        basicItem(ModItems.SLOT_UPGRADE.get());
        basicItem(ModItems.SPELL_RUNE.get());
        basicItem(ModItems.RUNE_SPARK_COLLISION.get());
        basicItem(ModItems.RUNE_SPARK_TIMER.get());
        basicItem(ModItems.RUNE_SPARK_EXPIRE.get());
        basicItem(ModItems.RUNE_FIREBALL.get());
        basicItem(ModItems.RUNE_FIREBALL_COLLISION.get());
        basicItem(ModItems.RUNE_FIREBALL_TIMER.get());
        basicItem(ModItems.RUNE_FIREBALL_EXPIRE.get());
        basicItem(ModItems.RUNE_ARROW.get());
        basicItem(ModItems.RUNE_ARROW_COLLISION.get());
        basicItem(ModItems.RUNE_ARROW_TIMER.get());
        basicItem(ModItems.RUNE_ARROW_EXPIRE.get());
        basicItem(ModItems.RUNE_TNT.get());
        basicItem(ModItems.RUNE_TNT_COLLISION.get());
        basicItem(ModItems.RUNE_TNT_TIMER.get());
        basicItem(ModItems.RUNE_TNT_EXPIRE.get());
        basicItem(ModItems.RUNE_MAGIC_ARROW.get());
        basicItem(ModItems.RUNE_MAGIC_ARROW_COLLISION.get());
        basicItem(ModItems.RUNE_MAGIC_ARROW_TIMER.get());
        basicItem(ModItems.RUNE_MAGIC_ARROW_EXPIRE.get());
        basicItem(ModItems.RUNE_MAGIC_BOLT.get());
        basicItem(ModItems.RUNE_MAGIC_BOLT_COLLISION.get());
        basicItem(ModItems.RUNE_MAGIC_BOLT_TIMER.get());
        basicItem(ModItems.RUNE_MAGIC_BOLT_EXPIRE.get());
        basicItem(ModItems.RUNE_SAW_BLADE.get());
        basicItem(ModItems.RUNE_SAW_BLADE_COLLISION.get());
        basicItem(ModItems.RUNE_SAW_BLADE_TIMER.get());
        basicItem(ModItems.RUNE_SAW_BLADE_EXPIRE.get());
        basicItem(ModItems.RUNE_SUPERNOVA.get());
        basicItem(ModItems.RUNE_TIME_STOP.get());
        basicItem(ModItems.RUNE_SCARLET_WASTES.get());
        basicItem(ModItems.RUNE_HEAVEN_GATE.get());
        basicItem(ModItems.RUNE_LIGHTSABER.get());
        basicItem(ModItems.RUNE_LIGHTSABER_COLLISION.get());
        basicItem(ModItems.RUNE_LIGHTSABER_TIMER.get());
        basicItem(ModItems.RUNE_LIGHTSABER_EXPIRE.get());
        basicItem(ModItems.RUNE_DAMAGE_BOOST.get());
        basicItem(ModItems.RUNE_EFFECT_AMP.get());
        basicItem(ModItems.RUNE_HOMING.get());
        basicItem(ModItems.RUNE_SPEED_BOOST.get());
        basicItem(ModItems.RUNE_SPEED_REDUCE.get());
        basicItem(ModItems.RUNE_SPLIT_TWO.get());
        basicItem(ModItems.RUNE_SPLIT_THREE.get());
        basicItem(ModItems.RUNE_SPLIT_TEN.get());
        basicItem(ModItems.RUNE_TRIGGER_BURN.get());
        basicItem(ModItems.RUNE_TRIGGER_HASTE.get());
        basicItem(ModItems.RUNE_MANA_RESTORE.get());
        basicItem(ModItems.RUNE_COOLDOWN_REDUCE.get());
        basicItem(ModItems.RUNE_HEAL_SELF.get());
        basicItem(ModItems.RUNE_CHARGE_REDUCE.get());
        basicItem(ModItems.RUNE_EXTRA_MANA.get());
        basicItem(ModItems.RUNE_PHASING.get());
        basicItem(ModItems.RUNE_NO_GRAVITY.get());
        basicItem(ModItems.RUNE_GRAVITY.get());
        generatedItemWithTexture(ModItems.RUNE_SHORT_HOMING.getId().getPath(), "rune_homing");
        basicItem(ModItems.RUNE_ACCELERATE_HOMING.get());
        generatedItemWithTexture(ModItems.RUNE_BLINK_HOMING.getId().getPath(), "rune_homing");
        basicItem(ModItems.RUNE_PIERCING.get());
        basicItem(ModItems.RUNE_HARMLESS.get());
        basicItem(ModItems.RUNE_NO_BLAST.get());
        basicItem(ModItems.RUNE_HOVER.get());
        basicItem(ModItems.RUNE_TRUE_STRIKE.get());
        basicItem(ModItems.RUNE_LIFETIME_EXTEND.get());
        basicItem(ModItems.RUNE_LIFETIME_REDUCE.get());
        basicItem(ModItems.RUNE_ETERNAL.get());
        basicItem(ModItems.RUNE_POTENT.get());
        basicItem(ModItems.RUNE_PERSISTENT.get());
        basicItem(ModItems.RUNE_PURIFY.get());
        basicItem(ModItems.RUNE_ILLUMINATE.get());
        basicItem(ModItems.RUNE_DELEGATE.get());
        generatedItemWithTexture(ModItems.RUNE_DELEGATE_2.getId().getPath(), "rune_delegate");
        generatedItemWithTexture(ModItems.RUNE_DELEGATE_3.getId().getPath(), "rune_delegate");
        generatedItemWithTexture(ModItems.RUNE_DELEGATE_4.getId().getPath(), "rune_delegate");
        generatedItemWithTexture(ModItems.RUNE_DELEGATE_5.getId().getPath(), "rune_delegate");
        basicItem(ModItems.RUNE_REFINE.get());
        basicItem(ModItems.RUNE_TELEPORT.get());
        basicItem(ModItems.RUNE_REPEL.get());
        generatedItemWithTexture(ModItems.RUNE_ORBIT_1.getId().getPath(), "rune_orbit");
        generatedItemWithTexture(ModItems.RUNE_ORBIT_2.getId().getPath(), "rune_orbit");
        generatedItemWithTexture(ModItems.RUNE_ORBIT_3.getId().getPath(), "rune_orbit");
        generatedItemWithTexture(ModItems.RUNE_ORBIT_4.getId().getPath(), "rune_orbit");
        basicItem(ModItems.RUNE_ORBIT.get());
        generatedItemWithTexture(ModItems.RUNE_ORBIT_5.getId().getPath(), "rune_orbit");
        basicItem(ModItems.RUNE_MAGIC_EATER.get());
        basicItem(ModItems.RUNE_WORLD_HEART.get());
        basicItem(ModItems.RUNE_LIGHTNING_RING.get());
        basicItem(ModItems.RUNE_FARSIGHT_1.get());
        basicItem(ModItems.RUNE_FARSIGHT_2.get());
        basicItem(ModItems.RUNE_FARSIGHT_3.get());
        basicItem(ModItems.RUNE_FARSIGHT_4.get());
        basicItem(ModItems.RUNE_FARSIGHT_5.get());
        basicItem(ModItems.RUNE_WIDE_PERCEPTION_1.get());
        basicItem(ModItems.RUNE_WIDE_PERCEPTION_2.get());
        basicItem(ModItems.RUNE_WIDE_PERCEPTION_3.get());
        basicItem(ModItems.RUNE_WIDE_PERCEPTION_4.get());
        basicItem(ModItems.RUNE_WIDE_PERCEPTION_5.get());
        basicItem(ModItems.RUNE_EFFECT_WEAKNESS.get());
        basicItem(ModItems.RUNE_EFFECT_POISON.get());
        basicItem(ModItems.RUNE_EFFECT_WITHER.get());
        basicItem(ModItems.RUNE_EFFECT_GLOWING.get());
        basicItem(ModItems.RUNE_EFFECT_BLINDNESS.get());
        basicItem(ModItems.RUNE_EFFECT_NIGHT_VISION.get());
        basicItem(ModItems.RUNE_EFFECT_JUMP.get());
        basicItem(ModItems.RUNE_EFFECT_SPEED.get());
        basicItem(ModItems.RUNE_EFFECT_SLOWNESS.get());
        basicItem(ModItems.RUNE_EFFECT_WATER_BREATHING.get());
        basicItem(ModItems.RUNE_EFFECT_HEAL.get());
        basicItem(ModItems.RUNE_EFFECT_HARM.get());
        basicItem(ModItems.RUNE_EFFECT_REGENERATION.get());
        basicItem(ModItems.RUNE_EFFECT_STRENGTH.get());
        basicItem(ModItems.RUNE_EFFECT_SLOW_FALLING.get());
        basicItem(ModItems.RUNE_EFFECT_LUCK.get());
        basicItem(ModItems.RUNE_EFFECT_CONDUIT_POWER.get());
        basicItem(ModItems.RUNE_EFFECT_DOLPHINS_GRACE.get());
        basicItem(ModItems.RUNE_EFFECT_UNLUCK.get());
        basicItem(ModItems.RUNE_EFFECT_BAD_OMEN.get());
        basicItem(ModItems.RUNE_EFFECT_HERO_OF_THE_VILLAGE.get());
        basicItem(ModItems.RUNE_EFFECT_DARKNESS.get());
        basicItem(ModItems.RUNE_EFFECT_RESISTANCE.get());
        basicItem(ModItems.RUNE_EFFECT_NAUSEA.get());
        basicItem(ModItems.RUNE_EFFECT_INVISIBILITY.get());
        basicItem(ModItems.RUNE_EFFECT_HUNGER.get());
        basicItem(ModItems.RUNE_EFFECT_HEALTH_BOOST.get());
        basicItem(ModItems.RUNE_EFFECT_ABSORPTION.get());
        basicItem(ModItems.RUNE_EFFECT_SATURATION.get());
        basicItem(ModItems.RUNE_EFFECT_LEVITATION.get());
        basicItem(ModItems.RUNE_CAST_DOUBLE.get());
        basicItem(ModItems.RUNE_CAST_TRIPLE.get());
        basicItem(ModItems.RUNE_CAST_QUAD.get());
        basicItem(ModItems.RUNE_CAST_OCTAL.get());
        basicItem(ModItems.RUNE_CAST_EXHAUST.get());
        basicItem(ModItems.RUNE_SPELL_COPY.get());
        basicItem(ModItems.RUNE_ALPHA.get());
        basicItem(ModItems.RUNE_SELF_ISOLATION.get());
        basicItem(ModItems.RUNE_SELF_PROTECTION.get());
        basicItem(ModItems.RUNE_DIGIT_1.get());
        basicItem(ModItems.RUNE_DIGIT_2.get());
        basicItem(ModItems.RUNE_DIGIT_3.get());
        basicItem(ModItems.RUNE_DIGIT_4.get());
        basicItem(ModItems.RUNE_DIGIT_5.get());
        basicItem(ModItems.RUNE_DIGIT_6.get());
        basicItem(ModItems.RUNE_DIGIT_7.get());
        basicItem(ModItems.RUNE_DIGIT_8.get());
        basicItem(ModItems.RUNE_DIGIT_9.get());
        basicItem(ModItems.RUNE_DIGIT_10.get());
        for (var rune : ModItems.TOOL_RUNES) {
            basicItem(rune.get());
        }
        for (var rune : ModItems.SPAWN_RUNES) {
            String path = rune.getId().getPath();
            withExistingParent(rune.getId().getPath(), "minecraft:item/generated")
                    .texture("layer0", modLoc("item/" + path));
        }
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

    private void apprenticeStaffItem(Item item) {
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
                // The shared renderer places the leather grip at the hand anchor.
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
                // GUI uses a dedicated, readable 2D thumbnail in the custom renderer.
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

    private void materialStaffItem(Item item) {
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
                // Keep the dedicated inventory thumbnail square to the camera.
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

    private void generatedItemWithTexture(String modelPath, String texturePath) {
        withExistingParent(modelPath, "minecraft:item/generated")
                .texture("layer0", modLoc("item/" + texturePath));
    }
}
