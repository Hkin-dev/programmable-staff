package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.ImpactDebrisPayload;
import com.hkin.programmable_staff.network.StarFragmentPayload.Piece;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.function.Consumer;

import static com.hkin.programmable_staff.sun.SunQuestGameTests.grown;
import static com.hkin.programmable_staff.sun.SunQuestGameTests.player;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class ImpactWaveGameTests {
    private static final String ROOM = "survival_qa_room";

    @GameTest(template=ROOM, batch="impact_bedrock")
    public static void onlyThePairBreaksBedrockAndResumes(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new BlockPos(4,4,4)).atY(185);
        var p = player(level,Vec3.atCenterOf(at.above(90)));
        var rule = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean was = rule.get();
        int[] blocked = {0};
        Consumer<BlockEvent.BreakEvent> guard = evt -> {
            if (evt.getPlayer()==p && evt.getPos().equals(at.above(2))) {
                ++blocked[0];
                evt.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class,guard);
        try {
            rule.set(true,level.getServer());
            for (int y : new int[]{0,2,80,81,-80,-81})
                level.setBlock(at.above(y),Blocks.BEDROCK.defaultBlockState(),2);
            level.setBlock(at.east().above(2),Blocks.STONE.defaultBlockState(),2);
            level.setBlock(at.east().above(3),Blocks.GRAVEL.defaultBlockState(),2);
            level.setBlock(at.below(2),Blocks.OBSIDIAN.defaultBlockState(),2);
            level.setBlock(at.below(3),Blocks.CHEST.defaultBlockState(),2);
            level.setBlock(at.below(4),Blocks.BARRIER.defaultBlockState(),2);
            h.assertTrue(!SunTerrain.change(level,p,at,Blocks.AIR),"ordinary sun removed bedrock");
            var star = grown(level,Vec3.atCenterOf(at),false,p);
            star.phase = CultivatedStar.Phase.MERGER;
            h.assertTrue(CultivatedStar.load(star.save()).wave==null,"legacy merger retroactively armed");
            star.wave = new ImpactWave();
            h.assertTrue(!star.wave.advance(level,star,p,1) && level.isEmptyBlock(at)
                    && level.getBlockState(at.above(80)).is(Blocks.BEDROCK),"impact did not start locally");
            var saved = CultivatedStar.load(star.save());
            h.assertTrue(saved.wave!=null,"impact cursor missing");
            h.assertTrue(level.isEmptyBlock(at.east().above(3)),"unsupported gravel escaped the wave");
            // Gravel later landing on this already severed column must not survive.
            level.setBlock(at.east(),Blocks.GRAVEL.defaultBlockState(),2);
            while (++saved.age<600 && !saved.wave.advance(level,saved,p,1)) {}
            h.assertTrue(saved.age<600 && level.isEmptyBlock(at.east()) && level.isEmptyBlock(at.above(80)) && level.isEmptyBlock(at.below(80))
                    && level.getBlockState(at.above(81)).is(Blocks.BEDROCK)
                    && level.getBlockState(at.below(81)).is(Blocks.BEDROCK),"incorrect shock radius");
            h.assertTrue(level.isEmptyBlock(at.below(2)) && level.isEmptyBlock(at.below(3))
                    && level.getBlockEntity(at.below(3))==null,"resistant or functional block left behind");
            h.assertTrue(level.getBlockState(at.below(4)).is(Blocks.BARRIER)
                    && level.getBlockState(at.above(2)).is(Blocks.BEDROCK) && blocked[0]==1,
                    "claim, unbreakable exception or saved cursor incorrect");
            level.setBlock(at,Blocks.BEDROCK.defaultBlockState(),2);
            rule.set(false,level.getServer());
            var denied = new ImpactWave();
            denied.advance(level,star,p,1);
            rule.set(true,level.getServer());
            star.age = 50;
            h.assertTrue(denied.advance(level,star,p,1) && level.getBlockState(at).is(Blocks.BEDROCK),
                    "disallowed blast replayed after rule change");
            new ImpactWave().advance(level,star,null,1);
            h.assertTrue(level.getBlockState(at).is(Blocks.BEDROCK),"ownerless rupture");
        } finally {
            rule.set(was,level.getServer());
            NeoForge.EVENT_BUS.unregister(guard);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM, batch="impact_shock")
    public static void outwardImpulseOnceAndDebrisCodec(GameTestHelper h) {
        var level = h.getLevel();
        var center = h.absoluteVec(new Vec3(5,5,5)).with(net.minecraft.core.Direction.Axis.Y,187);
        var p = player(level,center.add(0,90,0));
        var victim = EntityType.IRON_GOLEM.create(level);
        var rule = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean was = rule.get();
        try {
            rule.set(false,level.getServer());
            victim.moveTo(center.add(6,0,0));
            victim.setNoGravity(true);
            level.addFreshEntity(victim);
            var star = grown(level,center,false,p);
            star.phase = CultivatedStar.Phase.MERGER;
            star.wave = new ImpactWave();
            star.wave.advance(level,star,p,1);
            h.assertTrue(victim.getHealth()==victim.getMaxHealth(),"premature hit ahead of wave");
            star.age = 1;
            star.wave.advance(level,star,p,1);
            var speed = victim.getDeltaMovement();
            h.assertTrue(victim.getHealth()<victim.getMaxHealth() && speed.x>1.,"shock failed to throw a living entity");
            var restored = CultivatedStar.load(star.save());
            restored.age = 2;
            restored.wave.advance(level,restored,p,1);
            h.assertTrue(victim.getDeltaMovement().equals(speed),"replayed impulse after save/load");
            var packet = new ImpactDebrisPayload(level.dimension().location(),center,6,
                    List.of(new Piece(BlockPos.containing(center),Block.getId(Blocks.BEDROCK.defaultBlockState()))));
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(),level.registryAccess(),ConnectionType.NEOFORGE);
            try {
                ImpactDebrisPayload.CODEC.encode(buf,packet);
                h.assertTrue(packet.equals(ImpactDebrisPayload.CODEC.decode(buf)) && !buf.isReadable(),"sample round trip");
            } finally { buf.release(); }
        } finally {
            victim.discard();
            rule.set(was,level.getServer());
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }
}
