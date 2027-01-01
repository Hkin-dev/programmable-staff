import re


def backport(files, m, src):
    out = {}
    for path, t in files.items():
        k = path.stem
        if k == "StaffGL":
            t = re.sub(r"        if\(texture instanceof net\.neoforged.*\n.*\n", "", t)
        if m <= 6:
            t = t.replace(
                "net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer",
                "PacketDistributor.sendToServer",
            )
        if k == "SpellFlight":
            t = (
                t.replace(".sync(CODEC)", "").rstrip()[:-1]
                + """
    public record Marker(int id, SpellFlight flight) implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
        public static final Type<Marker> TYPE=new Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"flight_marker"));
        public Type<Marker> type(){return TYPE;}
        public static final StreamCodec<RegistryFriendlyByteBuf,Marker> WIRE=StreamCodec.of(
            (buf,p)->{buf.writeVarInt(p.id);CODEC.encode(buf,p.flight);},buf->new Marker(buf.readVarInt(),CODEC.decode(buf)));
    }
    @SubscribeEvent public static void tracking(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking event){
        var target=event.getTarget();
        if(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player && target.hasData(MARK))
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,new Marker(target.getId(),target.getData(MARK)));
    }
}
"""
            )
        if k == "StaffAnimationNetwork":
            t = t.replace(
                "import com.hkin.programmable_staff.ProgrammableStaff;",
                "import com.hkin.programmable_staff.ProgrammableStaff;\nimport com.hkin.programmable_staff.spell.SpellFlight;",
            )
            t = t.replace(
                '        event.registrar("1").playToServer',
                """        event.registrar("1").playToClient(SpellFlight.Marker.TYPE, SpellFlight.Marker.WIRE, (p,c)->c.enqueueWork(()->{
            var entity=c.player().level().getEntity(p.id());
            if(entity!=null)entity.setData(SpellFlight.MARK,p.flight());
        }));
        event.registrar("1").playToServer""",
            )
        if m <= 5:
            if k == "EntityInputAccess":
                continue
            if k == "WorldView":
                t = t.replace(
                    "RenderLevelStageEvent.AfterLevel ignored){",
                    "RenderLevelStageEvent event){\n        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;",
                )
            if k == "WorldViewMixin":
                t = t.replace(
                    "import com.mojang.blaze3d.buffers.GpuBufferSlice;",
                    "import net.minecraft.client.renderer.*;",
                )
                t = t.replace(
                    "Matrix4f view,Matrix4f projection,GpuBufferSlice fog,Vector4f color,boolean sky,",
                    "GameRenderer game,"
                    + ("LightTexture lights," if m < 4 else "")
                    + "Matrix4f view,Matrix4f projection,",
                )
            t = t.replace(
                "net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED",
                "net.minecraft.client.renderer.RenderType::guiTextured",
            )
            if k == "ToolRuneUtilityEvents":
                t = t.replace(
                    "                    hit);", "                    hit) {};"
                )
            if k == "ModParticles":
                t = re.sub(
                    r"new SimpleParticleType\((false|true)\)",
                    r"new SimpleParticleType(\1) {}",
                    t,
                )
            if k == "ModTabs":
                for n in ["INGREDIENTS", "COMBAT"]:
                    t = t.replace(
                        "CreativeModeTabs." + n,
                        'net.minecraft.resources.ResourceKey.create(Registries.CREATIVE_MODE_TAB,net.minecraft.resources.ResourceLocation.withDefaultNamespace("'
                        + n.lower()
                        + '"))',
                    )
        if m <= 4:
            if k == "StaffHeldItemMixin":
                t = t.replace(
                    "display, PoseStack", "display, boolean leftHand, PoseStack"
                ).replace("stack,display,poses", "stack,display,leftHand,poses")
            if k == "StaffAnvilMixin":
                t = t.replace("createResultInternal", "createResult")
            t = t.replace(
                ".getInventory().getSelectedSlot()", ".getInventory().selected"
            )
            t = (
                t.replace("AnvilCraftEvent.Post", "AnvilRepairEvent")
                .replace(".snapTo(", ".moveTo(")
                .replace('key.asString().orElse("")', "key.getAsString()")
            )
            if k == "StaffUpgradeRecipe":
                t = t.replace(
                    "public Ingredient baseIngredient(){return base;}",
                    "public Optional<Ingredient> baseIngredient(){return Optional.of(base);}",
                )
            if k == "StaffGL":
                t = t.replace(
                    "import com.mojang.blaze3d.opengl.GlTexture;", ""
                ).replace("id(target.getColorTexture())", "target.getColorTextureId()")
                t = t[: t.index("    private static int id(")] + t[
                    t.index("    static int depthTexture()") :
                ].replace(
                    "id(Minecraft.getInstance().getMainRenderTarget().getDepthTexture())",
                    "Minecraft.getInstance().getMainRenderTarget().getDepthTextureId()",
                )
            if k == "SpellParticles":
                t = t.replace(
                    "target.getDepthTexture()==null", "target.getDepthTextureId()<=0"
                )
            if k == "SpellGuard":
                t = (
                    t[: t.index("    @SubscribeEvent\n    public static void effect")]
                    + """    public static boolean denyEffect(Entity source,Entity victim,boolean harmful){
        return victim instanceof Player && (blocks(source,victim,harmful) || source instanceof TraceableEntity trace && blocks(trace.getOwner(),victim,harmful));
    }
}
"""
                )
                out[
                    path.parent.parent / "compat/mixin/EffectSourceMixin.java"
                ] = """package com.hkin.programmable_staff.compat.mixin;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LivingEntity.class)
abstract class EffectSourceMixin {
    @Inject(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",at=@At("HEAD"),cancellable=true)
    private void programmable_staff$guard(MobEffectInstance effect,Entity source,CallbackInfoReturnable<Boolean> ci) {
        if(com.hkin.programmable_staff.spell.SpellGuard.denyEffect(source,(LivingEntity)(Object)this,effect.getEffect().value().getCategory()==MobEffectCategory.HARMFUL))ci.setReturnValue(false);
    }
}
"""
            if k == "StaffDispatchMixin":
                continue
            if k == "SpellLaunchMixin":
                # The second translation only runs for a subset of entities. End the
                # projectile scale after the flame pass on the unconditional shadow check.
                t = (
                    (src / path)
                    .read_text(encoding="utf8")
                    .replace("ordinal = 1, target =", "ordinal = 0, target =")
                    .replace(
                        "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V",
                        "Lnet/minecraft/client/Options;entityShadows()Lnet/minecraft/client/OptionInstance;",
                    )
                )
                t = (
                    t.replace(
                        'method = "render"',
                        'method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V"',
                    )
                    .replace("float yaw, float partial", "float partial")
                    .replace(
                        "int light, CallbackInfo ci",
                        "int light, net.minecraft.client.renderer.entity.EntityRenderer<?,?> renderer, CallbackInfo ci",
                    )
                    .replace(
                        "render(Lnet/minecraft/world/entity/Entity;FF",
                        "render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
                    )
                )
        if m <= 3:
            t = t.replace(
                "server.sendParticles(player, type, true, false,",
                "server.sendParticles(player, type, true,",
            )
            if k == "StaffHeldLayerMixin":
                t = (
                    t.replace("ArmedEntityRenderState", "LivingEntityRenderState")
                    .replace(
                        "net.minecraft.client.renderer.item.ItemStackRenderState",
                        "net.minecraft.client.resources.model.BakedModel",
                    )
                    .replace(
                        "ItemStackRenderState item",
                        "BakedModel model, net.minecraft.world.item.ItemStack item, net.minecraft.world.item.ItemDisplayContext display",
                    )
                    .replace(
                        "next.call(state,item,side",
                        "next.call(state,model,item,display,side",
                    )
                )
            if k == "BlenderStaffItemRenderer":
                t = t.replace(
                    "import net.minecraft.client.renderer.special.SpecialModelRenderer;",
                    "import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;",
                ).replace(
                    "implements SpecialModelRenderer<ItemStack>",
                    "extends BlockEntityWithoutLevelRenderer",
                )
                t = (
                    t[: t.index("    public record Model")]
                    + """    public BlenderStaffItemRenderer(){
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());
    }
    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,MultiBufferSource buffers,int light,int overlay){
        boolean foil=stack.hasFoil();
"""
                    + t[t.index("        boolean gui =") :]
                )
            if k == "ProgrammableStaffClientEvents":
                source = (src / path).read_text(encoding="utf8")
                t = (
                    t[: t.index("    @SubscribeEvent\n    public static void special")]
                    + source[
                        source.index(
                            "    private static BlenderStaffItemRenderer"
                        ) : source.index(
                            "    @SubscribeEvent\n    public static void registerReloadListeners"
                        )
                    ]
                    + t[
                        t.index(
                            "    @SubscribeEvent\n    public static void registerEntityRenderers"
                        ) :
                    ].rstrip()[:-1]
                    + source[
                        source.index(
                            "    @SubscribeEvent\n    public static void registerClientExtensions"
                        ) :
                    ]
                )
        out[path] = t
    return out
