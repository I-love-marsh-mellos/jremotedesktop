package com.ilmm.jremotedesktop;

import com.ilmm.jremotedesktop.auth.AuthRegistry;

import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.Map;

public class WSHandler implements WebSocketListener {
    private final KeyRequestHandler keyRequestHandler;
    private final Input input;
    private final HashMap<WebSocketServer.WebSocketConnection, Capabilities> sessions = new HashMap<>();

    public WSHandler(AuthRegistry registry, KeyRequestHandler keyRequestHandler, Input input) {
        this.keyRequestHandler = keyRequestHandler;
        this.input = input;
    }

    @Override
    public void onOpen(WebSocketServer.WebSocketConnection conn, Map<String, String> headers) {

    }

    @Override
    public void onMessage(WebSocketServer.WebSocketConnection conn, String message) {
        Map<String, String> params = Utils.parseQueryParams(message);
        String type = params.get("type");
        if (type == null) return;

        if (type.equals("auth")) {
            Capabilities capabilities = keyRequestHandler.validKeys().remove(params.get("key"));
            if (capabilities != null) {
                conn.send("authenticated");
                sessions.put(conn, capabilities);
            } else {
                conn.send("unauthenticated");
                conn.close();
            }
        }

        Capabilities caps = sessions.get(conn);
        if (caps == null) {
            return;
        }

        if (caps.hasMouseInput()) {
            switch (type) {
                case "m-move": {
                    int x = Integer.parseInt("x");
                    int y = Integer.parseInt("y");
                    input.mouseMove(x, y);
                    break;
                }
                case "m-release":
                case "m-press": {
                    String button = params.get("btn"); // primary, secondary, middle
                    int b = 0;
                    switch (button) {
                        case "primary": {
                            b = MouseEvent.BUTTON1;
                            break;
                        }
                        case "secondary": {
                            b = MouseEvent.BUTTON2;
                            break;
                        }
                        case "middle": {
                            b = MouseEvent.BUTTON3;
                            break;
                        }
                    }

                    if (type.equals("m-press")) {
                        input.mousePress(b);
                    } else {
                        input.mouseRelease(b);
                    }
                    break;
                }
            }
        }

        if (caps.hasKeyboardInput()) {
            switch (type) {
                case "k-release":
                case "k-press": {
                    String button = params.get("btn"); // primary, secondary, middle

                    if (type.equals("k-press")) {
                        input.keyPress(button);
                    } else {
                        input.keyRelease(button);
                    }
                    break;
                }
            }
        }
    }

    @Override
    public void onClose(WebSocketServer.WebSocketConnection conn) {
        sessions.remove(conn);
        input.releaseAll();
    }
}