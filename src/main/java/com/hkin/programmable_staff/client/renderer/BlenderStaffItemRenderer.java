package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Draws the evaluated meshes exported from the editable Blender staff scenes.
 * Geometry, UVs, normals, materials and animation pivots come from that export;
 * this class deliberately does not recreate a second Java approximation.
 */
public final class BlenderStaffItemRenderer extends BlockEntityWithoutLevelRenderer {
    private final Map<String, StaffMesh> meshes = new HashMap<>();

    public BlenderStaffItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        // No vanilla baked entity layers are used. F3+T must invalidate our own cache.
        meshes.clear();
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                             MultiBufferSource buffers, int light, int overlay) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (context == ItemDisplayContext.GUI) {
            renderThumbnail(stack, id, poses, buffers, light);
            return;
        }
        StaffMesh mesh = meshes.computeIfAbsent(id, BlenderStaffItemRenderer::load);
        var mc = Minecraft.getInstance();
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        double seconds = mc.level == null ? 0 : (mc.level.getGameTime() + (double) partial) / 20.0;
        boolean firstPerson = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        boolean held = firstPerson || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var holder = StaffHeldContext.holder();
        var motion = StaffMotionCurve.IDLE;
        boolean charging = false;
        double chargeSeconds = 0;
        if (held && holder != null) {
            boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            var arm = left ? net.minecraft.world.entity.HumanoidArm.LEFT : net.minecraft.world.entity.HumanoidArm.RIGHT;
            var hand = arm == holder.getMainArm() ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND;
            motion = StaffMotionState.sample(holder, hand, partial);
            charging = holder.isUsingItem() && holder.getUsedItemHand() == hand
                    && holder.getUseItem().is(stack.getItem());
            if (charging) {
                chargeSeconds = (Math.max(0, holder.getTicksUsingItem() - 1 + (double) partial)) / 20.0;
            }
        }
        poses.pushPose();
        if (held) {
            // ItemRenderer first subtracts half a block. Place the actual leather-grip center at that origin.
            poses.translate(.5F, .5F, .5F);
            if (firstPerson) {
                // First person stays inside Minecraft's ordinary held-item pipeline, just like
                // a sword. Only the staff model rotates around its grip while charging; no
                // custom player arm is drawn here.
                float handSign = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1F : 1F;
                poses.mulPose(Axis.ZP.rotationDegrees(-handSign * (10 - 5 * motion.lift())));
                poses.mulPose(Axis.XP.rotationDegrees(-30 - 38 * motion.lift() - 3 * motion.thrust()));
                poses.mulPose(Axis.XP.rotationDegrees(180));
            } else if (!StaffHeldContext.vanillaArm()) {
                // A model provider's locator already supplies its own arm basis. Keep its
                // grip and rest orientation, then tilt the staff without replacing its rig.
                poses.mulPose(Axis.XP.rotationDegrees(-45 - 45 * motion.lift() - 3 * motion.thrust()));
                poses.mulPose(Axis.XP.rotationDegrees(180));
            } else {
                poses.mulPose(Axis.XP.rotationDegrees(-45 - 110 * motion.lift() - 6 * motion.thrust()));
                poses.mulPose(Axis.XP.rotationDegrees(180));
            }
            poses.scale(.58F / 16, .58F / 16, .58F / 16);
            poses.translate(0, -27.5F, 0);
        } else {
            poses.mulPose(Axis.XP.rotationDegrees(180));
            poses.mulPose(Axis.YP.rotationDegrees(-180));
            poses.translate(-.5F, 0, .5F);
            poses.scale(.95F / 16, .95F / 16, .95F / 16);
        }
        float chant = charging ? motion.charge() : 0;
        for (Batch batch : mesh.batches()) {
            poses.pushPose();
            poseBatch(poses, batch, batch.core() ? chargeSeconds : seconds, chant);
            VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                    buffers, batch.renderType(), false, stack.hasFoil());
            PoseStack.Pose pose = poses.last();
            float[] vertices = batch.vertices();
            int batchLight = batch.emissive() && (!batch.core() || charging) ? LightTexture.FULL_BRIGHT : light;
            // Entity buffers consume quads; ABC-C preserves the exact triangle and UVs.
            // Finish this buffer before requesting another material's consumer.
            for (int i = 0; i < vertices.length; i += 24) {
                vertex(consumer, pose, vertices, i, batch.color(), batchLight, overlay);
                vertex(consumer, pose, vertices, i + 8, batch.color(), batchLight, overlay);
                vertex(consumer, pose, vertices, i + 16, batch.color(), batchLight, overlay);
                vertex(consumer, pose, vertices, i + 16, batch.color(), batchLight, overlay);
            }
            poses.popPose();
        }
        if (charging) drawCoreGlow(mesh, poses, buffers, chargeSeconds, chant);
        poses.popPose();
    }

    private static void drawCoreGlow(StaffMesh mesh, PoseStack poses, MultiBufferSource buffers,
                                     double chargeSeconds, float chant) {
        for (Batch batch : mesh.luminousCores()) {
            poses.pushPose();
            poseBatch(poses, batch, chargeSeconds, chant);
            PoseStack.Pose pose = poses.last();
            CoreGlow glow = batch.glow();
            VertexConsumer facets = buffers.getBuffer(glow.surface());
            float[] vertices = batch.vertices();
            for (int i = 0; i < vertices.length; i += 24) {
                int tint = glow.faceColors()[i / 24];
                vertex(facets, pose, vertices, i, tint, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                vertex(facets, pose, vertices, i + 8, tint, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                vertex(facets, pose, vertices, i + 16, tint, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                vertex(facets, pose, vertices, i + 16, tint, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
            glow.drawHalo(pose, buffers, chant);
            poses.popPose();
        }
    }

    private static void poseBatch(PoseStack poses, Batch batch, double seconds, float chant) {
        Group group = batch.group();
        if (group.speed() == 0 && !batch.core()) return;
        poses.translate(group.x(), group.y(), group.z());
        // Blender +Z maps to Minecraft -Y. Reduce the angle before casting to float.
        poses.mulPose(Axis.YP.rotationDegrees((float) (-seconds * group.speed() % 360.0)));
        if (batch.core()) {
            float pulse = 1 + chant * (0.05F + 0.015F * (float) Math.sin(seconds * 10));
            poses.scale(pulse, pulse, pulse);
        }
        poses.translate(-group.x(), -group.y(), -group.z());
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float[] v, int i,
                               int color, int light, int overlay) {
        out.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(color)
                .setUv(v[i + 3], v[i + 4]).setOverlay(overlay).setLight(light)
                .setNormal(pose, v[i + 5], v[i + 6], v[i + 7]);
    }

    private static StaffMesh load(String id) {
        ResourceLocation path = ResourceLocation.fromNamespaceAndPath(
                ProgrammableStaff.MODID, "staff_meshes/" + id + ".json");
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(path)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.get("format").getAsInt() != 1 || !root.get("id").getAsString().equals(id)) {
                throw new IOException("Unsupported Blender mesh schema or staff ID");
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
                if (data.isEmpty() || data.size() % 24 != 0 || count > 288000) {
                    throw new IOException("Invalid mesh triangle count");
                }
                float[] vertices = new float[data.size()];
                for (int i = 0; i < vertices.length; i++) {
                    vertices[i] = data.get(i).getAsFloat();
                    if (!Float.isFinite(vertices[i])) throw new IOException("Non-finite mesh vertex");
                }
                ResourceLocation texture = ResourceLocation.parse(b.get("texture").getAsString());
                boolean core = part.equals("core");
                boolean emissive = b.get("emissive").getAsBoolean();
                int color = (int) b.get("color").getAsLong();
                CoreGlow glow = core && emissive ? CoreGlow.from(vertices, color, texture) : null;
                batches.add(new Batch(group, core, RenderType.entityCutoutNoCull(texture),
                        color, emissive, vertices, glow));
            }
            if (batches.isEmpty()) throw new IOException("Empty staff mesh");
            return new StaffMesh(List.copyOf(batches), batches.stream().filter(b -> b.glow() != null).toList());
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Cannot load Blender staff mesh " + path, exception);
        }
    }

    private static boolean isMaterialStaff(String id) {
        return id.startsWith("material_staff_") || id.equals("sorcerer_staff")
                || id.equals("expert_staff") || id.equals("master_staff");
    }

    private static void renderThumbnail(ItemStack stack, String id, PoseStack poses,
                                        MultiBufferSource buffers, int light) {
        String name = isMaterialStaff(id) ? "material_staff/" + id
                : (id.equals("apprentice_staff_v2") ? "apprentice_staff" : id) + "_thumbnail";
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
                ProgrammableStaff.MODID, "textures/item/" + name + ".png");
        poses.pushPose();
        poses.translate(0.5F, 0.5F, 0.5F);
        poses.scale(1.05F, 1.05F, 1);
        poses.translate(-0.5F, -0.5F, 0);
        VertexConsumer out = ItemRenderer.getFoilBufferDirect(
                buffers, NeoForgeRenderTypes.getUnlitTranslucent(texture, false), false, stack.hasFoil());
        PoseStack.Pose pose = poses.last();
        thumbnailVertex(out, pose, light, 0, 0, 0, 1);
        thumbnailVertex(out, pose, light, 1, 0, 1, 1);
        thumbnailVertex(out, pose, light, 1, 1, 1, 0);
        thumbnailVertex(out, pose, light, 0, 1, 0, 0);
        poses.popPose();
    }

    private static void thumbnailVertex(VertexConsumer out, PoseStack.Pose pose, int light,
                                         float x, float y, float u, float v) {
        out.addVertex(pose, x, y, 0).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
    }

    private record Group(float x, float y, float z, float speed) { }
    private record Batch(Group group, boolean core, RenderType renderType, int color,
                         boolean emissive, float[] vertices, CoreGlow glow) { }
    private record StaffMesh(List<Batch> batches, List<Batch> luminousCores) { }
}
