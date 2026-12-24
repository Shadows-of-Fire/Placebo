package dev.shadowsoffire.placebo.screen;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;


public final class TickableTextList {
    private record RawText(Component text, float tickRate) {}
    private record TickableText(float tickRate, List<FormattedCharSequence> lines, int[] codePointCounts) {}

    private int ticks = 0;
    private int width = 0;
    private int maxWidth;
    private float lineSpacing;
    private final Font font;
    private final List<RawText> raws;
    private final List<TickableText> tickables;


    // For reasons I don't understand, the original API accepts texts as FormattedText,
    // instead of Components. This function is an ad hoc way to force convertion to Components
    // which only retains bare string if input is not a Component.
    public Component toComponent(FormattedText text){
        if (text instanceof Component component) {
            return component;
        }

        String bareString = text.getString();
        return Component.literal(bareString);
    }

    public TickableText prepare(RawText raw) {
        List<FormattedCharSequence> lines = font.split(raw.text(), maxWidth);
        int[] codePointCounts = new int[lines.size()];
        for (int i = 0; i < lines.size(); i++) {
            codePointCounts[i] = countCodePoints(lines.get(i));
        }
        return new TickableText(raw.tickRate(), lines, codePointCounts);
    }


    /**
     * Creates an empty tickable text list with the given font and specified max width.
     */
    public TickableTextList(Font font, int maxWidth) {
        this.font = font;
        this.tickables = new ArrayList<>();
        this.raws = new ArrayList<>();
        this.maxWidth = maxWidth;
        this.lineSpacing = font.lineHeight + 3;
    }

    public TickableTextList(Font font, int maxWidth, float lineSpacing, List<RawText> raws) {
        this.font = font;
        this.maxWidth = maxWidth;
        this.lineSpacing = lineSpacing;
        this.raws = raws;
        this.tickables = new ArrayList<>(raws.size());

        for (RawText raw : raws) {
            this.tickables.add(prepare(raw));
        }
    }

    private static int countCodePoints(FormattedCharSequence seq) {
        int[] count = {0};
        seq.accept((index, style, codePoint) -> {
            count[0]++;
            return true;
        });
        return count[0];
    }

    private static FormattedCharSequence limitCodePoints(FormattedCharSequence source, int maxCodePoints) {
        if (maxCodePoints <= 0) {
            return FormattedCharSequence.EMPTY;
        }
        return sink -> source.accept(new FormattedCharSink() {
            private int emitted = 0;

            @Override
            public boolean accept(int index, Style style, int codePoint) {
                if (this.emitted >= maxCodePoints) {
                    return false;
                }
                this.emitted++;
                return sink.accept(index, style, codePoint);
            }
        });
    }

    /**
     * Calculates the current width. See {@link #getWidth()}.
     */
    private int computeWidth() {
        int width = 0;
        for (RawText raw : this.raws) {
            width = Math.clamp(this.font.width(raw.text), width, maxWidth);
        }
        return width;
    }

    /**
     * Removes all lines of text from this list, and resets the tick counter to zero.
     */
    public void clear() {
        this.raws.clear();
        this.tickables.clear();
        this.ticks = 0;
    }

    /**
     * Ticks the entire list. Each tick will usually show an additional character, depending on the tick rate of the line.
     */
    public void tick() {
        this.ticks++;
    }

    /**
     * Adds a new line of text.
     * <p>
     * When rendered, this text will be automatically split such that it fits into {@link #maxWidth}.
     *
     * @param text     The line of text to add.
     * @param tickRate The number of characters that will appear per tick. A value of 1 is one character/tick.
     */
    public void addLine(FormattedText text, float tickRate) {
        Component component = toComponent(text);
        RawText raw = new RawText(component, Math.max(0.01F, tickRate));
        TickableText tickable = prepare(raw);

        this.raws.add(raw);
        this.tickables.add(tickable);
        this.width = this.computeWidth();
    }

    /**
     * Adds a line of text with the default tick rate of 1.
     *
     * @see #addLine(FormattedText, float)
     */
    public void addLine(FormattedText text) {
        this.addLine(text, 1);
    }

    /**
     * Adds text that is appended to the last line of text, without forcing a newline.
     * If you want space between this text and the previous entry, you must add it manually.
     * <p>
     * When rendered, this text will be automatically split such that it fits into {@link #maxWidth}.
     *
     * @implNote This method will override the speed of the line it merges into, if any.
     */
    public void continueLine(FormattedText text, float tickRate) {
        if (this.tickables.isEmpty()) {
            // If we have no line to continue, add a new line and call it a day.
            this.addLine(text, tickRate);
        }
        else {
            // Otherwise merge it with the last line in the list.
            tickables.removeLast();
            Component last = raws.removeLast().text();
            this.addLine(FormattedText.composite(last, text), tickRate);
        }
    }

