package com.ilmm.jremotedesktop;

import java.awt.*;
import java.util.HashSet;
import java.util.Set;

public class Input {
    private final Robot robot;
    private final Set<Integer> pressedKeys = new HashSet<>();
    private final Set<Integer> pressedButtons = new HashSet<>();


    public Input(Robot robot) {
        this.robot = robot;
    }

    public void mouseMove(int x, int y) {
        robot.mouseMove(x, y);
    }

    public void mousePress(int b) {
        robot.mousePress(b);
        pressedButtons.add(b);
    }

    public void mouseRelease(int b) {
        robot.mouseRelease(b);
        pressedButtons.remove(b);
    }

    public void releaseAll() {
        for (Integer button : pressedButtons) {
            robot.mouseRelease(button);
        }
    }
}