package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Draw the two atlas sprites as adjacent horizontal runs. No section rebuild or depth mask. */
public final class BlockSurfaceRenderer {
    private static final Direction[] FACES = Direction.values();
    private static final float BIAS = .0012F;

    private BlockSurfaceRenderer() {}

    public static List<Patch> extract(Minecraft client, Vec3 camera, float partial) {
        var active = BlockSurfaceMotion.active();
        if (active.isEmpty() || client.level == null) return List.of();
        TextureAtlas atlas = client.getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        List<Patch> patches = new ArrayList<>();
        float now = WorldMotionClient.time(partial);
        for (var entry : active.entrySet()) {
            BlockPos pos = entry.getKey();
            var change = entry.getValue();
            float progress = change.progress(now);
            if (progress >= 1 || pos.equals(MiningBlockFeedbackClient.target())) continue;
            Vec3 base = Vec3.atLowerCornerOf(pos).subtract(camera);
            if (base.lengthSqr() > 40 * 40) continue;
            TextureAtlasSprite old = sprite(atlas, change.before(), change.anvil());
            TextureAtlasSprite next = change.shatter() ? old : sprite(atlas, change.after(), change.anvil());
            Direction facing = change.anvil() ? change.before().getValue(AnvilBlock.FACING) : Direction.NORTH;
            for (Direction face : FACES) {
                if (change.anvil() && face != Direction.UP) continue;
                double fromEye = (base.x + .5) * face.getStepX() + (base.y + .5) * face.getStepY()
                        + (base.z + .5) * face.getStepZ();
                if (fromEye >= -.5 && !change.shatter()) continue;
                BlockPos side = pos.relative(face);
                int light = client.level.getBrightness(LightLayer.BLOCK, side) << 4
                        | client.level.getBrightness(LightLayer.SKY, side) << 20;
                float shade = switch (face) {
                    case UP -> 1;
                    case DOWN -> .5F;
                    case NORTH, SOUTH -> .8F;
                    case EAST, WEST -> .6F;
                };
                int color = 0xff000000 | Math.round(shade * 255) * 0x010101;
                if (change.shatter()) {
                    fragments(patches, base, facing, old, light, color, progress);
                    break;
                }
                int first = change.anvil() ? 3 : 0;
                int end = 16 - first;
                var point = new Vector3f();
                for (int row = 0; row < 16; row++) {
                    int start = first;
                    TextureAtlasSprite selected = null;
                    for (int column = first; column <= end; column++) {
                        TextureAtlasSprite current = null;
                        if (column < end) {
                            float u = (column + .5F) / 16;
                            float v = (row + .5F) / 16;
                            coordinates(point, face, facing, u, v, 0);
                            float arrival = change.anvil() ? fractureTime(u, v)
                                    : BlockSurfaceMotion.distanceToWater(change.wetFaces(), point.x, point.y, point.z);
                            // A one-texel irregular edge stays fixed in world space.
                            float grain = ((column * 37 + row * 17 + column * row * 7) & 15) / 15F;
                            float threshold = arrival * .92F + grain * .08F;
                            current = progress >= threshold ? next : old;
                        }
                        if (current == selected) continue;
                        if (selected != null) {
                            patches.add(new Patch(base, face, facing, selected, light, color,
                                    start, row, column, row + 1, 0));
                        }
                        selected = current;
                        start = column;
                    }
                }
            }
        }
        return List.copyOf(patches);
    }

    private static TextureAtlasSprite sprite(TextureAtlas atlas, BlockState state, boolean anvil) {
        var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = "block/" + key.getPath() + (anvil ? "_top" : "");
        return atlas.getSprite(ResourceLocation.fromNamespaceAndPath(key.getNamespace(), path));
    }

    // The top of the vanilla anvil is 10 by 16 texels. Reveal the actual next
    // damage texture from the middle outwards, with a longer run down its spine.
    static float fractureTime(float u, float v) {
        float across = Math.abs(u - .5F) * 2.6F;
        float along = Math.abs(v - .5F) * 1.75F;
        return Math.min(.99F, Math.max(across, along) + .18F * Math.min(across, along));
    }

    private static void fragments(List<Patch> patches, Vec3 base, Direction facing,
                                  TextureAtlasSprite sprite, int light, int color, float t) {
        for (int y = 0; y < 16; y += 4) {
            for (int x = 3; x < 13; x += 5) {
                Vector3f center = coordinates(new Vector3f(), Direction.UP, facing,
                        (x + 2.5F) / 16, (y + 2) / 16F, 0);
                float lift = .29F * t - 1.16F * t * t;
                Vec3 offset = base.add((center.x - .5F) * t * .84, lift, (center.z - .5F) * t * .84);
                patches.add(new Patch(offset, Direction.UP, facing, sprite, light, color,
                        x, y, x + 5, y + 4, t));
            }
        }
    }

    static Vector3f coordinates(Vector3f out, Direction face, Direction facing, float u, float v, float bias) {
        return switch (face) {
            case UP -> switch (facing) {
                case EAST -> out.set(1 - v, 1 + bias, u);
                case SOUTH -> out.set(1 - u, 1 + bias, 1 - v);
                case WEST -> out.set(v, 1 + bias, 1 - u);
                default -> out.set(u, 1 + bias, v);
            };
            case DOWN -> out.set(u, -bias, 1 - v);
            case NORTH -> out.set(1 - u, 1 - v, -bias);
            case SOUTH -> out.set(u, 1 - v, 1 + bias);
            case WEST -> out.set(-bias, 1 - v, u);
            case EAST -> out.set(1 + bias, 1 - v, 1 - u);
        };
    }

    public record Patch(Vec3 base, Direction face, Direction facing, TextureAtlasSprite sprite,
                        int light, int color, int x0, int y0, int x1, int y1, float shrink) {
        private void vertex(PoseStack.Pose pose, VertexConsumer out, Vector3f point, int x, int y) {
            float u = (x + ((x0 + x1) * .5F - x) * shrink) / 16;
            float v = (y + ((y0 + y1) * .5F - y) * shrink) / 16;
            coordinates(point, face, facing, u, v, BIAS);
            out.addVertex(pose.pose(), (float) base.x + point.x, (float) base.y + point.y, (float) base.z + point.z)
                    .setColor(color).setUv(sprite.getU(x / 16F), sprite.getV(y / 16F))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose, face.getStepX(), face.getStepY(), face.getStepZ());
        }
    }

    public static void draw(List<Patch> patches, PoseStack.Pose pose, VertexConsumer out) {
        var point = new Vector3f();
        for (Patch patch : patches) {
            patch.vertex(pose, out, point, patch.x0, patch.y0);
            patch.vertex(pose, out, point, patch.x0, patch.y1);
            patch.vertex(pose, out, point, patch.x1, patch.y1);
            patch.vertex(pose, out, point, patch.x1, patch.y0);
        }
    }
}
