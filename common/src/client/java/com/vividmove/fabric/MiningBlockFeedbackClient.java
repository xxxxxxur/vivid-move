package com.vividmove.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Drives block feedback from the current tool or hand animation’s contact frame. */
public final class MiningBlockFeedbackClient {
    // Chunk meshes are compiled off-thread on 1.21.1. These fields must be
    // visible to that worker or it can rebuild the section with the old block.
    private static volatile BlockPos target;
    private static volatile boolean completing;
    private static volatile boolean hideObserved;
    private static volatile boolean restoring;
    private static volatile boolean restorationObserved;
    private static int pulseTicks;
    private static int completionTicks;
    private static int targetGraceTicks;
    private static int restoreReadyTicks;
    private static Vec3 miningDirection = Vec3.ZERO;
    private static Vec3 hitPoint = new Vec3(0.5D, 0.5D, 0.5D);
    private static BlockState renderedState;
    private static UseBounce useBounce = UseBounce.NONE;
    private static BlockPos instantBreakProbe;
    private static BlockState instantBreakProbeState;
    private static final Map<BlockPos, RetiringBlock> RETIRING = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> REPLACEMENT_PASS = ThreadLocal.withInitial(() -> false);

    private MiningBlockFeedbackClient() {}

    /** Only ordinary terrain models can be replaced without losing another renderer's content. */
    public static boolean supportsReplacement(BlockState state) {
        return state != null && !state.isAir() && state.getRenderShape() == RenderShape.MODEL
                && !state.hasBlockEntity();
    }

    static boolean isBlockHit(HitResult hit) {
        // A raycast miss is also a BlockHitResult; instanceof alone accepts
        // empty space and fluids at the miss endpoint as a mining target.
        return hit instanceof BlockHitResult && hit.getType() == HitResult.Type.BLOCK;
    }

    private static BlockHitResult miningHit(Minecraft client) {
        if (client.player == null || client.level == null || client.gameMode == null
                || !isBlockHit(client.hitResult)) return null;
        BlockHitResult hit = (BlockHitResult) client.hitResult;
        BlockPos pos = hit.getBlockPos();
        BlockState state = client.level.getBlockState(pos);
        if (!supportsReplacement(state) || client.gameMode.getPlayerMode() == net.minecraft.world.level.GameType.SPECTATOR
                || !client.level.getWorldBorder().isWithinBounds(pos)
                || client.player.blockActionRestricted(client.level, pos, client.gameMode.getPlayerMode())
                || !client.player.getMainHandItem().getItem().canAttackBlock(state, client.level, pos, client.player)
                || !client.gameMode.getPlayerMode().isCreative() && state.getDestroySpeed(client.level, pos) < 0.0F) {
            return null;
        }
        return hit;
    }

    static float contactResistance(net.minecraft.client.player.AbstractClientPlayer player) {
        Minecraft client = Minecraft.getInstance();
        if (player != client.player || !VividMoveClientConfig.miningFeedback()
                || !(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return 0;
        BlockState block = player.level().getBlockState(hit.getBlockPos());
        if (block.isAir()) return 0;
        if (block.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)) return 1.25F;
        if (block.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE)) return .78F;
        return .45F;
    }

