package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.lang.reflect.Proxy;
import java.lang.reflect.InvocationHandler;
import java.util.ArrayList;
import java.util.List;

/** Runs the actual submission code with a recording collector; no graphics device or world required. */
public final class MiningBlockFeedbackTest {
    private static int checks;

    public static void main(String[] args) {
        // NeoForge's registry bootstrap requires an active FML loader. Run the
        // shared terrain-world fixture on Fabric; both loaders test the actual
        // frozen-lighting and submission code below without a game launch.
        if (args.length == 0 || !args[0].equals("neoforge")) {
            net.minecraft.SharedConstants.tryDetectVersion();
            net.minecraft.server.Bootstrap.bootStrap();
            testTargetEligibility();
            testAmbientOcclusion();
        }
        Vec3 center = new Vec3(0.5, 0.5, 0.5);
        Vec3 relative = new Vec3(2, -1, 4);
        Matrix4f rest = MiningBlockTransform.create(relative, Vec3.ZERO, center, 0, 1, 1, 1);
        check(rest.transformPosition(new Vector3f(0.5F)).equals(new Vector3f(2.5F, -0.5F, 4.5F), 0.00001F),
                "rest pose keeps the block centered at its camera-relative position");
        Matrix4f tilted = MiningBlockTransform.create(relative, new Vec3(0, 0, 1), center, 1, 1, 1, 1);
        check(Math.abs(tilted.transformDirection(new Vector3f(0, 1, 0)).z) > 0.05F,
                "mining impact visibly tilts the block");
        Matrix4f shrunk = MiningBlockTransform.create(relative, Vec3.ZERO, center, 0, 0, 1, 1);
        check(shrunk.determinant() > 0 && shrunk.getScale(new Vector3f()).x < 0.02F,
                "completed break shrinks without a singular normal matrix");
        for (int i = 0; i <= 20; i++) {
            Matrix4f pose = MiningBlockTransform.create(relative, new Vec3(0.7, -0.2, 0.6),
                    new Vec3(0, 0.8, 1), i / 20F, 1 - i / 20F, 0.9F, 0.8F);
            check(pose.isFinite() && pose.determinant() > 0, "valid transform throughout tilt/shrink");
        }

        Frame frame = new Frame();
        QuadInstance input = new QuadInstance();
        for (int i = 0; i < 4; i++) {
            input.setColor(i, 0xff55aa33 - i * 0x101010);
            input.setLightCoords(i, 0x00a000a0 + i * 0x100010);
        }
        MiningBlockLighting lighting = new MiningBlockLighting();
        lighting.put(0.2F, 0, 0, quad(false), input);
        var mesh = lighting.freeze();
        input.setColor(0);
        input.setLightCoords(0);
        for (int i = 0; i < 4; i++) {
            check(mesh.quads().getFirst().lighting().getColor(i) == 0xff55aa33 - i * 0x101010,
                    "each AO/tint corner is copied before the tessellator reuses its buffer");
            check(mesh.quads().getFirst().lighting().getLightCoords(i) == 0x00a000a0 + i * 0x100010,
                    "each lightmap corner survives deferred rendering");
        }
        check(mesh.quads().getFirst().quad().position0().x() == 0.2F, "model offsets are baked exactly once");
        var drawn = new ArrayList<DrawnVertex>();
        VertexConsumer vertices = (VertexConsumer) Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
                new Class<?>[]{VertexConsumer.class}, (proxy, method, values) -> {
                    if (method.getName().equals("addVertex") && values.length == 11) {
                        drawn.add(new DrawnVertex(new Vector3f((float) values[0], (float) values[1], (float) values[2]),
                                (int) values[3], (int) values[7]));
                        return null;
                    }
                    return InvocationHandler.invokeDefault(proxy, method, values);
                });
        PoseStack drawingPose = new PoseStack();
        drawingPose.mulPose(tilted);
        mesh.batches().getFirst().render(drawingPose.last(), vertices);
        check(drawn.size() == 4, "deferred batch draws all four vertices through Minecraft's vertex consumer");
        for (int i = 0; i < 4; i++) {
            check(drawn.get(i).color == 0xff55aa33 - i * 0x101010, "AO/tint reaches the final vertex unchanged");
            check(drawn.get(i).light == 0x00a000a0 + i * 0x100010, "corner light reaches the final vertex unchanged");
            Vector3f expected = tilted.transformPosition(mesh.quads().getFirst().quad().position(i), new Vector3f());
            check(drawn.get(i).position.equals(expected, 0.00001F), "final vertex uses the captured tilt transform");
        }
        var active = new MiningBlockFeedbackRenderer.Snapshot(tilted, mesh, 5);
        MiningBlockLighting translucent = new MiningBlockLighting();
        translucent.put(0, 0, 0, quad(true), new QuadInstance());
        var retiring = new MiningBlockFeedbackRenderer.Snapshot(rest, translucent.freeze(), -1);
        frame.vividMove$setMiningBlocks(List.of(active, retiring));
        PoseStack poses = new PoseStack();
        poses.translate(1, 2, 3);
        Matrix4f original = new Matrix4f(poses.last().pose());
        var calls = new ArrayList<Call>();
        SubmitNodeCollector collector = (SubmitNodeCollector) Proxy.newProxyInstance(
                SubmitNodeCollector.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class},
                (proxy, method, values) -> {
                    if (!method.getName().startsWith("submit")) throw new AssertionError(method.getName());
                    calls.add(new Call(method.getName(), new Matrix4f(((PoseStack) values[0]).last().pose()), values));
                    return null;
                });
        MiningBlockFeedbackRenderer.submit(poses, collector, frame);
        check(calls.size() == 3, "draw active block, its cracks, and retiring block even without vanilla cracks");
        check(calls.stream().allMatch(call -> call.name.equals("submitCustomGeometry")),
                "deferred geometry preserves terrain lighting rather than replacing it with one flat light");
        check(calls.get(0).pose.equals(calls.get(1).pose), "cracks follow exactly the same tilt and scale");
        check(calls.get(0).pose.equals(new Matrix4f(original).mul(tilted)), "camera-relative pose is submitted");
        check(calls.get(2).pose.equals(new Matrix4f(original).mul(rest)), "retiring block has no previous target tilt");
        check(calls.get(0).args[2] == mesh.batches().getFirst(), "captured AO mesh reaches the collector unchanged");
        check(calls.get(1).args[1] == net.minecraft.client.resources.model.ModelBakery.DESTROY_TYPES.get(5),
                "captured crack progress is preserved");
        check(calls.get(0).args[1] != calls.get(2).args[1], "translucent blocks use a different rendering pass");
        check(calls.get(0).args[1] == net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock(),
                "solid terrain colors are not shaded again by an item rendering pass");
        check(calls.get(2).args[1] == net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock(),
                "translucent terrain uses vanilla's moving-block pass");
        check(poses.last().pose().equals(original), "submitting replacements restores the caller's pose");
        frame.vividMove$setMiningBlocks(List.of());
        MiningBlockFeedbackRenderer.submit(poses, collector, frame);
        check(calls.size() == 3, "empty frames do not retain previous replacements");
        System.out.println("PASS: " + checks + " mining transform/submission assertions");
    }

    private static void testTargetEligibility() {
        for (var block : List.of(Blocks.AIR, Blocks.CAVE_AIR, Blocks.WATER, Blocks.LAVA,
                Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST, Blocks.SHULKER_BOX,
                Blocks.DYED_SHULKER_BOX.red(), Blocks.OAK_SIGN, Blocks.BANNER.white())) {
            check(!MiningBlockFeedbackClient.supportsReplacement(block.defaultBlockState()),
                    "fluids, invisible states and block entities never enter replacement rendering: " + block);
        }
        check(!MiningBlockFeedbackClient.supportsReplacement(null), "missing states never enter replacement rendering");
        // Beds moved to ordinary model rendering in 26.2: classify by the
        // renderer contract, not by an outdated hardcoded list of block names.
        for (var block : List.of(Blocks.STONE, Blocks.DIRT, Blocks.GLASS, Blocks.OAK_SLAB,
                Blocks.SHORT_GRASS, Blocks.BED.red())) {
            check(MiningBlockFeedbackClient.supportsReplacement(block.defaultBlockState()),
                    "ordinary interactable terrain models retain mining feedback: " + block);
        }
        check(MiningBlockFeedbackClient.supportsReplacement(Blocks.OAK_SLAB.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true)),
                "a waterlogged solid model remains a valid block, unlike a fluid-only state");
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.ZERO, Direction.UP, BlockPos.ZERO, false);
        var miss = net.minecraft.world.phys.BlockHitResult.miss(Vec3.ZERO, Direction.UP, BlockPos.ZERO);
        check(MiningBlockFeedbackClient.isBlockHit(hit), "real block clicks bypass combat immediately");
        check(!MiningBlockFeedbackClient.isBlockHit(miss), "BlockHitResult misses never claim a block at the ray endpoint");
        check(!MiningBlockFeedbackClient.isBlockHit(null), "missing targets are not mining clicks");
    }

    private static BakedQuad quad(boolean translucent) {
        return new BakedQuad(new Vector3f(0, 1, 0), new Vector3f(0, 1, 1),
                new Vector3f(1, 1, 1), new Vector3f(1, 1, 0), 0, 0, 0, 0, Direction.UP,
                new BakedQuad.MaterialInfo(null, translucent ? ChunkSectionLayer.TRANSLUCENT : ChunkSectionLayer.SOLID, translucent
                        ? Sheets.translucentBlockItemSheet() : Sheets.cutoutBlockItemSheet(), -1, true, 0));
    }

    @SuppressWarnings("unchecked")
    private static void testAmbientOcclusion() {
        BlockStateModelPart part = (BlockStateModelPart) Proxy.newProxyInstance(
                BlockStateModelPart.class.getClassLoader(), new Class<?>[]{BlockStateModelPart.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getQuads" -> args[0] == Direction.UP ? List.of(quad(false)) : List.of();
                    case "useAmbientOcclusion" -> true;
                    case "particleMaterial" -> null;
                    case "materialFlags" -> 0;
                    default -> InvocationHandler.invokeDefault(proxy, method, args);
                });
        BlockStateModel model = (BlockStateModel) Proxy.newProxyInstance(BlockStateModel.class.getClassLoader(),
                new Class<?>[]{BlockStateModel.class}, (proxy, method, args) -> {
                    if (method.getName().equals("collectParts")) {
                        ((List<BlockStateModelPart>) args[args.length - 1]).add(part);
                        return null;
                    }
                    if (method.getName().equals("materialFlags")) return 0;
                    if (method.getName().equals("particleMaterial")) return null;
                    return InvocationHandler.invokeDefault(proxy, method, args);
                });
        BlockAndTintGetter world = (BlockAndTintGetter) Proxy.newProxyInstance(
                BlockAndTintGetter.class.getClassLoader(), new Class<?>[]{BlockAndTintGetter.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getBlockState" -> BlockPos.ZERO.equals(args[0]) || new BlockPos(1, 1, 1).equals(args[0])
                            ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    case "getLightEngine" -> LevelLightEngine.EMPTY;
                    case "cardinalLighting" -> CardinalLighting.DEFAULT;
                    case "getBlockTint" -> 0xffffff;
                    case "getBlockEntity" -> null;
                    case "getFluidState" -> Blocks.AIR.defaultBlockState().getFluidState();
                    case "getHeight" -> 384;
                    case "getMinY" -> -64;
                    default -> InvocationHandler.invokeDefault(proxy, method, args);
                });
        var colors = new net.minecraft.client.color.block.BlockColors();
        var shaded = new MiningBlockLighting();
        new ModelBlockRenderer(true, false, colors).tesselateBlock(shaded, 0, 0, 0,
                world, BlockPos.ZERO, Blocks.STONE.defaultBlockState(), model, 42);
        var unshaded = new MiningBlockLighting();
        new ModelBlockRenderer(false, false, colors).tesselateBlock(unshaded, 0, 0, 0,
                world, BlockPos.ZERO, Blocks.STONE.defaultBlockState(), model, 42);
        check(shaded.freeze().quads().size() == 1, "terrain tessellator emitted the test face");
        QuadInstance ao = shaded.freeze().quads().getFirst().lighting();
        QuadInstance flat = unshaded.freeze().quads().getFirst().lighting();
        boolean varied = false;
        for (int i = 0; i < 4; i++) {
            varied |= ao.getColor(i) != ao.getColor(0);
            check(flat.getColor(i) == flat.getColor(0), "AO-off setting retains vanilla flat shading");
        }
        check(varied, "a neighboring solid corner produces per-vertex ambient occlusion");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private record Call(String name, Matrix4f pose, Object[] args) {}
    private record DrawnVertex(Vector3f position, int color, int light) {}

    private static final class Frame extends LevelRenderState implements MiningFeedbackRenderState {
        private List<WorldDetailMesh.Batch> details = List.of();
        public List<WorldDetailMesh.Batch> vividMove$details() { return details; }
        public void vividMove$setDetails(List<WorldDetailMesh.Batch> value) { details = value; }

        private List<BlockSurfaceRenderer.Patch> surfaces = List.of();
        public List<BlockSurfaceRenderer.Patch> vividMove$surfaces() { return surfaces; }
        public void vividMove$setSurfaces(List<BlockSurfaceRenderer.Patch> value) { surfaces = value; }
        private List<MiningBlockFeedbackRenderer.Snapshot> blocks = List.of();
        public List<MiningBlockFeedbackRenderer.Snapshot> vividMove$miningBlocks() { return blocks; }
        public void vividMove$setMiningBlocks(List<MiningBlockFeedbackRenderer.Snapshot> value) { blocks = value; }
    }
}
