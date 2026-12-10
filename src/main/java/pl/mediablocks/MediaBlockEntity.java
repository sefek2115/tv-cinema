package pl.mediablocks;

import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class MediaBlockEntity extends BlockEntity {

    /** Ustawiane przez kod kliencki (MediaBlocksClient) - dzięki temu serwer nie ładuje klas klienta. */
    public static Consumer<MediaBlockEntity> CLIENT_HOOK;

    private String youtubeUrl = "";
    private float volume = 0.5F;
    private float brightness = 1.0F;
    private boolean playing = false;
    /** Zwiększany przy każdym "Odtwórz od nowa" - klienci startują film od początku. */
    private int playToken = 0;

    public MediaBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MEDIA_BLOCK_ENTITY, pos, state);
    }

    public String getYoutubeUrl() {
        return youtubeUrl;
    }

    public float getVolume() {
        return volume;
    }

    public float getBrightness() {
        return brightness;
    }

    public boolean isPlaying() {
        return playing;
    }

    public int getPlayToken() {
        return playToken;
    }

    /** Wywoływane na serwerze (z pakietu od gracza). */
    public void updateMedia(String url, float volume, float brightness, boolean playing, boolean restart) {
        applyFields(url, volume, brightness, playing);
        if (restart) {
            this.playToken++;
        }
        setChanged();

        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            // ekran/skala radia świeci się, gdy odtwarzanie jest włączone
            if (state.hasProperty(MediaBlock.ON) && state.getValue(MediaBlock.ON) != this.playing) {
                state = state.setValue(MediaBlock.ON, this.playing);
                level.setBlock(worldPosition, state, 3);
            }
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    public void updateMedia(String url, float volume, float brightness, boolean playing) {
        updateMedia(url, volume, brightness, playing, false);
    }

    /** Wywoływane na kliencie po otrzymaniu stanu z serwera. */
    public void applySynced(String url, float volume, float brightness, boolean playing, int token) {
        applyFields(url, volume, brightness, playing);
        this.playToken = token;
    }

    private void applyFields(String url, float volume, float brightness, boolean playing) {
        this.youtubeUrl = url != null ? url.trim() : "";
        if (this.youtubeUrl.length() > 512) {
            this.youtubeUrl = this.youtubeUrl.substring(0, 512);
        }
        this.volume = Math.max(0.0F, Math.min(1.0F, volume));
        this.brightness = Math.max(0.1F, Math.min(1.0F, brightness));
        this.playing = playing;
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, MediaBlockEntity be) {
        Consumer<MediaBlockEntity> hook = CLIENT_HOOK;
        if (hook != null) {
            hook.accept(be);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("youtubeUrl", youtubeUrl);
        output.putFloat("volume", volume);
        output.putFloat("brightness", brightness);
        output.putBoolean("playing", playing);
        output.putInt("playToken", playToken);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        youtubeUrl = input.getStringOr("youtubeUrl", "");
        volume = Math.max(0F, Math.min(1F, input.getFloatOr("volume", 0.5F)));
        brightness = Math.max(0.1F, Math.min(1F, input.getFloatOr("brightness", 1.0F)));
        playing = input.getBooleanOr("playing", false);
        playToken = input.getIntOr("playToken", 0);
    }

    // --- synchronizacja serwer -> klient (także przy wczytywaniu chunka / dołączeniu gracza) ---

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
