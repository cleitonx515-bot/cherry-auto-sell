package com.cherry.autosell;

import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Shared Cherry UI typography backed by the bundled Figtree TTF font. */
public final class UiText {
    private static final Identifier FONT = Identifier.of("cherryautosell", "ui");

    private UiText() {}

    public static Text of(String value, boolean bold) {
        return Text.literal(value).setStyle(Style.EMPTY.withFont(FONT).withBold(bold));
    }
}
