package com.ilmm.jremotedesktop;

public record Capabilities(int setting, boolean guest) {
    public static final int VIEW_DISPLAY = 1;
    public static final int KEYBOARD_INPUT = 1 << 1;
    public static final int MOUSE_INPUT = 1 << 2;
    public static final int CLIPBOARD = 1 << 4;

    public Capabilities(int setting) {
        this(setting, true);
    }

    public boolean hasViewDisplay() {
        return (setting & VIEW_DISPLAY) != 0;
    }

    public boolean hasKeyboardInput() {
        return (setting & KEYBOARD_INPUT) != 0;
    }

    public boolean hasMouseInput() {
        return (setting & MOUSE_INPUT) != 0;
    }
    public boolean hasClipboard() {
        return (setting & CLIPBOARD) != 0;
    }

    public boolean hasAnything() {
        return hasViewDisplay() || hasKeyboardInput() || hasMouseInput() || hasClipboard();
    }

    public int getMask() {
        return setting;
    }

    @Override
    public String toString() {
        if (!hasAnything()) return "nothing";
        StringBuilder sb = new StringBuilder();
        if (hasKeyboardInput()) sb.append("keyboard,");
        if (hasMouseInput()) sb.append("mouse,");
        if (hasViewDisplay()) sb.append("display,");
        if (hasClipboard()) sb.append("clipboard,");

        return sb.substring(0, sb.length() - 1);
    }
}