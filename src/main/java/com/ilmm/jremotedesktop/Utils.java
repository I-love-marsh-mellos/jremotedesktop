package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.HttpExchange;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.*;
import java.util.stream.Collectors;

public class Utils {
    public static Map<String, String> parseQueryParams(String query) {
        Map<String, String> params = new LinkedHashMap<>();
        if (query == null || query.isBlank()) {
            return params;
        }

        String cleanQuery = query.startsWith("?") ? query.substring(1) : query;

        for (String pair : cleanQuery.split("&")) {
            if (pair.isEmpty()) continue;

            String[] keyValue = pair.split("=", 2);
            String key = URLDecoder.decode(keyValue[0], StandardCharsets.UTF_8);
            String value = keyValue.length > 1 ? URLDecoder.decode(keyValue[1], StandardCharsets.UTF_8) : "";

            params.put(key, value);
        }
        return params;
    }

    public static String hashPassword(String password) throws NoSuchAlgorithmException, InvalidKeySpecException {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);

        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 100_000, 256);
        byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();

        Base64.Encoder enc = Base64.getEncoder();
        return enc.encodeToString(salt) + ":" + enc.encodeToString(hash);
    }

    public static boolean verifyPassword(String password, String stored) throws Exception {
        String[] parts = stored.split(":");
        if (parts.length != 2) {
            System.out.println("Possibly corrupted password in config");
            return false;
        }
        byte[] salt = Base64.getDecoder().decode(parts[0]);
        byte[] expectedHash = Base64.getDecoder().decode(parts[1]);

        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 100_000, 256);
        byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();

        return MessageDigest.isEqual(hash, expectedHash);
    }

    public static Map<String, String> parseCookieHeader(String cookieHeader) {
        Map<String, String> cookies = new HashMap<>();
        if (cookieHeader == null || cookieHeader.isBlank()) {
            return cookies;
        }

        String[] pairs = cookieHeader.split(";");
        for (String pair : pairs) {
            String[] keyValue = pair.trim().split("=", 2); // Limit to 2 in case value contains '='
            if (keyValue.length == 2) {
                cookies.put(keyValue[0].trim(), keyValue[1].trim());
            }
        }
        return cookies;
    }

    public static void jsonResponse(int rcode, HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(rcode, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        byte[] aBytes = a.getBytes(StandardCharsets.UTF_8);
        byte[] bBytes = b.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(aBytes, bBytes);
    }

    public static Map<String, String> parseClientCookies(String cookieHeader) {
        if (cookieHeader == null || cookieHeader.isBlank()) {
            return Collections.emptyMap();
        }

        Map<String, String> cookies = new HashMap<>();
        String[] pairs = cookieHeader.split(";");

        for (String pair : pairs) {
            String[] parts = pair.trim().split("=", 2);
            if (parts.length == 2) {
                cookies.put(parts[0].trim(), parts[1].trim());
            }
        }
        return cookies;
    }

    public static boolean isPathUnsafe(File baseDir, File userInput) {
        try {
            String basePath = baseDir.getAbsolutePath();
            String resolvedPath = userInput.toPath().normalize().toFile().getAbsolutePath();
            return !resolvedPath.startsWith(basePath);
        } catch (Exception e) {
            return false;
        }
    }

    public static String getHostname() {
        try {
            InetAddress localHost = InetAddress.getLocalHost();
            return localHost.getHostName();
        } catch (UnknownHostException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static byte[] readFile(String resourcePath) throws IOException {
        try (InputStream is = Utils.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IllegalArgumentException("File not found in JAR: " + resourcePath);
            }

            return is.readAllBytes();
        }
    }

    public static List<String> getAccessibleIPs() {
        List<String> ipList = new ArrayList<>();
        try {
            for (NetworkInterface netInterface : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                // Skip interfaces that are turned off or virtual/unusable
                if (!netInterface.isUp()) {
                    continue;
                }

                for (InetAddress address : Collections.list(netInterface.getInetAddresses())) {
                    // Keep only standard IPv4 addresses (e.g., 127.0.0.1, 192.168.1.50)
                    if (address instanceof Inet4Address) {
                        ipList.add(address.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            e.printStackTrace();
        }
        return ipList;
    }
}