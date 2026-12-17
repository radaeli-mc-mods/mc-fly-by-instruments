package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.CreativeTabSections;
import com.radaeli.aeronauticsflybyinstruments.ModCreativeTabs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Section banners of the mod's creative tab (docs/visual-design-guide.md, creative tab banners). The mixins on the
 * creative screen call {@link #relayout} whenever the grid is filled and {@link #render} after the slots are drawn;
 * {@code ItemPickerMenuMixin} keeps {@link #topRow} in step with the scroll.
 */
public final class CreativeTabBanners {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID,
            "textures/gui/creative_section_banner.png");
    public static final int WIDTH = 162, HEIGHT = 18, FRAMES = 8;
    /** 3 ticks a frame, as the Simulated banners. */
    private static final long FRAME_MILLIS = 150;
    private static final int VISIBLE_ROWS = 5, GRID_X = 8, GRID_Y = 17;
    private static final int TITLE = 0xFFF6EDD8, OUTLINE = 0xFF13161D;

    /** Grid row shown at the top of the item area. */
    public static int topRow;
    private static List<CreativeTabSectionLayout.Banner> banners = List.of();
    private static Map<Item, Integer> sectionOf;
    /** When the mouse entered each hovered banner (section index -> millis); a banner plays from frame 0 on entry. */
    private static final Map<Integer, Long> hoverSince = new HashMap<>();

    public static boolean isOurTab(CreativeModeTab tab) {
        return tab == ModCreativeTabs.AERONAUTICS_FLY_BY_INSTRUMENTS.get();
    }

    /** Rewrites the menu's grid into sections when the selected tab is ours; clears the banners otherwise. */
    public static void relayout(CreativeModeTab selected, NonNullList<ItemStack> items) {
        if (!isOurTab(selected)) {
            banners = List.of();
            return;
        }
        var stacks = new ArrayList<ItemStack>();
        for (var stack : items) if (!stack.isEmpty()) stacks.add(stack);
        var result = CreativeTabSectionLayout.layout(stacks, stack -> sectionOf().getOrDefault(stack.getItem(), -1),
                CreativeTabSections.SECTIONS.size(), ItemStack.EMPTY);
        items.clear();
        items.addAll(result.slots());
        banners = result.banners();
    }

    private static Map<Item, Integer> sectionOf() {
        if (sectionOf == null) {
            var map = new IdentityHashMap<Item, Integer>();
            var sections = CreativeTabSections.SECTIONS;
            for (int i = 0; i < sections.size(); i++) {
                for (var entry : sections.get(i).items()) map.putIfAbsent(entry.get().asItem(), i);
            }
            sectionOf = map;
        }
        return sectionOf;
    }

    /** Draws the visible banners; the pose is already at the screen's top left (renderLabels). */
    public static void render(GuiGraphics graphics, Font font, CreativeModeTab selected, int mouseX, int mouseY) {
        if (!isOurTab(selected) || banners.isEmpty()) return;
        long now = Util.getMillis();
        for (var banner : banners) {
            int visibleRow = banner.row() - topRow;
            if (visibleRow < 0 || visibleRow >= VISIBLE_ROWS) {
                hoverSince.remove(banner.section());
                continue;
            }
            int x = GRID_X, y = GRID_Y + visibleRow * HEIGHT;
            boolean hovered = mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
            int frame = 0;
            if (hovered) {
                long since = hoverSince.computeIfAbsent(banner.section(), key -> now);
                frame = (int) ((now - since) / FRAME_MILLIS % FRAMES);
            } else {
                hoverSince.remove(banner.section());
            }
            graphics.blit(TEXTURE, x, y, 0, frame * HEIGHT, WIDTH, HEIGHT, WIDTH, HEIGHT * FRAMES);
            title(graphics, font, Component.translatable(CreativeTabSections.SECTIONS.get(banner.section()).titleKey()),
                    x + WIDTH / 2, y + (HEIGHT - font.lineHeight) / 2 + 1);
        }
    }

    /** Parchment text with a 1 px dark-lens outline, centred on {@code centreX}. */
    private static void title(GuiGraphics graphics, Font font, Component text, int centreX, int y) {
        int x = centreX - font.width(text) / 2;
        for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
            graphics.drawString(font, text, x + d[0], y + d[1], OUTLINE, false);
        }
        graphics.drawString(font, text, x, y, TITLE, false);
    }

    private CreativeTabBanners() {}
}
