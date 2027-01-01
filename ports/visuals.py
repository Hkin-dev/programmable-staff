import re

effects = {
    "SolarSky": "solar_sky",
    "TimeStopRenderer": "time_stop",
    "StellarLens": "supernova",
    "CultivatedSky": "cultivated_sky",
}
supported = set(effects) | {
    "SpellLaunchMixin",
    "TimeInterpolationMixin",
    "StaffTip",
    "SpellParticles",
    "ParticleBatch",
    "ParticleBudget",
    "MagicCircleParticle",
    "ImplosionParticle",
    "SpellBeamParticle",
    "SpellCircleGeometry",
    "ImpactDebris",
    "DarkSunDebris",
    "StaffChantVisuals",
    "StaffHandVisuals",
    "ScarletBloomRenderer",
    "ScarletSky",
    "RoseMesh",
    "ScarletEnergy",
    "HeavenGateRenderer",
    "CelestialRenderer",
    "SupernovaRenderer",
    "OpusRenderer",
    "StellarFragments",
    "ScarletCloudMixin",
}


def visual(k, t, v):
    t = t.replace(
        "net.minecraft.client.ParticleStatus",
        "net.minecraft.server.level.ParticleStatus",
    )
    if k in ("SpellLaunchMixin", "TimeInterpolationMixin"):
        selector = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
        t = t.replace(
            "@Mixin(EntityRenderDispatcher.class)",
            "@Mixin(net.minecraft.client.renderer.entity.EntityRenderer.class)",
        ).replace(
            "@Mixin(LevelRenderer.class)",
            "@Mixin(net.minecraft.client.renderer.entity.EntityRenderer.class)",
        )
        if k == "TimeInterpolationMixin":
            return (
                t[: t.index("    @ModifyVariable")]
                + '''    @ModifyVariable(method="'''
                + selector
                + """",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float programmable_staff$holdPose(float value,Entity entity,float partial){
        return TimeStop.frozen(entity)?1f:value;
    }
}
"""
            )
        t = (
            t[: t.index("    @Inject")]
            + '''    @Inject(method="'''
            + selector
            + """",at=@At("RETURN"))
    private void programmable_staff$scale(Entity entity,float partial,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.client.renderer.entity.state.EntityRenderState> ci) {
        var state=ci.getReturnValue();
        float size=1;
        if(com.hkin.programmable_staff.spell.FlightRune.hidden(entity))size=0;
        else if(programmable_staff$projectile(entity)){
            var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            size=programmable_staff$launchScale(entity,partial,state.x-eye.x,state.y-eye.y,state.z-eye.z);
        }
        com.hkin.programmable_staff.client.renderer.StaffRenderScale.set(state,size);
    }
"""
            + t[t.index("    private static boolean programmable_staff$projectile") :]
        )
        if v == "1.21.11":
            t = t.replace("camera.getEntity()", "camera.entity()").replace(
                "getMainCamera().getPosition()", "getMainCamera().position()"
            )
        return t
    if k == "StaffHandVisuals":
        return (
            t.replace("model.crouching", "entity.isCrouching()")
            .replace("model.riding", "entity.isPassenger()")
            .replace("model.hat.copyFrom(model.head);", "")
        )
    if k == "ScarletCloudMixin":
        return t.replace('method = "renderClouds"', 'method = "addCloudsPass"')
    t = re.sub(
        r"import .*(?:RenderType|RenderStateShard|RegisterShadersEvent|RenderLevelStageEvent|ShaderInstance|GlStateManager|BufferUploader);\n",
        "",
        t,
    )
    if k == "StaffTip":
        t = t.replace(
            "var holder = StaffHeldContext.holder();",
            "var holder = firstPerson ? Minecraft.getInstance().player : StaffHeldContext.holder();",
        )
        t = t.replace(
            "RenderSystem.getProjectionMatrix()",
            "WorldView.FRAME.getProjectionMatrix()",
        ).replace("RenderSystem.getModelViewMatrix().transformPosition(point);", "")
        if v == "1.21.11":
            t = t.replace("camera.getEntity()", "camera.entity()")
    if k in ("MagicCircleParticle", "ImplosionParticle", "SpellBeamParticle"):
        t = re.sub(r"import net.minecraft.client.particle.*?;\n", "", t)
        t = t.replace(
            "extends TextureSheetParticle",
            "extends com.hkin.programmable_staff.client.SpellEffects.Effect",
        )
        t = re.sub(
            r"@Override\s+public Particle createParticle",
            "public com.hkin.programmable_staff.client.SpellEffects.Effect createParticle",
            t,
        )
        t = re.sub(
            r"@Override\s+(protected int getLightColor|public ParticleRenderType getRenderType).*?\n",
            "",
            t,
        )
        t = t.replace(" implements ParticleProvider<SimpleParticleType>", "").replace(
            "private final SpriteSet sprites;", ""
        )
        t = (
            t.replace("SpriteSet sprites, ", "")
            .replace("SpriteSet sprites", "")
            .replace("this.sprites = sprites;", "")
            .replace("pickSprite(sprites);", "")
            .replace("sprites, ", "")
        )
        t = (
            t.replace("xd = yd = zd = 0;", "")
            .replace("hasPhysics = false;", "")
            .replace("random.nextFloat()", "level.random.nextFloat()")
        )
        t = t.replace(".setUv(sprite.getU(.5625F), sprite.getV(.5625F))", "")
        t = t.replace(
            "mc.particleEngine.createParticle(ModParticles.SABER_BEAM.get(),",
            "com.hkin.programmable_staff.client.SpellEffects.emit(ModParticles.SABER_BEAM.get(), mc.level,",
        )
        if v == "1.21.11":
            t = t.replace("camera.getLeftVector()", "camera.leftVector()").replace(
                "camera.getUpVector()", "camera.upVector()"
            )
            t = (
                re.sub(r"\b(left|up)\.([xyz])\b(?!\()", r"\1.\2()", t)
                if k == "ImplosionParticle"
                else t
            )
    if k == "ParticleBatch":
        t = t.replace("private ShaderInstance shader;", "")
        t = (
            t[: t.index("    void register(")]
            + """    boolean ready(){return true;}
    private void bind(){
        StaffGL.begin();
        if(program!=0)return;
        program=StaffGL.use("spell_particles");
"""
            + t[
                t.index("                clip =") : t.index("                if ((clip")
            ]
            + """    }
"""
            + t[t.index("    void begin(") :]
        )
        t = t.replace("if (vao == 0)", "bind();\n        if (vao == 0)")
    if k == "SpellParticles":
        t = t.replace(
            "target.getDepthTextureId() < 0 || GlStateManager.getBoundFramebuffer() != target.frameBufferId",
            "target.getDepthTexture()==null",
        )

        t = t.replace(
            "    @SubscribeEvent\n    public static void shaders(RegisterShadersEvent event) { BATCH.register(event); }",
            "",
        )
    if k in effects:
        t = re.sub(
            r"    @SubscribeEvent\n    public static void shaders\(.*?\n    }\n",
            "",
            t,
            flags=re.S,
        )
        t = re.sub(
            r"private static ShaderInstance program[^;]*;",
            f'private static final StaffGL.Program program=new StaffGL.Program("{effects[k]}");',
            t,
        )
        t = t.replace(
            "WorldSpellPass PASS = new WorldSpellPass()",
            "StaffGL PASS = StaffGL.INSTANCE",
        )
        t = (
            t.replace("GlStateManager._deleteTexture(", "GL11.glDeleteTextures(")
            .replace("GlStateManager._genTexture()", "GL11.glGenTextures()")
            .replace(
                "GlStateManager._bindTexture(", "GL11.glBindTexture(GL11.GL_TEXTURE_2D,"
            )
        )
    if k == "CultivatedSky":
        t = t.replace("if (fragments == null) return;", "").replace(
            "BufferBuilder batch = null;", "StaffGL batch = null;"
        )
        t = re.sub(
            r"batch = Tesselator.*?;",
            "batch = StaffGL.INSTANCE.getBuffer(StaffGL.FRAGMENTS);",
            t,
        )
        t = (
            t[: t.index("        var mesh = batch.build();")]
            + """        batch.endBatch(StaffGL.FRAGMENTS);
    }
"""
            + t[t.index("    private static void upload()") :]
        )
        t = (
            t[: t.index("    private static void rememberTerrain")]
            + """    public static void render(WorldView event) {
        boolean beforeClouds=false;
        if(state==null || state.bodies().isEmpty())return;
"""
            + t[
                t.index(
                    "        var mc = Minecraft.getInstance();",
                    t.index("    public static void render("),
                ) :
            ]
        )
        t = t.replace("rememberTerrain(mc);", "").replace(
            "captured ? terrainDepth : mc.getMainRenderTarget().getDepthTextureId()",
            "StaffGL.depthTexture()",
        )
    if k in ("SupernovaRenderer", "ImpactDebris", "DarkSunDebris"):
        # Use the loader's block model dispatcher, restoring engine state before flushing.
        t = t.replace("import net.neoforged.neoforge.client.model.data.ModelData;", "")
        t = re.sub(r",\s*ModelData\.EMPTY,\s*null\);", ");", t)
        t = t.replace("state.isSolidRender(level,pos)", "state.isSolidRender()")
        if k == "SupernovaRenderer":
            t = (
                t[: t.index("        // Some shader packs")]
                + """        StaffGL.finish();
        drawFragments(mc,event,now,partial,camera);
    }

"""
                + t[t.index("    private static void drawFragments") :]
            )
        if k == "DarkSunDebris":
            t = (
                t[: t.index("        boolean write =")]
                + """        StaffGL.finish();
"""
                + t[
                    t.index("            var buffers =") : t.index(
                        "        } finally {"
                    )
                ]
                + t[
                    t.index(
                        "    }\n",
                        t.index("        } finally {") + len("        } finally {"),
                    )
                    + 6 :
                ]
            )
        t = t.replace(
            "mc.renderBuffers().bufferSource()", "mc.renderBuffers() .bufferSource()"
        )
    if k == "OpusRenderer":
        t = (
            t[: t.index("        var old=RenderSystem")]
            + """        for(int pass=0;pass<2;pass++){
                int layer=pass==1?StaffGL.XRAY:StaffGL.ALPHA;
                var buf=StaffGL.INSTANCE.getBuffer(layer);
"""
            + t[
                t.index("                for (var trail:trails)") : t.index(
                    "                var mesh=buf.build();"
                )
            ]
            + """                buf.endBatch(layer);
        }
    }
}
"""
        )
    if k == "StaffChantVisuals":
        # At ten million blocks the float matrix loses half a block. Subtract in double precision.
        t = t.replace("poseStack.translate(-camera.x, -camera.y, -camera.z);", "")
        t = t.replace(
            "poseStack, lines, bounds,",
            "poseStack, lines, bounds.move(-camera.x,-camera.y,-camera.z),",
        )
        t = (
            t[: t.index("    @SubscribeEvent")]
            + """    public static void renderTargetHighlight(WorldView event) {
"""
            + t[t.index("        Minecraft minecraft = Minecraft.getInstance();") :]
        )
        t = (
            t.replace(
                "MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();",
                "var buffers=StaffGL.INSTANCE;",
            )
            .replace("RenderType.lines()", "StaffGL.LINES")
            .replace("LevelRenderer.renderLineBox(", "StaffGL.box(")
            .replace("1.0D - zoom", "1.0F - zoom")
            .replace("getTimer()", "getDeltaTracker()")
        )
    if k == "ScarletBloomRenderer":
        t = (
            t[: t.index("    private static final RenderType FACETS")]
            + """    private static final int FACETS=StaffGL.SOLID,GLOW=StaffGL.GLOW,SKY=StaffGL.ALPHA;
"""
            + t[t.index("    private static final double LIFE") :]
        )
        t = (
            t[: t.index("    private static RenderType layer")]
            + t[t.index("    // One continuous") :]
        )
    t = re.sub(
        r"@SubscribeEvent(?:\([^\n]+\))?\s+public static void render\(RenderLevelStageEvent",
        "public static void render(WorldView",
        t,
    )
    t = t.replace("RenderLevelStageEvent event", "WorldView event").replace(
        "RenderLevelStageEvent e", "WorldView e"
    )
    t = re.sub(
        r"(?:event|e)\.getStage\(\)\s*!=\s*RenderLevelStageEvent.Stage.AFTER_\w+",
        "false",
        t,
    )
    t = (
        t.replace("false || ", "")
        .replace(" || false", "")
        .replace("if (false) return;", "")
        .replace("if (false||", "if (")
        .replace("|| false)", " )")
    )
    t = t.replace("mc.renderBuffers().bufferSource()", "StaffGL.INSTANCE").replace(
        "RenderType.entityTranslucentEmissive(WHITE)", "StaffGL.ALPHA"
    )
    t = re.sub(
        r"var type=RenderType\.entityTranslucent\(.*?;", "var type=StaffGL.ALPHA;", t
    )
    if v == "1.21.11":
        t = t.replace(".getPosition()", ".position()").replace(
            ".getLookVector()", ".forwardVector()"
        )
    return t