    /**
     * Sets the line of text for the specified index in the internal list.
     *
     * @param index    The list index to set.
     * @param text     The new text line.
     * @param tickRate The new tick rate.
     * @see #addLine(FormattedText, float)
     * @throws IndexOutOfBoundsException if the index is out of range.
     */
    public void setLine(int index, FormattedText text, float tickRate) {
        Component component = toComponent(text);
        RawText raw = new RawText(component, Math.max(0.01F, tickRate));
        TickableText tickable = prepare(raw);
        this.raws.set(index, raw);
        this.tickables.set(index, tickable);
        this.width = this.computeWidth();
    }

    /**
     * Renders all visible lines of text from this list.
     * <p>
     * The parameters are the same as
     * {@link Font#drawInBatch(FormattedCharSequence, float, float, int, boolean, Matrix4f, MultiBufferSource, DisplayMode, int, int)}.
     */
    public void render(
        float x,
        float y,
        int color,
        boolean dropShadow,
        Matrix4f matrix,
        MultiBufferSource buffer,
        Font.DisplayMode mode,
        int bgColor,
        int packedLight
    ) {
        int lineIndex = 0;
        for (TickableText tickable : this.tickables) {
            int remaining = Math.round(this.ticks * tickable.tickRate());
            List<FormattedCharSequence> lines = tickable.lines();
            int[] counts = tickable.codePointCounts();

            for (int i = 0; i < lines.size(); i++) {
                FormattedCharSequence lineSeq = lines.get(i);
                int lineCount = counts[i];

                FormattedCharSequence toRender;
                if (remaining >= lineCount) {
                    toRender = lineSeq;
                } else if (remaining > 0) {
                    toRender = limitCodePoints(lineSeq, remaining);
                } else {
                    toRender = FormattedCharSequence.EMPTY;
                }

                this.font.drawInBatch(
                    toRender,
                    x,
                    y + this.lineSpacing * lineIndex,
                    color,
                    dropShadow,
                    matrix,
                    buffer,
                    mode,
                    bgColor,
                    packedLight
                );

                remaining -= lineCount;
                lineIndex++;
            }
        }
    }

    /**
     * Renders all visible lines of text from this list.
     *
     * @param x          The x position to draw text at.
     * @param y          The y position to draw the first line at. Subsequent lines will be offset by {@link #lineSpacing}.
     * @param color      The default text color. Will be used if the text did not specify a color itself.
     * @param dropShadow If text will be rendered with a drop shadow.
     */
    public void render(GuiGraphics gfx, float x, float y, int color, boolean dropShadow) {
        this.render(x, y, color, dropShadow, gfx.pose().last().pose(), gfx.bufferSource(), DisplayMode.NORMAL, 0, 0xF000F0);
    }

    /**
     * Calls {@link #render(GuiGraphics, float, float, int, boolean)} with a color of white and no drop shadow.
     */
    public void render(GuiGraphics gfx, float x, float y) {
        this.render(gfx, x, y, 0xFFFFFFFF, false);
    }

    /**
     * Returns the maximum width of this text list based on the current contents.
     * <p>
     * The returned value will never be larger than {@link #getMaxWidth()}.
     */
    public int getWidth() {
        return this.width;
    }

    /**
     * Returns the current tick count of this list.
     */
    public int getTicks() {
        return this.ticks;
    }

    /**
     * Sets the tick count for this list. Can be used to fast-forward the display of text.
     */
    public void setTicks(int ticks) {
        this.ticks = ticks;
    }

    /**
     * Returns the current max width.
     */
    public int getMaxWidth() {
        return maxWidth;
    }

    /**
     * Sets the max width. Rendered text will be instantly updated to reflect the new max value.
     */
    public void setMaxWidth(int maxWidth) {
        this.maxWidth = maxWidth;
    }

    /**
     * Returns the current line spacing. The line spacing is the number of vertical pixels incremented for each line drawn.
     */
    public float getLineSpacing() {
        return lineSpacing;
    }

    /**
     * Sets the line spacing.
     */
    public void setLineSpacing(float lineSpacing) {
        this.lineSpacing = lineSpacing;
    }
}
