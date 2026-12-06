package com.ilmm.jremotedesktop;

import com.ilmm.jremotedesktop.auth.AuthRegistry;
import com.ilmm.jremotedesktop.auth.NoLogin;
import com.ilmm.jremotedesktop.auth.UsernamePasswordLogin;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class Main {
    public static final String APPLICATION_NAME = "jremotedesktop";
    public static final int FRAME_RATE = 30;
    public static MpegCapture capture;
    public static Config config;
    public static File APPDATA = AppDataDir.getAppDataDirectory(APPLICATION_NAME);

    public static void main(String[] args) {
        String action = args.length > 0 ? args[0].toLowerCase() : "run";

        switch (action) {
            case "setup", "run" -> {
                // continue
            }
            case "help", "--help", "-h" -> printHelp();
            default -> {
                System.err.println("Unknown command: " + action);
                printHelp();
                System.exit(1); // Indicate an error to the OS
            }
        }

        File file = new File(APPDATA, "config.txt");
        System.out.println("Config file: " + file.getAbsolutePath());

        try {
            config = new Config(file);
        } catch (IOException e) {
            e.printStackTrace();
        }

        if (!file.exists() || action.equals("setup")) {
            System.out.println("Press Ctrl+C to cancel");
            QuickSetup.setup(config);
            try {
                config.save();
            } catch (IOException e) {
                System.out.println("Error saving config");
                e.printStackTrace();
            }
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

        Input input = null;
        try {
            int port = config.getAsInt("port", 9000);
            String host = config.getProperties().getProperty("host", "127.0.0.1");

            AuthRegistry registry = new AuthRegistry();
            registry.register(new UsernamePasswordLogin());
            registry.register(new NoLogin());

            KeyRequestHandler keyRequestHandler = new KeyRequestHandler();

            AuthHandler auth = AuthHandler.newAuthHandler(registry, new VideoHandler(), new UnauthorizedHandler());

            input = new Input(new Robot());
            WebSocketServer ws = new WebSocketServer(new InetSocketAddress(host, port));
            ws.start();
            ws.setListener(new WSHandler(keyRequestHandler, input));

            RouteHandler routeHandler = new RouteHandler();

            routeHandler.add("/api/video", auth);
            routeHandler.add("/api/key", AuthHandler.fromExisting(auth, keyRequestHandler));
            routeHandler.add("/assets", new JarAssetsDirectory("/web/assets", "/assets"));
            routeHandler.add("/", AuthHandler.fromExisting(auth, exchange -> {
                byte[] file1 = Utils.readFile("/web/index.html");
                if (file1 != null) {
                    exchange.sendResponseHeaders(200, file1.length);
                    exchange.getResponseBody().write(file1);
                } else {
                    System.out.println("/web/index.html not found in jar");
                    exchange.sendResponseHeaders(404, -1);
                }
                exchange.close();
            }));
            routeHandler.add("/api/hostname", AuthHandler.fromExisting(auth, exchange -> {
                byte[] bytes = config.getProperties().getProperty("server-name", Utils.getHostname()).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }));
            routeHandler.add("/login", new UnauthorizedHandler());

            ws.setHttpHandler(routeHandler);

            System.out.println("Server address: " + host + ":" + port);
            if (host.equals("0.0.0.0")) {
                List<String> accessibleIPs = Utils.getAccessibleIPs();
                System.out.println("Possible Server IPs");
                for (String ip : accessibleIPs) {
                    System.out.println("    http://" + ip + ":" + port);
                }
            } else {
                System.out.println("    http://" + host + ":" + port);
            }
        } catch (BindException e) {
            System.out.println(e.getMessage());
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (AWTException e) {
            System.out.println("AWT Exception");
            throw new RuntimeException(e);
        }

        Input finalInput = input;
        Runtime.getRuntime().addShutdownHook(new Thread(finalInput::releaseAll));

        System.out.println();

        Capabilities noLogin = new Capabilities(config.getAsInt("no-login-capabilities", 0));
        System.out.println("No-Login permissions: " + noLogin);

        Capabilities login = new Capabilities(config.getAsInt("login-capabilities", 0));
        System.out.println("Login permissions: " + login);
    }

    private static void printHelp() {
        String jarName = "jremotedesktop.jar"; // Fallback name if running from an IDE

        try {
            var uri = Main.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            Path path = Path.of(uri);

            if (Files.isRegularFile(path)) {
                jarName = path.getFileName().toString();
            }
        } catch (Exception ignored) {
            // Stick with fallback if security managers or unusual classloaders block it
        }

        System.out.printf("""
            Usage: java -jar %s <command>

            Commands:
              setup    Run the initial setup
              help     Show this help message
            %n""", jarName);
    }

    public static boolean isWaylandSession() {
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