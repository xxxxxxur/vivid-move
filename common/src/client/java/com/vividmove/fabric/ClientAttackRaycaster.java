package com.vividmove.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** A literal horizontal fan of rays emitted from the player's view. */
public final class ClientAttackRaycaster {
    private static volatile DebugSnapshot debug = new DebugSnapshot(List.of());

    private ClientAttackRaycaster() {}

    public static TraceResult trace(Minecraft client, float range, float arcDegrees, int maxTargets) {
        if (client.level == null || client.player == null) {
            return new TraceResult(new int[0], new int[0], new double[0]);
        }
        Vec3 start = client.player.getEyePosition(1.0F);
        Vec3 centerDirection = client.player.getViewVector(1.0F).normalize();
        int rayCount = Math.clamp((int) Math.ceil(arcDegrees / 3.0F) + 1, 3, 61);
        AABB broadPhase = client.player.getBoundingBox().inflate(range + 1.0);
        List<Entity> entities = client.level.getEntities(client.player, broadPhase,
                entity -> entity != client.player && entity.isAlive() && !entity.isSpectator() && entity.isPickable());
        LinkedHashMap<Integer, RayHit> uniqueHits = new LinkedHashMap<>();
        List<DebugShape> shapes = new ArrayList<>(rayCount + maxTargets);

        for (int index = 0; index < rayCount; index++) {
            float progress = rayCount == 1 ? 0.5F : index / (float) (rayCount - 1);
            float angle = (progress - 0.5F) * arcDegrees;
            // Taper the fan towards both edges. The centre ray keeps the full
            // entity reach while the two outermost rays reach 72% of it.
            float edge = Math.abs(progress * 2.0F - 1.0F);
            float rayRange = range * (1.0F - 0.28F * edge * edge);
            Vec3 direction = centerDirection.yRot((float) Math.toRadians(angle)).normalize();
            Vec3 intendedEnd = start.add(direction.scale(rayRange));
            HitResult blockHit = client.level.clip(new ClipContext(start, intendedEnd,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
            Vec3 rayEnd = blockHit.getType() == HitResult.Type.MISS ? intendedEnd : blockHit.getLocation();

            List<RayHit> rayHits = new ArrayList<>();
            for (Entity entity : entities) {
                Optional<Vec3> intersection = entity.getBoundingBox().inflate(0.3).clip(start, rayEnd);
                if (intersection.isEmpty()) continue;
                double distance = start.distanceToSqr(intersection.get());
                rayHits.add(new RayHit(entity, intersection.get(), distance, 0));
            }
            rayHits.sort(Comparator.comparingDouble(RayHit::distanceSquared));
            for (int depth = 0; depth < rayHits.size(); depth++) {
                RayHit raw = rayHits.get(depth);
                RayHit hit = new RayHit(raw.entity, raw.position, raw.distanceSquared, depth);
                RayHit old = uniqueHits.get(hit.entity.getId());
                if (old == null || hit.penetrationDepth < old.penetrationDepth
                        || hit.penetrationDepth == old.penetrationDepth && hit.distanceSquared < old.distanceSquared) {
                    uniqueHits.put(hit.entity.getId(), hit);
                }
            }
            shapes.add(line(start, rayEnd, rayHits.isEmpty() ? 0.15F : 0.1F,
                    rayHits.isEmpty() ? 0.55F : 1.0F, rayHits.isEmpty() ? 1.0F : 0.1F));
        }

        List<RayHit> selected = uniqueHits.values().stream()
                .sorted(Comparator.comparingDouble(RayHit::distanceSquared))
                .limit(Math.max(1, maxTargets))
                .toList();
        for (RayHit hit : selected) {
            shapes.add(new DebugShape(hit.entity.getBoundingBox().inflate(0.03), null, null, 0.1F, 1.0F, 0.1F));
        }
        debug = new DebugSnapshot(List.copyOf(shapes));
        return new TraceResult(selected.stream().mapToInt(hit -> hit.entity.getId()).toArray(),
                selected.stream().mapToInt(RayHit::penetrationDepth).toArray(),
                selected.stream().flatMapToDouble(hit -> java.util.stream.DoubleStream.of(
                        hit.position.x, hit.position.y, hit.position.z)).toArray());
    }

    public static DebugSnapshot debugSnapshot() { return debug; }
    public record DebugSnapshot(List<DebugShape> shapes) {}
    public record DebugShape(AABB box, Vec3 from, Vec3 to, float red, float green, float blue) {}
    public record TraceResult(int[] entityIds, int[] penetrationDepths, double[] hitPositions) {}
    private record RayHit(Entity entity, Vec3 position, double distanceSquared, int penetrationDepth) {}

    private static DebugShape line(Vec3 from, Vec3 to, float red, float green, float blue) {
        return new DebugShape(null, from, to, red, green, blue);
    }
}
