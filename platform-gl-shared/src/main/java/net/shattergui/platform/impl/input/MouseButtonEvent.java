package net.shattergui.platform.impl.input;

public record MouseButtonEvent(double x, double y, MouseButtonInfo buttonInfo) {
    public int button() {
        return buttonInfo.button();
    }

    public int modifiers() {
        return buttonInfo.modifiers();
    }
}
