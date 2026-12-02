package net.shattergui.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DoubleClickTest {
    @Test
    void quickSecondClickOnTheSameSpot() {
        DoubleClick d = new DoubleClick();
        assertFalse(d.press(1000, 50, 60, 0));
        assertTrue(d.press(1000 + DoubleClick.INTERVAL_MS - 1, 51, 59, 0));
    }

    @Test
    void slowSecondClickIsSingle() {
        DoubleClick d = new DoubleClick();
        assertFalse(d.press(1000, 50, 60, 0));
        assertFalse(d.press(1000 + DoubleClick.INTERVAL_MS, 50, 60, 0));
        assertTrue(d.press(1000 + DoubleClick.INTERVAL_MS + 100, 50, 60, 0));
    }

    @Test
    void anotherSpotOrButtonIsSingle() {
        DoubleClick d = new DoubleClick();
        assertFalse(d.press(1000, 50, 60, 0));
        assertFalse(d.press(1050, 150, 60, 0));
        assertFalse(d.press(1100, 150, 60 + DoubleClick.SLOP + 1, 0));
        assertFalse(d.press(1150, 150, 60 + DoubleClick.SLOP + 1, 1));
        assertTrue(d.press(1200, 150, 60 + DoubleClick.SLOP + 1, 1));
    }

    @Test
    void thirdClickStartsOver() {
        DoubleClick d = new DoubleClick();
        assertFalse(d.press(1000, 10, 10, 0));
        assertTrue(d.press(1100, 10, 10, 0));
        assertFalse(d.press(1200, 10, 10, 0));
        assertTrue(d.press(1300, 10, 10, 0));
    }

    @Test
    void dragOrScrollCancels() {
        DoubleClick d = new DoubleClick();
        assertFalse(d.press(1000, 10, 10, 0));
        d.moved(11, 11);
        assertTrue(d.press(1050, 10, 10, 0));
        assertFalse(d.press(2000, 10, 10, 0));
        d.moved(30, 10);
        assertFalse(d.press(2050, 10, 10, 0));
        d.reset();
        assertFalse(d.press(2100, 10, 10, 0));
    }
}
