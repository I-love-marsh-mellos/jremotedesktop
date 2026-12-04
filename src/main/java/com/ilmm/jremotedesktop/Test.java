package com.ilmm.jremotedesktop;

import java.awt.*;
import java.awt.event.KeyEvent;

public class Test {
    public static void main(String[] args) throws AWTException {
        Robot robot = new Robot();

        // Type '<' (Shift + Comma)
        robot.keyPress(KeyEvent.VK_SHIFT);
        robot.keyPress(KeyEvent.VK_COMMA);
        robot.keyRelease(KeyEvent.VK_COMMA);
        robot.keyRelease(KeyEvent.VK_SHIFT);

        // Type '>' (Shift + Period)
        robot.keyPress(KeyEvent.VK_SHIFT);
        robot.keyPress(KeyEvent.VK_PERIOD);
        robot.keyRelease(KeyEvent.VK_PERIOD);
        robot.keyRelease(KeyEvent.VK_SHIFT);
    }
}
