package pl.mediablocks;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import pl.mediablocks.client.MediaManager;
import pl.mediablocks.client.TvPlayer;
import pl.mediablocks.network.MediaNetworking;

public class MediaScreen extends Screen {

    private static final int W = 220;

    private final MediaBlockEntity media;
    private final boolean isRadio;
    private EditBox urlBox;
    private Button volumeLabel;
    private Button brightnessLabel;
    private StringWidget statusWidget;
    private boolean playing;
    private int volume;      // 0-100
    private int brightness;  // 10-100

    public MediaScreen(MediaBlockEntity media) {
        super(media.getBlockState().getBlock().getName());
        this.media = media;
        this.isRadio = media.getBlockState().is(ModBlocks.RADIO);
        this.playing = media.isPlaying();
        this.volume = Math.round(media.getVolume() * 100F);
        this.brightness = Math.round(media.getBrightness() * 100F);
    }

    @Override
    public boolean isPauseScreen() {
        // gra działa dalej, więc film i dźwięk nie zatrzymują się przy otwartym oknie
        return false;
    }

    @Override
    protected void init() {
        int left = this.width / 2 - W / 2;
        int y = this.height / 2 - (this.isRadio ? 78 : 96);

        int titleWidth = this.font.width(this.title);
        this.addRenderableWidget(new StringWidget(this.width / 2 - titleWidth / 2, y, titleWidth, 12, this.title, this.font));
        y += 20;

        this.addRenderableWidget(new StringWidget(left, y, W, 12,
                Component.translatable("gui.mediablocks.url_label"), this.font));
        y += 14;

        this.urlBox = new EditBox(this.font, left, y, W, 20, Component.translatable("gui.mediablocks.url_label"));
        this.urlBox.setMaxLength(512);
        this.urlBox.setHint(Component.translatable("gui.mediablocks.url_hint"));
        this.urlBox.setValue(this.media.getYoutubeUrl());
        this.addRenderableWidget(this.urlBox);
        this.setInitialFocus(this.urlBox);
        y += 24;

        // Odtwórz / Stop
        this.addRenderableWidget(Button.builder(Component.translatable("gui.mediablocks.play"), b -> send(true, true, false))
                .bounds(left, y, W / 2 - 2, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.mediablocks.stop"), b -> send(false, false, false))
                .bounds(left + W / 2 + 2, y, W / 2 - 2, 20).build());
        y += 24;

        // Od nowa
        this.addRenderableWidget(Button.builder(Component.translatable("gui.mediablocks.restart"), b -> send(true, true, false))
                .bounds(left, y, W, 20).build());
        y += 24;

        // Głośność [-] [..] [+] - działa od razu
        this.addRenderableWidget(Button.builder(Component.literal("-"), b -> changeVolume(-10))
                .bounds(left, y, 30, 20).build());
        this.volumeLabel = Button.builder(volumeText(), b -> { })
                .bounds(left + 34, y, W - 68, 20).build();
        this.volumeLabel.active = false;
        this.addRenderableWidget(this.volumeLabel);
        this.addRenderableWidget(Button.builder(Component.literal("+"), b -> changeVolume(10))
                .bounds(left + W - 30, y, 30, 20).build());
        y += 24;

        if (!this.isRadio) {
            this.addRenderableWidget(Button.builder(Component.literal("-"), b -> changeBrightness(-10))
                    .bounds(left, y, 30, 20).build());
            this.brightnessLabel = Button.builder(brightnessText(), b -> { })
                    .bounds(left + 34, y, W - 68, 20).build();
            this.brightnessLabel.active = false;
            this.addRenderableWidget(this.brightnessLabel);
            this.addRenderableWidget(Button.builder(Component.literal("+"), b -> changeBrightness(10))
                    .bounds(left + W - 30, y, 30, 20).build());
            y += 24;
        }

        this.statusWidget = new StringWidget(left, y, W, 12, Component.empty(), this.font);
        this.addRenderableWidget(this.statusWidget);
        y += 18;

        this.addRenderableWidget(Button.builder(Component.translatable("gui.mediablocks.close"),
                        b -> Minecraft.getInstance().setScreen(null))
                .bounds(left, y, W, 20).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.statusWidget == null) {
            return;
        }
        TvPlayer p = MediaManager.get(this.media.getBlockPos());
        Component text;
        if (p != null) {
            text = Component.literal(p.status()).withStyle(p.failed() ? ChatFormatting.RED : ChatFormatting.GREEN);
        } else {
            text = Component.translatable(this.media.isPlaying()
                    ? "gui.mediablocks.status_on" : "gui.mediablocks.status_off").withStyle(ChatFormatting.GRAY);
        }
        this.statusWidget.setMessage(text);
    }

    private Component volumeText() {
        return Component.translatable("gui.mediablocks.volume", this.volume);
    }

    private Component brightnessText() {
        return Component.translatable("gui.mediablocks.brightness", this.brightness);
    }

    private void changeVolume(int delta) {
        this.volume = Math.max(0, Math.min(100, this.volume + delta));
        this.volumeLabel.setMessage(volumeText());
        send(this.playing, false, false);
    }

    private void changeBrightness(int delta) {
        this.brightness = Math.max(10, Math.min(100, this.brightness + delta));
        this.brightnessLabel.setMessage(brightnessText());
        send(this.playing, false, false);
    }

    /** Wysyła stan do serwera. Okno zostaje otwarte, żeby od razu widzieć status i regulować głośność. */
    private void send(boolean play, boolean restart, boolean close) {
        this.playing = play;
        ClientPlayNetworking.send(
                new MediaNetworking.MediaUpdatePayload(
                        this.media.getBlockPos(),
                        this.urlBox.getValue(),
                        this.volume / 100F,
                        this.brightness / 100F,
                        play,
                        restart ? 1 : 0
                )
        );
        if (close) {
            Minecraft.getInstance().setScreen(null);
        }
    }
}
