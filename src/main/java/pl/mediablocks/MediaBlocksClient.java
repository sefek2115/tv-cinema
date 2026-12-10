package pl.mediablocks;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import pl.mediablocks.client.MediaManager;
import pl.mediablocks.client.TvScreenRenderer;
import pl.mediablocks.network.MediaNetworking;

public class MediaBlocksClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // stan z serwera -> blok po stronie klienta
        ClientPlayNetworking.registerGlobalReceiver(
                MediaNetworking.MediaUpdatePayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        if (mc.level == null) {
                            return;
                        }
                        BlockEntity entity = mc.level.getBlockEntity(payload.pos());
                        if (entity instanceof MediaBlockEntity media) {
                            media.applySynced(
                                    payload.url(),
                                    payload.volume(),
                                    payload.brightness(),
                                    payload.playing(),
                                    payload.token()
                            );
                        }
                    });
                }
        );

        // odtwarzanie: tick każdego bloku, sprzątanie, rysowanie obrazu
        MediaBlockEntity.CLIENT_HOOK = MediaManager::tick;
        ClientTickEvents.END_CLIENT_TICK.register(client -> MediaManager.endTick());
        LevelRenderEvents.COLLECT_SUBMITS.register(TvScreenRenderer::collect);
        Runtime.getRuntime().addShutdownHook(new Thread(MediaManager::shutdown, "mediablocks-shutdown"));

        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!level.isClientSide()) {
                return InteractionResult.PASS;
            }
            // Shift + klik = normalne stawianie bloków obok telewizora
            if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            BlockEntity entity = level.getBlockEntity(hit.getBlockPos());
            if (entity instanceof MediaBlockEntity media) {
                Minecraft.getInstance().setScreen(new MediaScreen(media));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }
}
