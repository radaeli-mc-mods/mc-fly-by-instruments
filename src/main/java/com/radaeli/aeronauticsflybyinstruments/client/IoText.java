package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.StringUtil;

/** Words of the I/O screens: channel names, values and blocks, in the player's language. */
public final class IoText {
    public static final String KEY = "gui.aeronautics_fly_by_instruments.io.";

    private IoText() {}

    public static String channel(String id) {
        if (id.startsWith(KEY_COMMAND)) return I18n.get(KEY + "command.key", key(id.substring(KEY_COMMAND.length())));
        return I18n.exists(KEY + "channel." + id) ? I18n.get(KEY + "channel." + id) : id;
    }

    public static String value(IoValue value) {
        if (value.value() instanceof Boolean flag) return I18n.get(KEY + (flag ? "yes" : "no"));
        return value.format();
    }

    /** What a command does, by the name it has on its block. */
    public static String command(String name) {
        if (name.startsWith(KEY_COMMAND)) return I18n.get(KEY + "command.key", key(name.substring(KEY_COMMAND.length())));
        return I18n.exists(KEY + "command." + name) ? I18n.get(KEY + "command." + name) : channel(name);
    }

    private static final String KEY_COMMAND = "key_";

    /** A keyboard key by its GLFW code. */
    public static String key(String code) {
        try {
            return com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(Integer.parseInt(code))
                    .getDisplayName().getString();
        } catch (NumberFormatException broken) {
            return code;
        }
    }

    /** Who has an output, by ordinal of {@code CommandOwner.Kind}. */
    public static String owner(int kind, String name) {
        var kinds = com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner.Kind.values();
        return I18n.get("gui.aeronautics_fly_by_instruments.io_port.owner."
                + kinds[Math.clamp(kind, 0, kinds.length - 1)].name().toLowerCase(java.util.Locale.ROOT), name);
    }

    public static String host(String descriptionId) {
        return descriptionId.isEmpty() ? I18n.get(KEY + "no_block") : I18n.get(descriptionId);
    }

    /** What a text field keeps of the typed text: chat characters, at most {@code max}. */
    public static String accept(String text, int max) {
        var accepted = new StringBuilder();
        for (char character : text.toCharArray()) {
            if (StringUtil.isAllowedChatCharacter(character) && accepted.length() < max) accepted.append(character);
        }
        return accepted.toString();
    }
}
