package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.client.FbiTheme;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodeType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiIcon;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.graph.PinShape;
import com.radaeli.ruilib.ui.graph.PinType;
import net.minecraft.client.gui.Font;

/** Icons by category, and a shape and color by type of value (visual guide §12.2). */
enum FlowLook implements UiIcon {
    TRIGGER(0xFFCEA05A, "..#####..", ".#.....#.", "#...#...#", "#...#...#", "#...###.#", "#.......#", "#.......#", ".#.....#.", "..#####.."),
    SENSOR(0xFF9CC2F0, ".........", "..#####..", ".#..#..#.", "#...#...#", "#..#....#", "#.##....#", "#.......#", "#########", "........."),
    PORT(0xFFE09A7C, "#####....", "#####....", "#####.##.", "########.", "#########", "########.", "#####.##.", "#####....", "#####...."),
    MATH(0xFFCEC4B5, "......#..", ".######..", "......#..", ".........", ".........", "..#......", "..######.", "..#......", "........."),
    LOGIC(0xFFCEC4B5, "....#....", "...#.#...", "..#...#..", ".#.....#.", "#.......#", ".#.....#.", "..#...#..", "...#.#...", "....#...."),
    CONTROL(0xFFF6EDD8, "......###", "....##.#.", "...#.....", "####..###", "...#.....", "....##.#.", "......###", ".........", "........."),
    VARIABLE(0xFFCEC4B5, "#########", "#.......#", "#########", ".#.....#.", ".#.....#.", ".#.###.#.", ".#.....#.", ".#.....#.", ".#######."),
    TEXT(0xFFCEC4B5, ".........", "########.", "........#", "######...", ".........", "########.", ".........", "#####....", "........."),
    SUBFLOW(0xFFF6EDD8, "#####....", "#...#....", "#...####.", "#####...#", "........#", "....#####", "....#...#", "....#...#", "....#####"),
    FRAME(0xFFCEA05A, "###...###", "#.......#", "#.......#", ".........", ".........", ".........", "#.......#", "#.......#", "###...###"),
    NOTE(0xFFE0D2AE, "########.", "#......#.", "#.####.#.", "#......#.", "#.####.#.", "#......#.", "#.##.###.", "#....#...", "######..."),
    WARNING(0xFFE4B763, "....#....", "...###...", "...#.#...", "..##.##..", "..##.##..", ".#######.", ".###.###.", "#########", "#########"),
    KEYS(0xFFB6AEA1, ".........", "#########", "#.#.#.#.#", "#########", "##.#.#.##", "#########", "#.#####.#", "#########", ".........");

    static final PinType FLOW = new PinType("flow", PinShape.ARROW, 0xFFF6EDD8, true);
    private static final PinType NUMBER = new PinType("number", PinShape.CIRCLE, 0xFF4F8FE0, false);
    private static final PinType BOOL = new PinType("bool", PinShape.DIAMOND, 0xFFD67B5B, false);
    private static final PinType OPTION = new PinType("option", PinShape.HEXAGON, 0xFFA9D66B, false);
    private static final PinType WORDS = new PinType("text", PinShape.SQUARE, 0xFFE7A6D8, false);
    private static final PinType ANY = new PinType("any", PinShape.CIRCLE, 0xFFB6AEA1, false);
    static final int ONLINE = FbiTheme.BRASS_LIGHT;

    final int color;
    private final String[] pixels;

    FlowLook(int color, String... pixels) {
        this.color = color;
        this.pixels = pixels;
    }

    static PinType pin(FlowType type) {
        return switch (type) {
            case FLOW -> FLOW;
            case NUMBER -> NUMBER;
            case BOOL -> BOOL;
            case OPTION -> OPTION;
            case TEXT -> WORDS;
            case ANY -> ANY;
        };
    }

    static FlowLook of(FlowNode node) {
        if (node.type().equals(FlowNodes.DEVICE)) return device(node.device() == null ? "" : node.device().type());
        FlowNodeType type = FlowNodes.of(node.type());
        return type == null ? WARNING : valueOf(type.category().name());
    }

    static FlowLook device(String type) {
        return switch (type) {
            case "io_port", "flight_deck_lamp", "flight_deck_buzzer" -> PORT;
            default -> SENSOR;
        };
    }

    @Override
    public int width(Font font, UiTheme theme) {
        return 9;
    }

    @Override
    public int height(Font font, UiTheme theme) {
        return 9;
    }

    @Override
    public void render(UiContext context, int x, int y, int color) {
        for (int row = 0; row < pixels.length; row++) {
            for (int at = 0; at < 9; at++) {
                if (pixels[row].charAt(at) == '#') UiPaint.rect(context, new Bounds(x + at, y + row, 1, 1), color);
            }
        }
    }
}
