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

    public void keyPress(String s) {
        int[] keys = JavaScriptToKeyEventMap.getKeyCombination(s);
        if (keys != null) {
            for (int key : keys) {
                keyPress(key);
            }

            if (keys.length == 0) System.out.println("Unknown Key " + s);
        }
    }

    public void keyRelease(String s) {
        int[] keys = JavaScriptToKeyEventMap.getKeyCombination(s);
        if (keys != null) {
            for (int key : keys) {
                keyRelease(key);
            }
        }
    }

    public void keyPress(int k) {
        robot.keyPress(k);
        pressedKeys.add(k);
    }

    public void keyRelease(int k) {
        robot.keyRelease(k);
        pressedKeys.add(k);
    }

    public void releaseAll() {
        for (int button : pressedButtons) {
            robot.mouseRelease(button);
        }

        for (int key : pressedKeys) {
            robot.keyRelease(key);
        }
    }

    public void mouseScroll(int delta) {
        robot.mouseWheel(delta);
    }
}