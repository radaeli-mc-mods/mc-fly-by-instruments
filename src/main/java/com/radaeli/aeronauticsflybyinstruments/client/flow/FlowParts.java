package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.ruilib.ui.Alignment;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.Button;
import com.radaeli.ruilib.ui.Label;
import com.radaeli.ruilib.ui.TextField;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContainer;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiIcon;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiPalette;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiText;
import com.radaeli.ruilib.ui.UiTextStyle;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.Column;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Small pieces the panels of the flow editor are made of. */
final class FlowParts {
    static final int LINE = 15;

    private FlowParts() {
    }

    /** A name on the left and its control on the right, on one line. */
    static final class Pair extends UiContainer {
        private final UiComponent label;
        private final UiComponent control;

        private final Component name;

        Pair(Component label, UiComponent control) {
            this.name = label;
            this.label = add(new Label(label).setOverflow(UiText.Overflow.ELLIPSIS, 1));
            this.control = add(control);
        }

        Pair(UiComponent left, UiComponent control) {
            this.name = Component.empty();
            this.label = add(left);
            this.control = add(control);
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, stacks(font, maxWidth) ? LINE + 11 : LINE).constrain(maxWidth, maxHeight);
        }

        /** A name too long for its half has a line of its own, and the control goes under it. */
        private boolean stacks(Font font, int width) {
            return font.width(name) > width * 9 / 20 - 4;
        }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            Bounds at = bounds();
            if (stacks(font, at.width()) && at.height() > LINE) {
                label.layout(font, theme, new Bounds(at.x(), at.y() + 2, at.width(), 9));
                control.layout(font, theme, new Bounds(at.x(), at.y() + 11, at.width(), at.height() - 11));
                return;
            }
            int left = at.width() * 9 / 20;
            int inset = label instanceof Label ? 4 : 1;
            label.layout(font, theme, new Bounds(at.x(), at.y() + inset, Math.max(1, left - 4), at.height() - inset - 1));
            control.layout(font, theme, new Bounds(at.x() + left, at.y(), at.width() - left, at.height()));
        }
    }

    /** A flat line that can be clicked: a light, a name, and a value that is asked for every frame. */
    static final class Line extends UiComponent {
        private final Component name;
        private final Supplier<Component> value;
        @Nullable private final Runnable action;
        @Nullable private UiIcon icon;
        private int color;
        private int tint;
        private int light;
        private boolean selected;
        private boolean pressed;

        Line(Component name, Supplier<Component> value, @Nullable Runnable action) {
            this.name = name;
            this.value = value;
            this.action = action;
        }

        Line icon(UiIcon icon, int color) {
            this.icon = icon;
            this.color = color;
            return this;
        }

        Line tint(int color) {
            tint = color;
            return this;
        }

        /** A light at the end: 0 for none, 1 for off, or its color. */
        Line light(int color) {
            light = color;
            return this;
        }

        Line selected(boolean on) {
            selected = on;
            return this;
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, 13).constrain(maxWidth, maxHeight);
        }

        @Override
        public void render(UiContext context) {
            UiPalette palette = context.theme().palette();
            Bounds at = bounds();
            boolean hovered = action != null && at.contains(context.mouseX(), context.mouseY());
            if (hovered || selected || isFocused()) UiPaint.rect(context, at, selected ? palette.button() : palette.buttonHover());
            if (isFocused()) UiPaint.outline(context, at, palette.focus());
            int left = at.x() + 2, right = at.right() - 2;
            if (icon != null) {
                icon.render(context, left, at.centerY() - icon.height(context.font(), context.theme()) / 2, color);
                left += 12;
            }
            if (light != 0) {
                Bounds dot = new Bounds(right - 5, at.centerY() - 2, 5, 5);
                if (light == 1) UiPaint.outline(context, dot, palette.mutedText());
                else UiPaint.rect(context, dot, light);
                right -= 8;
            }
            Component shown = value.get();
            int room = right - left, wide = context.font().width(shown);
            if (wide > 0) {
                int most = Math.max(room / 3, room - context.font().width(name) - 6);
                var text = UiText.ellipsize(context.font(), shown, most);
                UiPaint.text(context, text, right - Math.min(wide, context.font().width(text)), at.y() + 3, palette.mutedText(), UiTextStyle.BODY);
                room -= Math.min(wide, most) + 6;
            }
            UiPaint.text(context, UiText.ellipsize(context.font(), name, Math.max(1, room)), left, at.y() + 3,
                    tint != 0 ? tint : palette.text(), UiTextStyle.BODY);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            pressed = button == 0 && action != null;
            return pressed;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            if (!pressed || button != 0) return false;
            pressed = false;
            if (bounds().contains(mouseX, mouseY)) action.run();
            return true;
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (action == null || keyCode != GLFW.GLFW_KEY_ENTER && keyCode != GLFW.GLFW_KEY_SPACE && keyCode != GLFW.GLFW_KEY_KP_ENTER) return false;
            action.run();
            return true;
        }

        @Override
        public boolean isFocusable() {
            return action != null;
        }
    }

    /** A text that is kept when the player is done with it: Enter, or going elsewhere. */
    static final class Entry extends TextField {
        private final Consumer<String> done;
        private String kept;
        private Runnable enter = () -> { };

        Entry(Component hint, String text, int length, Consumer<String> done) {
            super(hint);
            this.done = done;
            setMaxLength(length);
            setValue(text);
            kept = text;
        }

        /** What Enter does besides keeping the text, as in a dialog. */
        Entry onEnter(Runnable enter) {
            this.enter = enter;
            return this;
        }

        void keep() {
            if (kept.equals(value())) return;
            kept = value();
            done.accept(kept);
        }

        @Override
        public void setFocused(boolean focused) {
            boolean left = isFocused() && !focused;
            super.setFocused(focused);
            if (left) keep();
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (keyCode != GLFW.GLFW_KEY_ENTER && keyCode != GLFW.GLFW_KEY_KP_ENTER) return super.keyPressed(keyCode, scanCode, modifiers);
            keep();
            enter.run();
            return true;
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, LINE).constrain(maxWidth, maxHeight);
        }
    }

    /** One thing at a time on the same place. */
    static final class Pages extends UiContainer {
        private UiComponent shown;

        void show(UiComponent page) {
            if (page == shown) return;
            if (shown != null) remove(shown);
            shown = add(page);
        }

        UiComponent shown() {
            return shown;
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, maxHeight);
        }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            if (shown != null) shown.layout(font, theme, bounds());
        }
    }

    static Button button(Component label, Runnable action) {
        Button button = new Button(label, action);
        button.setPreferredSize(null, LINE);
        return button;
    }

    static Label heading(Component text) {
        return new Label(text, com.radaeli.aeronauticsflybyinstruments.client.FbiTheme.BRASS);
    }

    static Label note(Component text) {
        return new Label(text, com.radaeli.aeronauticsflybyinstruments.client.FbiTheme.CANVAS).setOverflow(UiText.Overflow.WRAP, 12);
    }

    static Column column(UiComponent... parts) {
        Column column = new Column(3, Alignment.START, Alignment.STRETCH);
        for (UiComponent part : parts) column.add(part);
        return column;
    }
}
