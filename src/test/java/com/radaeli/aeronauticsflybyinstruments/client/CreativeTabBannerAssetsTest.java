package com.radaeli.aeronauticsflybyinstruments.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.radaeli.aeronauticsflybyinstruments.CreativeTabSections;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.junit.jupiter.api.Test;

/** The creative tab sections: banner texture (guide §12.1), titles in both languages and item coverage. */
class CreativeTabBannerAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";
    /** Guide §5 ramps the banner uses: brass, dark wood, industrial iron, dark lens outline. */
    private static final Set<Integer> PALETTE = Set.of(0x592424, 0x724731, 0x9E6947, 0xBF8E55, 0xCEA05A, 0xE4B763,
            0xF7CB6C, 0xFFEB8C, 0x301E0E, 0x3A2411, 0x442B15, 0x4F3118, 0x53381A, 0x5A3E1E, 0x353438, 0x3F3E42, 0x4F4F4F,
            0x595858, 0x676161, 0x757171);

    @Test
    void bannerIsOneSlotRowWithItsFramesStackedInThePalette() throws Exception {
        var stream = getClass().getResourceAsStream(ROOT + "textures/gui/creative_section_banner.png");
        assertNotNull(stream);
        var image = ImageIO.read(stream);
        assertEquals(CreativeTabBanners.WIDTH, image.getWidth());
        assertEquals(CreativeTabBanners.HEIGHT * CreativeTabBanners.FRAMES, image.getHeight());
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                assertEquals(0xFF, argb >>> 24, "opaque at " + x + "," + y);
                assertTrue(PALETTE.contains(argb & 0xFFFFFF), "palette at " + x + "," + y);
            }
        }
        // Frame 0 is the idle look; every other frame carries the glint, so it differs.
        for (int f = 1; f < CreativeTabBanners.FRAMES; f++) {
            boolean differs = false;
            for (int y = 0; y < CreativeTabBanners.HEIGHT && !differs; y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    differs |= image.getRGB(x, y) != image.getRGB(x, f * CreativeTabBanners.HEIGHT + y);
                }
            }
            assertTrue(differs, "frame " + f + " animates");
        }
    }

    @Test
    void everySectionHasATitleInBothLanguages() throws Exception {
        for (var lang : new String[]{"en_us", "pt_br"}) {
            JsonObject json;
            try (var reader = new InputStreamReader(getClass().getResourceAsStream(ROOT + "lang/" + lang + ".json"),
                    StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            }
            for (var section : CreativeTabSections.SECTIONS) {
                assertTrue(json.has(section.titleKey()), lang + " " + section.titleKey());
            }
        }
    }

    @Test
    void sectionsListEveryTabItemOnce() {
        var ids = new HashSet<String>();
        int count = 0;
        for (var section : CreativeTabSections.SECTIONS) {
            assertTrue(!section.items().isEmpty(), section.id());
            for (var item : section.items()) {
                count++;
                assertTrue(ids.add(((DeferredHolder<?, ?>) item).getId().toString()), "listed once: " + item);
            }
        }
        assertEquals(33, count, "the 33 items of the tab");
        assertEquals(5, CreativeTabSections.SECTIONS.size());
    }
}