    public static void attackStarted(Minecraft client) {
        if (!VividMoveClientConfig.miningFeedback() || VividMoveClientConfig.miningFeedbackStrength() <= 0.0F) return;
        BlockHitResult hit = miningHit(client);
        if (hit == null) return;
        BlockState state = client.level.getBlockState(hit.getBlockPos());
        // A new press starts a stroke. Holding the button lets the same loop continue.
        VividMoveAnimations.startMiningGesture(client.player);
        if (target != null && !target.equals(hit.getBlockPos())) retireCurrent(client);
        target = hit.getBlockPos().immutable();
        useBounce = UseBounce.NONE;
        renderedState = state;
        miningDirection = client.player.getLookAngle().normalize();
        hitPoint = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));
        pulseTicks = 0;
        completionTicks = 0;
        completing = false;
        restoring = false;
        restorationObserved = false;
        restoreReadyTicks = 0;
        hideObserved = false;
        targetGraceTicks = 8;
        markSectionDirty(client, target);
    }

    public static void attackFinished(Minecraft client) {
        BlockPos attacked = target;
        if (attacked == null || client.player == null || client.level == null) return;
        if (renderedState != null && !renderedState.isAir()
                && client.level.getBlockState(attacked).isAir()) {
            // Creative mode and sufficiently fast tools can destroy the block
            // inside Minecraft#startAttack, before isDestroying ever becomes
            // true. Start the authored break gesture in that same call.
            VividMoveAnimations.startBlockBrokenGesture(client.player);
            completing = true;
            completionTicks = 8;
            pulseTicks = 0;
        }
    }

    public static void startBlockUseBounce(Minecraft client, BlockPos pos, BlockState state,
                                           net.minecraft.world.item.ItemStack tool) {
        if (!VividMoveClientConfig.miningFeedback() || VividMoveClientConfig.miningFeedbackStrength() <= 0.0F
                || !supportsReplacement(state) || client.levelRenderer == null) return;
        UseBounce kind = tool.getItem() instanceof net.minecraft.world.item.AxeItem ? UseBounce.SHRINK
                : tool.getItem() instanceof net.minecraft.world.item.ShovelItem
                || tool.getItem() instanceof net.minecraft.world.item.HoeItem ? UseBounce.COMPRESS : UseBounce.NONE;
        if (kind == UseBounce.NONE) return;
        if (target != null && renderedState != null && !target.equals(pos)) retireCurrent(client);
        target = pos.immutable();
        renderedState = state;
        useBounce = kind;
        miningDirection = Vec3.ZERO;
        hitPoint = new Vec3(0.5D, 0.5D, 0.5D);
        pulseTicks = 6;
        completionTicks = 0;
        completing = false;
        restoring = false;
        restorationObserved = false;
        restoreReadyTicks = 0;
        hideObserved = false;
        markSectionDirty(client, target);
    }

    public static void beginInstantBreakProbe(Minecraft client) {
        instantBreakProbe = null;
        instantBreakProbeState = null;
        BlockHitResult hit = miningHit(client);
        if (hit == null) return;
        BlockState state = client.level.getBlockState(hit.getBlockPos());
        // Block-entity renderers and replacement meshes do not share a stable
        // pose lifetime. Never retrigger their break reaction from the held
        // attack loop, which was the source of the rapid limb twitch.
        instantBreakProbe = hit.getBlockPos().immutable();
        instantBreakProbeState = state;
    }

    public static void finishInstantBreakProbe(Minecraft client) {
        BlockPos probe = instantBreakProbe;
        BlockState before = instantBreakProbeState;
        instantBreakProbe = null;
        instantBreakProbeState = null;
        if (probe == null || before == null || client.player == null || client.level == null) return;
        if (client.level.getBlockState(probe).isAir()) {
            VividMoveAnimations.startBlockBrokenGesture(client.player);
        }
    }

    public static void tick(Minecraft client) {
        // World updates can replace the old voxel while an impact is fading.
        // Release ownership before a compiler can hide the new block entity.
        if (target != null && !completing && client.level != null) {
            BlockState current = client.level.getBlockState(target);
            if (!current.isAir() && !supportsReplacement(current)) {
                BlockPos previous = target;
                target = null;
                renderedState = null;
                pulseTicks = 0;
                restoring = false;
                restorationObserved = false;
                restoreReadyTicks = 0;
                hideObserved = false;
                markSectionDirty(client, previous);
            }
        }
        tickRetiring(client);
        if (!VividMoveClientConfig.miningFeedback() || VividMoveClientConfig.miningFeedbackStrength() <= 0.0F) {
            target = null; renderedState = null; useBounce = UseBounce.NONE;
            completing = false; pulseTicks = 0; completionTicks = 0;
            restoring = false; restorationObserved = false; restoreReadyTicks = 0;
            hideObserved = false; targetGraceTicks = 0;
            RETIRING.clear();
            return;
        }
        BlockHitResult eligibleHit = miningHit(client);
        boolean mining = eligibleHit != null && client.gameMode.isDestroying();
        if (!completing && target != null && client.level != null && client.level.getBlockState(target).isAir()
                && renderedState != null && !renderedState.isAir()) {
            completionTicks = 8;
            completing = true;
            pulseTicks = 0;
            VividMoveAnimations.startBlockBrokenGesture(client.player);
        }
        if (completing) {
            // A held attack may already be aimed at the next block while the old
            // block's short shrink is finishing. Do not let that visual tail
            // swallow the next mining gesture.
            if (mining) {
                BlockPos next = eligibleHit.getBlockPos();
                BlockState nextState = client.level.getBlockState(next);
                if (!next.equals(target)) {
                    target = next.immutable();
                    renderedState = nextState;
                    miningDirection = client.player.getLookAngle().normalize();
                    BlockHitResult nextHit = (BlockHitResult) client.hitResult;
                    hitPoint = nextHit.getLocation().subtract(Vec3.atLowerCornerOf(next));
                    pulseTicks = 0;
                    completionTicks = 0;
                    completing = false;
                    hideObserved = false;
                    targetGraceTicks = 8;
                    markSectionDirty(client, target);
                    return;
                }
            }
            if (completionTicks > 0) completionTicks--;
            if (completionTicks <= 0) {
                BlockPos completedTarget = target;
                target = null;
                renderedState = null;
                completing = false;
                hideObserved = false;
                // 1.21.11 may finish a section compile while the completion
                // tail still substitutes an invisible state. Queue one final
                // compile after releasing ownership so the real world state
                // (normally air) is guaranteed to reach the uploaded mesh.
                markSectionDirty(client, completedTarget);
            }
            return;
        }
        if (!mining) {
            if (target == null && restoring) {
                restoring = false;
                restorationObserved = false;
                restoreReadyTicks = 0;
            }
            // Finish the current impact curve after the button is released;
            // restoring the cached chunk immediately visibly cuts the shake.
            if (target != null && pulseTicks > 0) {
                pulseTicks--;
                return;
            }
            if (target != null && client.levelRenderer != null && !restoring) {
                // Stop suppressing the chunk copy, but keep drawing the
                // transformed replacement until a chunk compiler confirms it
                // has consumed the real state again.
                restoring = true;
                restorationObserved = false;
                restoreReadyTicks = 0;
                markSectionDirty(client, target);
                return;
            }
            if (restoring && !restorationObserved) {
                markSectionDirty(client, target);
                return;
            }
            // Compilation and render-thread upload are separate stages. Keep
            // the replacement for a few ticks after compilation observed the
            // real block, preventing a one-frame hole before GPU upload.
            if (restoring && restoreReadyTicks++ < 3) return;
            target = null;
            renderedState = null;
            useBounce = UseBounce.NONE;
            completing = false;
            hideObserved = false;
            restoring = false;
            restorationObserved = false;
            restoreReadyTicks = 0;
            pulseTicks = 0;
            targetGraceTicks = 0;
            return;
        }
        BlockPos hitPos = eligibleHit.getBlockPos();
        if (restoring && hitPos.equals(target)) {
            // The button was pressed again before the asynchronous restore
            // finished. Resume ownership without clearing the replacement.
            restoring = false;
            restorationObserved = false;
            restoreReadyTicks = 0;
            hideObserved = false;
            markSectionDirty(client, target);
        }
        if (!hitPos.equals(target)) {
            if (target != null && renderedState != null) retireCurrent(client);
            target = hitPos.immutable();
            hideObserved = false;
            restoring = false;
            restorationObserved = false;
            restoreReadyTicks = 0;
            BlockHitResult currentHit = (BlockHitResult) client.hitResult;
            hitPoint = currentHit.getLocation().subtract(Vec3.atLowerCornerOf(hitPos));
            pulseTicks = 0;
            markSectionDirty(client, target);
            targetGraceTicks = 8;
        }
        renderedState = client.level.getBlockState(target);
        // Eligibility was checked before publishing target or dirtying a
        // section. Excluded blocks must never disappear from the chunk mesh,
        // even for one asynchronous compile during a target handoff.
        // setSectionDirty only queues compilation. Keep requesting it until the
        // vanilla ModelBlockRenderer actually observes and omits the target.
        if (!hideObserved) markSectionDirty(client, target);
        miningDirection = client.player.getLookAngle().normalize();
        BlockHitResult currentHit = (BlockHitResult) client.hitResult;
        hitPoint = currentHit.getLocation().subtract(Vec3.atLowerCornerOf(target));
        if (VividMoveAnimations.miningImpact(client.player)) pulseTicks = 5;
        else if (pulseTicks > 0) pulseTicks--;
    }

    public static BlockPos target() { return target; }
    public static boolean shouldHide(BlockPos pos) {
        return shouldHide(pos.getX(), pos.getY(), pos.getZ(), false);
    }

    public static boolean shouldHide(int x, int y, int z) {
        return shouldHide(x, y, z, false);
    }

    /** 1.21.11 keeps the cached original hidden throughout the shrink tail. */
    public static boolean shouldHideModern(BlockPos pos) {
        return shouldHide(pos.getX(), pos.getY(), pos.getZ(), true);
    }

    /** Allocation-free counterpart used by Sodium's LevelSlice. */
    public static boolean shouldHideModern(int x, int y, int z) {
        return shouldHide(x, y, z, true);
    }

    private static boolean shouldHide(int x, int y, int z, boolean hideDuringCompletion) {
        if (REPLACEMENT_PASS.get()) return false;
        if (WireAndRailMotion.hidden(x, y, z)) return true;
        // The mesh compiler runs off-thread. Read the volatile reference once;
        // the client tick may clear target between two separate field reads.
        BlockPos hiddenTarget = target;
        boolean matches = hiddenTarget != null && hiddenTarget.getX() == x
                && hiddenTarget.getY() == y && hiddenTarget.getZ() == z;
        // Retiring blocks are normally only a handful of entries. Avoid a new
        // BlockPos allocation on every Sodium world-slice lookup; scan only
        // while retirement is actually active.
        boolean hideRetiring = false;
        if (!RETIRING.isEmpty()) {
            for (var entry : RETIRING.entrySet()) {
                BlockPos pos = entry.getKey();
                if (pos.getX() == x && pos.getY() == y && pos.getZ() == z) {
                    RetiringBlock retired = entry.getValue();
                    if (retired.restoring) retired.restorationObserved = true;
                    else {
                        retired.observed = true;
                        hideRetiring = true;
                    }
                    break;
                }
            }
        }
        if (matches && restoring) restorationObserved = true;
        boolean hide = matches && (hideDuringCompletion || !completing) && !restoring;
        if (hide) hideObserved = true;
        return hide || hideRetiring;
    }

    public static void beginReplacementPass() { REPLACEMENT_PASS.set(true); }
    public static void endReplacementPass() { REPLACEMENT_PASS.remove(); }

    static void markSectionDirty(Minecraft client, BlockPos pos) {
        // The render worker can finish a restore between the tick's state
        // checks and this call. Treat an already-retired target as complete
        // instead of dereferencing the cleared volatile position.
        if (client == null || client.levelRenderer == null || pos == null) return;
        // The boolean overload asks the dispatcher to rebuild immediately;
        // without it the old mesh can remain visible for the entire short mine.
        ((com.vividmove.fabric.mixin.LevelRendererInvoker) client.levelRenderer)
                .vividMove$setSectionDirtyImmediately(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4, true);
    }
    /** Give the last visible size to the matched drop. Finish the usual section cleanup on the next tick. */
    static float handOffToDrop(BlockPos pos) {
        if (!completing || !pos.equals(target) || renderedState == null) return 0;
        float scale = Math.clamp(completionScale(0), .25F, 1);
        renderedState = null;
        completionTicks = 0;
        return scale;
    }

    public static BlockState renderedState() { return renderedState; }
    public static java.util.List<RetiringSnapshot> retiringBlocks() {
        return RETIRING.entrySet().stream().map(entry -> new RetiringSnapshot(
                entry.getKey(), entry.getValue().state, entry.getValue().direction,
                entry.getValue().hitPoint)).toList();
    }

    private static void retireCurrent(Minecraft client) {
        if (target == null || !supportsReplacement(renderedState)) return;
        RETIRING.put(target, new RetiringBlock(renderedState, miningDirection, hitPoint));
        markSectionDirty(client, target);
    }

    private static void tickRetiring(Minecraft client) {
        RETIRING.entrySet().removeIf(entry -> {
            RetiringBlock retired = entry.getValue();
            if (client.level != null) {
                BlockState current = client.level.getBlockState(entry.getKey());
                if (current.isAir() || !supportsReplacement(current)) {
                    retired.restoring = true;
                    markSectionDirty(client, entry.getKey());
                    return true;
                }
            }
            if (!retired.observed) {
                markSectionDirty(client, entry.getKey());
                return false;
            }
            if (!retired.restoring) {
                // Stop suppressing this old target and explicitly queue the
                // second compile that restores its real mesh. Previously the
                // entry simply expired after observing the hidden compile,
                // leaving some rapidly switched blocks absent indefinitely.
                retired.restoring = true;
                markSectionDirty(client, entry.getKey());
                return false;
            }
            if (!retired.restorationObserved) {
                markSectionDirty(client, entry.getKey());
                return false;
            }
            return ++retired.readyTicks > 3;
        });
    }

    public static java.util.List<RetiringSnapshot> additionalBlocks(net.minecraft.client.multiplayer.ClientLevel world,
                                                                     float partialTick) {
        var oldBlocks = retiringBlocks();
        if (WireAndRailMotion.idle() || world == null) return oldBlocks;
        var result = new java.util.ArrayList<>(oldBlocks);
        WireAndRailMotion.appendHooks(result, world, partialTick);
        return result;
    }

    public record RetiringSnapshot(BlockPos pos, BlockState state, Vec3 direction, Vec3 hitPoint,
                                   org.joml.Matrix4f localTransform) {
        public RetiringSnapshot(BlockPos pos, BlockState state, Vec3 direction, Vec3 hitPoint) {
            this(pos, state, direction, hitPoint, null);
        }
    }

    private static final class RetiringBlock {
        final BlockState state;
        final Vec3 direction;
        final Vec3 hitPoint;
        volatile boolean observed;
        volatile boolean restorationObserved;
        volatile boolean restoring;
        int readyTicks;
        RetiringBlock(BlockState state, Vec3 direction, Vec3 hitPoint) {
            this.state = state; this.direction = direction; this.hitPoint = hitPoint;
        }
    }

    /** Invisible compile-time stand-in that preserves solid-neighbor AO. */
    public static BlockState hiddenCompilationState() {
        BlockState state = renderedState;
        return state != null && state.canOcclude()
                ? net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState()
                : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    }

    public static Vec3 miningDirection() { return miningDirection; }
    public static Vec3 hitPoint() { return hitPoint; }

    public static int averageNeighborLight(net.minecraft.client.multiplayer.ClientLevel level, BlockPos pos) {
        int block = 0, sky = 0;
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
            int packed = net.minecraft.client.renderer.LevelRenderer.getLightColor(level, pos.relative(direction));
            block = Math.max(block, net.minecraft.client.renderer.LightTexture.block(packed));
            sky = Math.max(sky, net.minecraft.client.renderer.LightTexture.sky(packed));
        }
        return net.minecraft.client.renderer.LightTexture.pack(block, sky);
    }

    public static float amplitude(float partialTick) {
        if (pulseTicks <= 0) return 0.0F;
        float age = 5.0F - (pulseTicks - partialTick);
        float progress = net.minecraft.util.Mth.clamp(age / 5.0F, 0.0F, 1.0F);
        if (useBounce == UseBounce.NONE) {
            // Peak at contact, then dissipate over the recoil instead of peaking mid-lift.
            float decay = 1.0F - progress;
            return decay * decay * VividMoveClientConfig.miningFeedbackStrength();
        }
        return (float) Math.sin(progress * Math.PI) * (1.0F - progress * 0.35F)
                * VividMoveClientConfig.miningFeedbackStrength();
    }

    public static float completionScale(float partialTick) {
        if (completionTicks <= 0) return 1.0F;
        float age = 8.0F - (completionTicks - partialTick);
        float progress = net.minecraft.util.Mth.clamp(age / 8.0F, 0.0F, 1.0F);
        float eased = progress * progress * (3.0F - 2.0F * progress);
        // Start below full size so even a one-frame instant break visibly shrinks.
        float authored = (1.0F - eased) * 0.86F;
        return 1.0F + (authored - 1.0F) * VividMoveClientConfig.miningFeedbackStrength();
    }

    public static float blockUseScaleX(float partialTick) {
        float wave = amplitude(partialTick);
        return useBounce == UseBounce.SHRINK ? 1.0F - wave * 0.12F : 1.0F;
    }

    public static float blockUseScaleY(float partialTick) {
        float wave = amplitude(partialTick);
        return useBounce == UseBounce.COMPRESS ? 1.0F - wave * 0.14F
                : useBounce == UseBounce.SHRINK ? 1.0F - wave * 0.12F : 1.0F;
    }

    private enum UseBounce { NONE, SHRINK, COMPRESS }
}
