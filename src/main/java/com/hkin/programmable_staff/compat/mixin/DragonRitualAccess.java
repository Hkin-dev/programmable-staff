package com.hkin.programmable_staff.compat.mixin;

import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.dimension.end.DragonRespawnAnimation;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.List;

@Mixin(EndDragonFight.class)
public interface DragonRitualAccess {
    @Accessor("respawnStage") DragonRespawnAnimation programmable_staff$stage();
    @Accessor("respawnCrystals") List<EndCrystal> programmable_staff$crystals();
}
