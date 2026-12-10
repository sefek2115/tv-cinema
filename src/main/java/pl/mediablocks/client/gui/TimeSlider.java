package pl.mediablocks.client.gui;

import java.util.function.IntConsumer;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** Suwak pozycji startowej filmu (w sekundach, 0..maxSeconds). */
public final class TimeSlider extends AbstractSliderButton {

    private final int maxSeconds;
    private final IntConsumer onValueCommitted;
    private int seconds;
    private int lastCommitted = -1;

    public TimeSlider(int x, int y, int width, int height, int initialSeconds, int maxSeconds, IntConsumer onValueCommitted) {
        super(x, y, width, height, Component.empty(), 0.0);
        this.maxSeconds = Math.max(10, maxSeconds);
        this.onValueCommitted = onValueCommitted;
        setSeconds(initialSeconds);
        this.lastCommitted = this.seconds;
    }

    public int getSeconds() {
        return this.seconds;
    }

    public void setSeconds(int sec) {
        this.seconds = Math.max(0, Math.min(this.maxSeconds, sec));
        this.value = (double) this.seconds / (double) this.maxSeconds;
        updateMessage();
    }

    private static String formatTime(int totalSec) {
        int m = totalSec / 60;
        int s = totalSec % 60;
        return String.format("%d:%02d", m, s);
    }

    @Override
    protected void updateMessage() {
        this.setMessage(Component.translatable("gui.mediablocks.seek",
                formatTime(this.seconds), formatTime(this.maxSeconds)));
    }

    @Override
    protected void applyValue() {
        this.seconds = (int) Math.round(this.value * this.maxSeconds);
        updateMessage();
        if (this.onValueCommitted != null && this.seconds != this.lastCommitted) {
            this.lastCommitted = this.seconds;
            this.onValueCommitted.accept(this.seconds);
        }
    }
}
