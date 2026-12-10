package pl.mediablocks.client;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import pl.mediablocks.MediaBlock;
import pl.mediablocks.MediaBlockEntity;
import pl.mediablocks.ModBlocks;

/**
 * Rysuje klatki filmu na przedniej ściance telewizora (płaski quad tuż przed modelem bloku).
 * Podpięte pod LevelRenderEvents.COLLECT_SUBMITS - bez własnego BlockEntityRenderera.
 */
public final class TvScreenRenderer {

    private static final int FULL_BRIGHT = 0xF000F0;

    private TvScreenRenderer() {
    }

    public static void collect(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || MediaManager.players().isEmpty()) {
            return;
        }
        SubmitNodeCollector collector = ctx.submitNodeCollector();
        PoseStack poseStack = ctx.poseStack();
        Vec3 cam = ctx.levelState().cameraRenderState.pos;

        for (Map.Entry<Long, TvPlayer> entry : MediaManager.players().entrySet()) {
            TvPlayer player = entry.getValue();
            if (!player.video) {
                continue;
            }
            BlockPos pos = BlockPos.of(entry.getKey());
            BlockState state = mc.level.getBlockState(pos);
            if (!(state.getBlock() instanceof MediaBlock block) || state.is(ModBlocks.RADIO)) {
                continue;
            }
            Identifier tex = player.pollTexture();
            if (tex == null) {
                continue;
            }
            float brightness = 1.0F;
            BlockEntity be = mc.level.getBlockEntity(pos);
            if (be instanceof MediaBlockEntity media) {
                brightness = media.getBrightness();
            }
            draw(collector, poseStack, cam, pos, state.getValue(MediaBlock.FACING), block.box(), tex, brightness);
        }
    }

    private static float angle(Direction facing) {
        return switch (facing) {
            case EAST -> 90.0F;
            case NORTH -> 180.0F;
            case WEST -> 270.0F;
            default -> 0.0F;
        };
    }

    private static void draw(SubmitNodeCollector collector, PoseStack ps, Vec3 cam, BlockPos pos,
                             Direction facing, double[] box, Identifier tex, float brightness) {
        // box = {minX, minY, minZ, maxX, maxY, maxZ} w pikselach (0..16), model patrzy na północ
        final float marginPx = 1.0F;
        final float zFront = (float) (0.5 - box[2] / 16.0) + 0.002F;   // przód ekranu, + w stronę gracza
        final float halfW = (float) ((box[3] - box[0]) / 32.0) - marginPx / 16.0F;
        final float yMin = (float) (box[1] / 16.0) + marginPx / 16.0F;
        final float yMax = (float) (box[4] / 16.0) - marginPx / 16.0F;

        // dopasowanie 16:9 do dostępnej ramki
        float availW = halfW * 2.0F;
        float availH = yMax - yMin;
        float w = availW;
        float h = w * 9.0F / 16.0F;
        if (h > availH) {
            h = availH;
            w = h * 16.0F / 9.0F;
        }
        final float x1 = -w / 2.0F;
        final float x2 = w / 2.0F;
        final float yc = (yMin + yMax) / 2.0F;
        final float y1 = yc - h / 2.0F;
        final float y2 = yc + h / 2.0F;
        final float c = Math.max(0.1F, Math.min(1.0F, brightness));

        ps.pushPose();
        ps.translate(pos.getX() + 0.5 - cam.x, pos.getY() - cam.y, pos.getZ() + 0.5 - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(angle(facing)));
        collector.submitCustomGeometry(ps, RenderTypes.entityTranslucentEmissive(tex), (pose, vc) -> {
            vertex(vc, pose, x1, y1, zFront, 0.0F, 1.0F, c);
            vertex(vc, pose, x2, y1, zFront, 1.0F, 1.0F, c);
            vertex(vc, pose, x2, y2, zFront, 1.0F, 0.0F, c);
            vertex(vc, pose, x1, y2, zFront, 0.0F, 0.0F, c);
        });
        ps.popPose();
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, float c) {
        vc.addVertex(pose, x, y, z)
                .setColor(c, c, c, 1.0F)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
    }
}
