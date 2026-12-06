package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** What a player reads: components resolved against one of the mod's own language files. */
final class RenderedText {
    private final Map<String, String> language;

    private RenderedText(Map<String, String> language) { this.language = language; }

    static RenderedText of(String code) {
        String path = "/assets/aeronautics_fly_by_instruments/lang/" + code + ".json";
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                RenderedText.class.getResourceAsStream(path), path), StandardCharsets.UTF_8)) {
            return new RenderedText(new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {}.getType()));
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }

    String text(Component component) {
        StringBuilder result = new StringBuilder();
        if (component.getContents() instanceof TranslatableContents translatable) {
            String pattern = language.get(translatable.getKey());
            if (pattern == null) throw new AssertionError("Missing translation: " + translatable.getKey());
            Object[] arguments = Arrays.stream(translatable.getArgs())
                    .map(argument -> argument instanceof Component nested ? text(nested) : argument).toArray();
            result.append(String.format(pattern, arguments));
        } else if (component.getContents() instanceof PlainTextContents plain) {
            result.append(plain.text());
        }
        component.getSiblings().forEach(sibling -> result.append(text(sibling)));
        return result.toString();
    }

    List<String> lines(List<? extends Component> components) {
        return components.stream().map(this::text).toList();
    }
}
