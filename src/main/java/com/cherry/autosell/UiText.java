package com.cherry.autosell;

import net.minecraft.text.Style;
import net.minecraft.text.Text;

/** Shared text styling. Uses Minecraft's bundled font to guarantee glyph coverage. */
public final class UiText {
    private UiText() {}

    public static Text of(String value, boolean bold) {
        return Text.literal(value).setStyle(Style.EMPTY.withBold(bold));
    }
}
