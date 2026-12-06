
package com.ilmm.jremotedesktop;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Properties;
import java.util.Scanner;

public class QuickSetup {
    static void setup(Config config) {
        Properties properties = config.getProperties();
        Scanner scanner = new Scanner(System.in);

        System.out.println("Quick Setup Wizard");
        System.out.println("Press Enter to use the default value.\n");

        // Server name
        String defaultName = "jremotedesktop";

        try {
            if (Utils.getHostname() != null) {
                defaultName = Utils.getHostname();
            };
        } catch (Exception ignored) {}

        String serverName = ask(scanner, "Server name", defaultName);
        properties.setProperty("server-name", serverName);

        // Port
        int port = askInt(scanner, "Server port", 9000, 1, 65535);
        properties.setProperty("port", String.valueOf(port));

        // Host
        String host;
        while (true) {
            host = ask(scanner, "Host address", "127.0.0.1");

            if (isValidHost(host)) {
                break;
            }

            System.out.println("Invalid host address. Please enter a valid IPv4, IPv6, or hostname.");
        }

        properties.setProperty("host", host);

        // Login configuration
        System.out.println("\nLogin Configuration");
        System.out.println("Leave username blank to disable username/password login.");

        String username = ask(scanner, "Username", "");
        String password = "";

        if (!username.isBlank()) {
            password = ask(scanner, "Password", "");
        }

        properties.setProperty("login-username", username);
        try {
            properties.setProperty("login-password", Utils.hashPassword(password));
        } catch (Exception e) {
            System.out.println("Unable to hash password (This error shouldn't be possible)");
            e.printStackTrace();
        }

        // Login capabilities
        System.out.println("\nLogin Capabilities");

        int loginCapabilities = 0;

        if (askYesNo(scanner, "Allow display viewing?", true)) {
            loginCapabilities |= Capabilities.VIEW_DISPLAY;
        }

        if (askYesNo(scanner, "Allow mouse input?", true)) {
            loginCapabilities |= Capabilities.MOUSE_INPUT;
        }

        if (askYesNo(scanner, "Allow keyboard input?", true)) {
            loginCapabilities |= Capabilities.KEYBOARD_INPUT;
        }

        if (askYesNo(scanner, "Allow clipboard access?", true)) {
            loginCapabilities |= Capabilities.CLIPBOARD;
        }

        properties.setProperty("login-capabilities", String.valueOf(loginCapabilities));

        // No-login capabilities
        System.out.println("\nNo-Login Capabilities");

        int noLoginCapabilities = 0;

        if (askYesNo(scanner, "Allow display viewing without login?", false)) {
            noLoginCapabilities |= Capabilities.VIEW_DISPLAY;
        }

        if (askYesNo(scanner, "Allow mouse input without login?", false)) {
            noLoginCapabilities |= Capabilities.MOUSE_INPUT;
        }

        if (askYesNo(scanner, "Allow keyboard input without login?", false)) {
            noLoginCapabilities |= Capabilities.KEYBOARD_INPUT;
        }

        if (askYesNo(scanner, "Allow clipboard access without login?", false)) {
            noLoginCapabilities |= Capabilities.CLIPBOARD;
        }

        properties.setProperty("no-login-capabilities", String.valueOf(noLoginCapabilities));

        // Image format
        System.out.println("\nImage Configuration");
        System.out.println("Available formats: jpg, png");

        String imageFormat;

        while (true) {
            imageFormat = ask(scanner, "Image format", "jpg").toLowerCase();

            if (imageFormat.equals("jpg") || imageFormat.equals("png")) {
                break;
            }

            System.out.println("Invalid format. Please enter jpg or png.");
        }

        properties.setProperty("image-format", imageFormat);

        // Finished
        System.out.println("Setup Complete!");
    }


    private static boolean isValidHost(String host) {
        if (host == null || host.isBlank()) {
            return false;
        }

        host = host.trim();

        // IPv6 addresses (including bracketed IPv6)
        String address = host;

        if (address.startsWith("[") && address.endsWith("]")) {
            address = address.substring(1, address.length() - 1);
        }

        if (address.contains(":")) {
            try {
                return InetAddress.getByName(address) instanceof java.net.Inet6Address;
            } catch (Exception ignored) {
                return false;
            }
        }

        // IPv4 addresses
        if (host.matches("[0-9.]+")) {
            try {
                return InetAddress.getByName(host) instanceof java.net.Inet4Address;
            } catch (Exception ignored) {
                return false;
            }
        }

        // Hostnames
        return host.matches("(?i)^(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)*[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$");
    }

    private static String ask(Scanner scanner, String question, String defaultValue) {
        String displayDefault = defaultValue.isEmpty() ? "none" : defaultValue;
        System.out.print(question + " [" + displayDefault + "]: ");
        String input = scanner.nextLine().trim();
        return input.isEmpty() ? defaultValue : input;
    }

    private static int askInt(Scanner scanner, String question, int defaultValue, int min, int max) {
        while (true) {
            System.out.print(question + " [" + defaultValue + "]: ");

            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                return defaultValue;
            }

            try {
                int value = Integer.parseInt(input);

                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {}

            System.out.println("Invalid number. Please enter a value between " + min + " and " + max + ".");
        }
    }

    private static boolean askYesNo(Scanner scanner, String question, boolean defaultValue) {
        String defaultText = defaultValue ? "Y/n" : "y/N";

        while (true) {
            System.out.print(question + " [" + defaultText + "]: ");

            String input = scanner.nextLine().trim().toLowerCase();

            if (input.isEmpty()) {
                return defaultValue;
            }

            if (input.equals("y") || input.equals("yes")) {
                return true;
            }

            if (input.equals("n") || input.equals("no")) {
                return false;
            }

            System.out.println("Please answer yes or no.");
        }
    }

    public static void main(String[] args) throws IOException {
        Config config = new Config(new File(AppDataDir.getAppDataDirectory("jremotedesktop"), "config.txt"));
        setup(config);
        System.out.println();
        config.save();
    }
}