package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.ConfigureLampLinkPayload;
import com.radaeli.aeronauticsflybyinstruments.network.PanelActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.PanelScreenPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PanelScreenTest {
    private PanelScreenPayload buzzer() {
        return new PanelScreenPayload(BlockPos.ZERO,0,0,"buzzer","caution",80,"ok",false,1,0,"",UUID.randomUUID());
    }
    @Test void choosingAnIndicationAppliesImmediatelyWithTheModuleToken() {
        var sent=new ArrayList<PanelActionPayload>();
        var p=buzzer(); var screen=new PanelScreen(p,sent::add,()->{});
        screen.chooseIndication("warning");
        assertEquals(1,sent.size()); assertEquals("indication",sent.getFirst().action());
        assertEquals("warning",sent.getFirst().channel());
        assertEquals(p.interactionToken(),sent.getFirst().interactionToken());
    }
    @Test void eachSectionTitleAppearsOnce() {
        var lamp = new PanelScreenPayload(BlockPos.ZERO,0,0,"lamp","caution",100,"ok",false,1,0,"",UUID.randomUUID());
        for (var payload : List.of(buzzer(), lamp)) {
            var titles = new PanelScreen(payload, a -> {}, () -> {}).build().lines.stream()
                    .filter(HudPanel.Section.class::isInstance)
                    .map(line -> ((HudPanel.Section) line).title()).toList();
            assertEquals(titles.stream().distinct().toList(), titles, payload.moduleType());
        }
    }
    @Test void onlyARedstoneLinkLampHasFrequencySlots() {
        var lamp = new PanelScreenPayload(BlockPos.ZERO,0,0,"lamp","caution",100,"ok",false,1,0,"",UUID.randomUUID());
        for (var payload : List.of(buzzer(), lamp)) {
            assertFalse(new PanelScreen(payload, a -> {}, () -> {}).build().hasLink(), payload.moduleType());
        }
    }
    @Test void volumeIsSentOnceWhenTheScreenCloses() {
        var sent=new ArrayList<PanelActionPayload>();
        var screen=new PanelScreen(buzzer(),sent::add,()->{});
        screen.stepVolume(10); screen.stepVolume(10); screen.stepVolume(10);
        assertTrue(sent.isEmpty());
        screen.removed(); screen.removed();
        assertEquals(1,sent.size()); assertEquals("volume",sent.getFirst().action());
        assertEquals(100,sent.getFirst().volume());
    }
    @Test void unchangedVolumeSendsNothing() {
        var sent=new ArrayList<PanelActionPayload>();
        var screen=new PanelScreen(buzzer(),sent::add,()->{});
        screen.removed();
        assertTrue(sent.isEmpty());
    }
    @Test void testSoundPreviewsTheCurrentVolume() {
        var sent=new ArrayList<PanelActionPayload>();
        var screen=new PanelScreen(buzzer(),sent::add,()->{});
        screen.stepVolume(-30); screen.send("test_buzzer");
        assertEquals("test_buzzer",sent.getFirst().action()); assertEquals(50,sent.getFirst().volume());
    }
    @Test void redstoneLinkLampSendsLinkConfigOnFrequencyMinPowerAndColorChange() {
        var actions = new ArrayList<PanelActionPayload>();
        var links = new ArrayList<ConfigureLampLinkPayload>();
        var payload = new PanelScreenPayload(BlockPos.ZERO, 0, 1, "lamp", "redstone_link", 100, "ok", false, 1, 0,
                "", UUID.randomUUID(), ItemStack.EMPTY, ItemStack.EMPTY, 1, "amber");
        var screen = new PanelScreen(payload, actions::add, links::add, () -> {});
        assertTrue(screen.build().hasLink());
        screen.setLinkFrequency(new ItemStack(Items.REDSTONE), ItemStack.EMPTY);
        screen.setLinkFrequency(new ItemStack(Items.REDSTONE), new ItemStack(Items.GOLD_INGOT));
        screen.setLinkFrequency(new ItemStack(Items.REDSTONE), new ItemStack(Items.GOLD_INGOT));
        screen.stepMinPower(4);
        screen.toggleLinkColor();
        assertEquals(4, links.size());
        var last = links.getLast();
        assertTrue(ItemStack.isSameItem(new ItemStack(Items.REDSTONE), last.first()));
        assertTrue(ItemStack.isSameItem(new ItemStack(Items.GOLD_INGOT), last.second()));
        assertEquals(5, last.minPower());
        assertEquals("red", last.color());
        assertEquals(payload.interactionToken(), last.interactionToken());
        assertTrue(actions.isEmpty());
    }
    @Test void luaLampIndicationIsSelectableAndBuildsCleanly() {
        var actions = new ArrayList<PanelActionPayload>();
        var payload = new PanelScreenPayload(BlockPos.ZERO, 1, 2, "lamp", "caution", 100, "ok", false, 1, 0,
                "", UUID.randomUUID());
        var screen = new PanelScreen(payload, actions::add, () -> {});
        screen.chooseIndication("lua");
        assertEquals(1, actions.size());
        assertEquals("indication", actions.getFirst().action());
        assertEquals("lua", actions.getFirst().channel());

        var luaPayload = new PanelScreenPayload(BlockPos.ZERO, 1, 2, "lamp", "lua", 100, "ok", false, 1, 1,
                "", UUID.randomUUID());
        var luaScreen = new PanelScreen(luaPayload, actions::add, () -> {});
        assertNotNull(luaScreen.build());
    }
}
