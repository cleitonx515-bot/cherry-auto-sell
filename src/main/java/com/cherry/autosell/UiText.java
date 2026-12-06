package com.cherry.autosell;

import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Shared custom typography used throughout the Cherry interface. */
public final class UiText {
    public static final Identifier FONT = Identifier.of("cherryautosell", "ui");

    private UiText() {}

    public static Text of(String value, boolean bold) {
        return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(FONT)).withBold(bold));
    }
}