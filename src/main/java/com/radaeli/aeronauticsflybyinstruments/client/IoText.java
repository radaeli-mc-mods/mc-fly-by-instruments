package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.StringUtil;

/** Words of the I/O screens: channel names, values and blocks, in the player's language. */
final class IoText {
    static final String KEY = "gui.aeronautics_fly_by_instruments.io.";

    private IoText() {}

    static String channel(String id) {
        return I18n.exists(KEY + "channel." + id) ? I18n.get(KEY + "channel." + id) : id;
    }

    static String value(IoValue value) {
        if (value.value() instanceof Boolean flag) return I18n.get(KEY + (flag ? "yes" : "no"));
        return value.format();
    }

    static String host(String descriptionId) {
        return descriptionId.isEmpty() ? I18n.get(KEY + "no_block") : I18n.get(descriptionId);
    }

    /** What a text field keeps of the typed text: chat characters, at most {@code max}. */
    static String accept(String text, int max) {
        var accepted = new StringBuilder();
        for (char character : text.toCharArray()) {
            if (StringUtil.isAllowedChatCharacter(character) && accepted.length() < max) accepted.append(character);
        }
        return accepted.toString();
    }
}
