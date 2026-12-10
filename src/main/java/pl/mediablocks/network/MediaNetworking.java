package pl.mediablocks.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import pl.mediablocks.MediaBlockEntity;
import pl.mediablocks.MediaBlocks;

public class MediaNetworking {

    public record MediaUpdatePayload(
            BlockPos pos,
            String url,
            float volume,
            float brightness,
            boolean playing,
            int token
    ) implements CustomPacketPayload {

        public static final Type<MediaUpdatePayload> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(MediaBlocks.MOD_ID, "media_update"));

        public static final StreamCodec<FriendlyByteBuf, MediaUpdatePayload> CODEC =
                StreamCodec.of(
                        (buf, payload) -> {
                            buf.writeBlockPos(payload.pos);
                            buf.writeUtf(payload.url);
                            buf.writeFloat(payload.volume);
                            buf.writeFloat(payload.brightness);
                            buf.writeBoolean(payload.playing);
                            buf.writeInt(payload.token);
                        },
                        buf -> new MediaUpdatePayload(
                                buf.readBlockPos(),
                                buf.readUtf(512),
                                buf.readFloat(),
                                buf.readFloat(),
                                buf.readBoolean(),
                                buf.readInt()
                        )
                );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(
                MediaUpdatePayload.TYPE,
                MediaUpdatePayload.CODEC
        );
        PayloadTypeRegistry.clientboundPlay().register(
                MediaUpdatePayload.TYPE,
                MediaUpdatePayload.CODEC
        );

        ServerPlayNetworking.registerGlobalReceiver(
                MediaUpdatePayload.TYPE,
                (payload, context) -> {
                    ServerPlayer player = context.player();
                    ServerLevel level = player.level();
                    // ochrona: edytować można tylko blok w pobliżu gracza
                    if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(payload.pos)) > 100.0D) {
                        return;
                    }
                    BlockEntity entity = level.getBlockEntity(payload.pos);
                    if (!(entity instanceof MediaBlockEntity media)) {
                        return;
                    }
                    // klient -> serwer: token == 1 oznacza "odtwórz od początku"
                    media.updateMedia(
                            payload.url,
                            payload.volume,
                            payload.brightness,
                            payload.playing,
                            payload.token == 1
                    );
                    MediaUpdatePayload update = new MediaUpdatePayload(
                            payload.pos,
                            media.getYoutubeUrl(),
                            media.getVolume(),
                            media.getBrightness(),
                            media.isPlaying(),
                            media.getPlayToken()
                    );
                    for (var viewer : PlayerLookup.tracking(level, payload.pos)) {
                        ServerPlayNetworking.send(viewer, update);
                    }
                    ServerPlayNetworking.send(player, update);
                }
        );
    }
}
