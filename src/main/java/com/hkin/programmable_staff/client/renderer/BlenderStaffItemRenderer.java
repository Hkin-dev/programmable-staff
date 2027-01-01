package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.Exploration;
import com.hkin.programmable_staff.content.StaffCatalog;
import com.hkin.programmable_staff.item.StaffItem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shared mesh renderer for inventory slots, held items, dropped items and display entities. */
public class BlenderStaffItemRenderer extends BlockEntityWithoutLevelRenderer {
    private final Map<String, StaffMesh> meshes = new HashMap<>();

    public BlenderStaffItemRenderer() {
        this(Minecraft.getInstance().getEntityModels());
    }

    protected BlenderStaffItemRenderer(EntityModelSet entityModelSet) {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), entityModelSet);
    }

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        // Parse during resource loading, never on the first frame of equipping a staff.
        meshes.clear();
        for (var path : resourceManager.listResources("staff_meshes", key ->
                key.getNamespace().equals(ProgrammableStaff.MODID) && key.getPath().endsWith(".json")).keySet()) {
            String file = path.getPath();
            String id = file.substring("staff_meshes/".length(), file.length() - ".json".length());
            if (BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, id))
                    instanceof StaffItem) {
                meshes.put(id, load(resourceManager, id));
            }
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                             MultiBufferSource buffers, int light, int overlay) {
        boolean gui = context == ItemDisplayContext.GUI;
        String id = StaffCatalog.meshId(Exploration.of(stack).appearance(),
                BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        StaffMesh mesh = meshes.computeIfAbsent(id, key -> load(Minecraft.getInstance().getResourceManager(), key));
        var mc = Minecraft.getInstance();
        float partial = gui ? 0 : mc.getTimer().getGameTimeDeltaPartialTick(true);
        double seconds = gui || mc.level == null ? 0 : (mc.level.getGameTime() + (double) partial) / 20.0;
        boolean firstPerson = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        boolean held = firstPerson || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var holder = held ? StaffHeldContext.holder() : null;
        var motion = StaffMotionCurve.IDLE;
        var sweep = StaffMotionCurve.Sweep.REST;
        float sign = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? -1 : 1;
        if (held && holder != null) {
            InteractionHand hand = resolveHand(holder, stack, sign < 0, firstPerson);
            motion = StaffMotionState.sample(holder, hand, partial);
            if (!firstPerson && StaffHeldContext.vanillaArm()) sweep = StaffMotionState.sweep(holder, hand, partial);
        }
        poses.pushPose();
        if (gui) {
            mesh.gui().apply(poses);
        } else if (held) {
            // ItemRenderer first subtracts half a block. Place the actual leather-grip center at that origin.
            poses.translate(.5F, .5F, .5F);
            if (!firstPerson && StaffHeldContext.vanillaArm()) {
                // The held-item basis flips X and Y. Remove the local arm angles
                // at the leather grip, retaining the player's aim and shoulder travel.
                poses.mulPose(Axis.XP.rotation(sweep.armPitch()));
                poses.mulPose(Axis.YP.rotation(sign * sweep.armYaw()));
                poses.mulPose(Axis.ZP.rotation(sign * (sweep.shaftTilt() - sweep.armRoll())));
                poses.mulPose(Axis.XP.rotation((float) Math.PI + sweep.shaftPitch()));
            } else {
                float wrist = sign * mesh.roll() * motion.roll();
                poses.mulPose(Axis.ZP.rotationDegrees(wrist * .42F));
                if (firstPerson) {
                    poses.mulPose(Axis.ZP.rotationDegrees(-sign * (10 - 5 * motion.lift())));
                    poses.mulPose(Axis.XP.rotationDegrees(-30 - 32 * motion.lift() - 10 * motion.thrust()));
                    poses.mulPose(Axis.XP.rotationDegrees(180));
                } else {
                    float ready = Math.max(0, motion.roll());
                    float pitch = -45 - 32 * motion.lift() - 12 * motion.thrust();
                    poses.mulPose(Axis.XP.rotationDegrees(180 + pitch + 55 * ready));
                    poses.mulPose(Axis.ZP.rotationDegrees(sign * 56 * ready));
                }
                poses.mulPose(Axis.YP.rotationDegrees(wrist));
            }
            poses.scale(.58F / 16, .58F / 16, .58F / 16);
            poses.translate(0, -27.5F, 0);
        } else {
            poses.mulPose(Axis.XP.rotationDegrees(180));
            poses.mulPose(Axis.YP.rotationDegrees(-180));
            poses.translate(-.5F, 0, .5F);
            poses.scale(.95F / 16, .95F / 16, .95F / 16);
        }
        float chant = motion.charge();
        boolean glowing = chant > 0;
        float turn = sign * (mesh.turn() * chant + motion.spin());
        int coreLight = glowing ? LightTexture.pack(
                Math.round(LightTexture.block(light) * (1 - chant) + 15 * chant),
                Math.round(LightTexture.sky(light) * (1 - chant) + 15 * chant)) : light;
        if ((glowing || motion.thrust() > 0) && !mesh.luminousCores().isEmpty()) {
            Group pivot = mesh.luminousCores().getFirst().group();
            StaffTip.remember(poses.last(), pivot.x(), pivot.y(), pivot.z(), firstPerson, sweep.draw() > .18F);
        }
        boolean foil = stack.hasFoil();
        RenderType previous = null;
        VertexConsumer consumer = null;
        Vector3f position = new Vector3f();
        Vector3f normal = new Vector3f();
        for (Batch batch : mesh.batches()) {
            boolean animated = !gui && (batch.core() || batch.group().speed() != 0);
            if (animated) {
                poses.pushPose();
                poseBatch(poses, batch, batch.core() ? 0 : seconds, chant, turn);
            }
            // Reuse consecutive material buffers, including the combined enchantment consumer.
            if (previous != batch.renderType()) {
                previous = batch.renderType();
                consumer = ItemRenderer.getFoilBufferDirect(buffers, previous, false, foil);
            }
            PoseStack.Pose pose = poses.last();
            float[] vertices = batch.vertices();
            int batchLight = !batch.emissive() ? light : batch.core() ? coreLight : LightTexture.FULL_BRIGHT;
            int[] glow = glowing && batch.glow() != null ? batch.glow().sample(chant) : null;
            for (int i = 0; i < vertices.length; i += 32) {
                int tint = glow == null ? batch.color() : glow[i / 32];
                // Generated quads are flat. Preserve individual normals from legacy or smooth resource packs.
                for (int v = i; v < i + 32; v += 8) {
                    if (v == i || !batch.flat())
                        pose.transformNormal(vertices[v + 5], vertices[v + 6], vertices[v + 7], normal);
                    pose.pose().transformPosition(vertices[v], vertices[v + 1], vertices[v + 2], position);
                    consumer.addVertex(position.x, position.y, position.z, tint, vertices[v + 3], vertices[v + 4],
                            overlay, batchLight, normal.x, normal.y, normal.z);
                }
            }
            if (animated) poses.popPose();
        }
        if (sweep.draw() > .05F && glowing && !mesh.luminousCores().isEmpty()
                && mc.options.particles().get() != net.minecraft.client.ParticleStatus.MINIMAL) {
            // Render in the grip transform so the gathering motes follow the crystal,
            // including when the player changes aim or cancels mid-chant.
            var core = mesh.luminousCores().getFirst();
            focus(poses.last(), buffers, core.group(), core.color(), sweep.draw() * chant, seconds);
        }
        poses.popPose();
    }

    private static void focus(PoseStack.Pose pose, MultiBufferSource buffers, Group core,
                              int color, float power, double seconds) {
        var out = buffers.getBuffer(RenderType.debugQuads());
        var matrix = pose.pose();
        int tint = ((color & 0x00fefefe) >>> 1) + 0x007f7f7f;
        for (int i = 0; i < 18; i++) {
            float t = (float) ((seconds * 1.48 + i / 18.0) % 1.0);
            double angle = i * 2.39996 + 3.7 * t + seconds * 2.4;
            float radius = 2 + 10 * (1 - t);
            float x = core.x() + (float) Math.cos(angle) * radius;
            float y = core.y() + (float) Math.sin(angle) * radius;
            float z = core.z() + (float) Math.sin(i * 1.72 + angle) * radius * .65F;
            float size = power * (.30F + .39F * (float) Math.sin(t * Math.PI));
            int rgba = (int) (230 * Math.sin(t * Math.PI)) << 24 | (i % 3 == 0 ? 0xffffff : tint);
            out.addVertex(matrix, x - size, y, z).setColor(rgba);
            out.addVertex(matrix, x, y + size, z).setColor(rgba);
            out.addVertex(matrix, x + size, y, z).setColor(rgba);
            out.addVertex(matrix, x, y - size, z).setColor(rgba);
        }
    }

    private static InteractionHand resolveHand(LivingEntity holder, ItemStack stack, boolean left, boolean firstPerson) {
        if (!firstPerson && !StaffHeldContext.vanillaArm()) {
            // YSM can bind the main item to its right locator even for a left-handed player.
            // Prefer identity for identical dual-wielded staves, then allow provider copies.
            ItemStack main = holder.getMainHandItem();
            ItemStack off = holder.getOffhandItem();
            if (stack == main) return InteractionHand.MAIN_HAND;
            if (stack == off) return InteractionHand.OFF_HAND;
            boolean matchesMain = ItemStack.isSameItemSameComponents(main, stack);
            boolean matchesOff = ItemStack.isSameItemSameComponents(off, stack);
            if (matchesMain != matchesOff) return matchesMain ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        }
        HumanoidArm arm = left ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        return arm == holder.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    private static void poseBatch(PoseStack poses, Batch batch, double seconds, float chant, float turn) {
        Group group = batch.group();
        poses.translate(group.x(), group.y(), group.z());
        // Blender +Z maps to Minecraft -Y. Reduce the angle before casting to float.
        poses.mulPose(Axis.YP.rotationDegrees((float) (-seconds * group.speed() % 360.0) + (batch.core() ? turn : 0)));
        if (batch.core()) {
            float pulse = 1 + chant * .09F;
            poses.scale(pulse, pulse, pulse);
        }
        poses.translate(-group.x(), -group.y(), -group.z());
    }

    private static boolean flatFaces(float[] vertices) {
        for (int face = 0; face < vertices.length; face += 32) {
            for (int i = face + 8; i < face + 32; i += 8) {
                if (vertices[i + 5] != vertices[face + 5] || vertices[i + 6] != vertices[face + 6]
                        || vertices[i + 7] != vertices[face + 7]) return false;
            }
        }
        return true;
    }

    private static StaffMesh load(ResourceManager resources, String id) {
        ResourceLocation path = ResourceLocation.fromNamespaceAndPath(
                ProgrammableStaff.MODID, "staff_meshes/" + id + ".json");
        try (Reader reader = resources.openAsReader(path)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            int format = root.get("format").getAsInt();
            if ((format != 1 && format != 2) || !root.get("id").getAsString().equals(id)) {
                throw new IOException("Unsupported mesh schema or staff ID");
            }
            Map<String, Group> groups = new HashMap<>();
            for (var entry : root.getAsJsonObject("groups").entrySet()) {
                JsonObject g = entry.getValue().getAsJsonObject();
                JsonArray p = g.getAsJsonArray("pivot");
                groups.put(entry.getKey(), new Group(p.get(0).getAsFloat(), p.get(1).getAsFloat(),
                        p.get(2).getAsFloat(), g.get("speed").getAsFloat()));
            }
            List<Batch> batches = new ArrayList<>();
            int count = 0;
            for (var value : root.getAsJsonArray("batches")) {
                JsonObject b = value.getAsJsonObject();
                String part = b.get("part").getAsString();
                Group group = groups.get(part);
                if (group == null) throw new IOException("Unknown animation group " + part);
                JsonArray data = b.getAsJsonArray("vertices");
                count += data.size();
                int stride = format == 1 ? 24 : 32;
                if (data.isEmpty() || data.size() % stride != 0 || count > 288000) {
                    throw new IOException("Invalid mesh face count");
                }
                float[] vertices = new float[data.size() / stride * 32];
                for (int i = 0; i < vertices.length; i++) {
                    // Legacy resource packs supply triangles. Duplicate C only once at load time.
                    int source = format == 2 ? i : i / 32 * 24 + (i % 32 < 24 ? i % 32 : i % 32 - 8);
                    vertices[i] = data.get(source).getAsFloat();
                    if (!Float.isFinite(vertices[i])) throw new IOException("Non-finite mesh vertex");
                }
                ResourceLocation texture = ResourceLocation.parse(b.get("texture").getAsString());
                boolean core = part.equals("core");
                boolean emissive = b.get("emissive").getAsBoolean();
                int color = (int) b.get("color").getAsLong();
                CoreGlow glow = core && emissive ? CoreGlow.from(vertices, color) : null;
                batches.add(new Batch(group, core, RenderType.entityCutoutNoCull(texture),
                        color, emissive, vertices, flatFaces(vertices), glow));
            }
            if (batches.isEmpty()) throw new IOException("Empty staff mesh");
            JsonObject cast = root.getAsJsonObject("cast");
            return new StaffMesh(List.copyOf(batches), batches.stream().filter(b -> b.glow() != null).toList(),
                    cast == null ? 180 : cast.get("turn").getAsFloat(),
                    cast == null ? 8 : cast.get("roll").getAsFloat(), GuiPose.fit(batches));
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Cannot load staff mesh " + path, exception);
        }
    }

    /** Frame the projected silhouette once per resource reload, including asymmetric crowns. */
    private record GuiPose(float scale, float centerX, float centerY) {
        // Undo GuiGraphics' Y flip and face the viewer, then use the gallery's idle view.
        private static final Quaternionf VIEW = Axis.XP.rotationDegrees(180)
                .mul(Axis.ZP.rotationDegrees(45))
                .mul(Axis.XP.rotationDegrees(-12))
                .mul(Axis.YP.rotationDegrees(30));

        static GuiPose fit(List<Batch> batches) {
            Vector3f point = new Vector3f();
            Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
            Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
            for (Batch batch : batches) {
                float[] v = batch.vertices();
                for (int i = 0; i < v.length; i += 8) {
                    point.set(v[i], v[i + 1], v[i + 2]).rotate(VIEW);
                    min.min(point);
                    max.max(point);
                }
            }
            float extent = Math.max(max.x - min.x, max.y - min.y);
            return new GuiPose(0.95F / Math.max(extent, 0.001F),
                    (min.x + max.x) * 0.5F, (min.y + max.y) * 0.5F);
        }

        void apply(PoseStack poses) {
            // Cancel ItemRenderer's half-block translation before fitting the 16 px slot.
            poses.translate(0.5F, 0.5F, 0.5F);
            poses.scale(scale, scale, scale);
            poses.translate(-centerX, -centerY, 0);
            poses.mulPose(VIEW);
        }
    }

    private record Group(float x, float y, float z, float speed) { }
    private record Batch(Group group, boolean core, RenderType renderType, int color,
                         boolean emissive, float[] vertices, boolean flat, CoreGlow glow) { }
    private record StaffMesh(List<Batch> batches, List<Batch> luminousCores, float turn, float roll, GuiPose gui) { }
}
