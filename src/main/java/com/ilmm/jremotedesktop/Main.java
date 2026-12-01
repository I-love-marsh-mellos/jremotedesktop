package com.ilmm.jremotedesktop;

import com.ilmm.jremotedesktop.auth.AuthRegistry;
import com.ilmm.jremotedesktop.auth.NoLogin;
import com.ilmm.jremotedesktop.auth.UsernamePasswordLogin;
import com.sun.net.httpserver.HttpServer;

import java.awt.*;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class Main {
    public static final String APPLICATION_NAME = "jremotedesktop";
    public static final int FRAME_RATE = 30;
    public static MpegCapture capture;
    public static Config config;
    public static File APPDATA = AppDataDir.getAppDataDirectory(APPLICATION_NAME);

    public static void main(String[] args) {
        File file = new File(APPDATA, "config.txt");
        System.out.println("Config file " + file.getAbsolutePath());
        try {
            config = new Config(file);
        } catch (IOException e) {
            e.printStackTrace();
        }

        if (GraphicsEnvironment.isHeadless()) {
            diagnoseHeadlessEnvironment();
            return;
        }

        try {
            Robot robot = new Robot();

            if (isWaylandSession()) {
                System.err.println("Warning: Wayland session detected. Screen capture and input " +
                        "may be blocked by your desktop compositor.");
            }

            capture = new MpegCapture(robot, new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()), ImageFormat.JPG);
            capture.setAutoStartStop(true);
        } catch (HeadlessException e) {
            diagnoseHeadlessEnvironment();
            return;
        } catch (AWTException e) {
            System.err.println("Display server found, but AWT initialization failed: " + e.getMessage());
            return;
        } catch (AWTError | InternalError e) {
            System.err.println("Failed to connect to the X11 display server: " + e.getMessage());
            return;
        }

        try {
            int port = config.getAsInt("port", 9000);
            HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
            server.start();

            AuthRegistry registry = new AuthRegistry();
            registry.register(new UsernamePasswordLogin());
            registry.register(new NoLogin());

            KeyRequestHandler keyRequestHandler = new KeyRequestHandler();

            AuthHandler auth = AuthHandler.newAuthHandler(registry, new VideoHandler(), new UnauthorizedHandler());
            server.createContext("/assets", new AssetsDirectory(new File("src/main/java/com/ilmm/jremotedesktop/web/assets"), "/assets"));
            server.createContext("/api/video", auth);
            server.createContext("/api/key", AuthHandler.fromExisting(auth, keyRequestHandler));
            server.createContext("/api/hostname", AuthHandler.fromExisting(auth, exchange -> {
                byte[] bytes = config.getProperties().getProperty("server-name", Utils.getHostname()).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }));
            server.createContext("/", AuthHandler.fromExisting(auth, exchange -> {
                File file1 = new File("src/main/java/com/ilmm/jremotedesktop/web/index.html");
                if (file1.exists()) {
                    exchange.sendResponseHeaders(200, file1.length());
                    try (FileInputStream fis = new FileInputStream(file1)) {
                        fis.transferTo(exchange.getResponseBody());
                    }
                    exchange.close();
                }
            }));

            WebSocketServer ws = new WebSocketServer(new InetSocketAddress(port + 1));
            ws.start();
            ws.setListener(new WSHandler(registry, keyRequestHandler, new Input(new Robot())));
        } catch (BindException e) {
            System.out.println("Server address is already in use");
            System.out.println(e.getMessage());
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (AWTException e) {
            System.out.println("AWT Exception");
            throw new RuntimeException(e);
        }
    }

    private static boolean isWaylandSession() {
        String waylandDisplay = System.getenv("WAYLAND_DISPLAY");
        String sessionType = System.getenv("XDG_SESSION_TYPE");
        return (waylandDisplay != null && !waylandDisplay.isBlank())
                || "wayland".equalsIgnoreCase(sessionType);
    }

    private static void diagnoseHeadlessEnvironment() {
        System.err.println("Could not connect to a graphical display server.");

        String x11Display = System.getenv("DISPLAY");
        boolean hasX11 = x11Display != null && !x11Display.isBlank();

        if (Boolean.getBoolean("java.awt.headless")) {
            System.err.println("JVM was explicitly started in headless mode (-Djava.awt.headless=true).");
        } else if (isWaylandSession() && !hasX11) {
            System.err.println("Wayland session detected, but DISPLAY is unset. This program requires XWayland.");
        } else if (!isWaylandSession() && !hasX11) {
            System.err.println("No graphical session detected (both DISPLAY and WAYLAND_DISPLAY are unset).");
        }
    }
}