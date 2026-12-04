package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class JarAssetsDirectory implements HttpHandler {
    private static final String HTTP_DATE_PATTERN = "EEE, dd MMM yyyy HH:mm:ss z";
    private final String resourceRoot;
    private final String urlPrefix;

    public JarAssetsDirectory(String resourceRoot, String urlPrefix) {
        String normalized = resourceRoot.startsWith("/") ? resourceRoot : "/" + resourceRoot;
        this.resourceRoot = normalized.endsWith("/") ? normalized.substring(0, normalized.length() - 1) : normalized;
        this.urlPrefix = urlPrefix;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String rawPath = exchange.getRequestURI().getRawPath();
            String decodedPath = URLDecoder.decode(rawPath, StandardCharsets.UTF_8);

            if (decodedPath.startsWith(urlPrefix)) {
                decodedPath = decodedPath.substring(urlPrefix.length());
            }
            if (!decodedPath.startsWith("/")) {
                decodedPath = "/" + decodedPath;
            }

            // Prevent directory traversal
            String fullResourcePath = resourceRoot + decodedPath;
            Path normalizedPath = Path.of(fullResourcePath).normalize();
            if (!normalizedPath.startsWith(Path.of(resourceRoot).normalize())) {
                exchange.sendResponseHeaders(403, -1);
                exchange.close();
                return;
            }

            // Convert back to forward slashes for Windows
            String lookupPath = normalizedPath.toString().replace("\\", "/");
            URL resourceUrl = getClass().getResource(lookupPath);

            if (resourceUrl == null || lookupPath.endsWith("/")) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }

            URLConnection connection = resourceUrl.openConnection();
            
            if (connection instanceof JarURLConnection jarConn && jarConn.getJarEntry().isDirectory()) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }

            SimpleDateFormat dateFormat = new SimpleDateFormat(HTTP_DATE_PATTERN, Locale.US);
            long lastModified = connection.getLastModified();
            String ifModifiedSince = exchange.getRequestHeaders().getFirst("If-Modified-Since");

            if (ifModifiedSince != null && lastModified > 0) {
                try {
                    Date ifModifiedSinceDate = dateFormat.parse(ifModifiedSince);

                    if (ifModifiedSinceDate.getTime() / 1000 >= lastModified / 1000) {
                        exchange.sendResponseHeaders(304, -1);
                        exchange.close();
                        return;
                    }
                } catch (Exception ignored) {}
            }

            String contentType = Files.probeContentType(Path.of(lookupPath));
            if (contentType == null) {
                contentType = "application/octet-stream";
            }

            exchange.getResponseHeaders().set("Cache-Control", "public, max-age=86400");
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            if (lastModified > 0) {
                exchange.getResponseHeaders().set("Last-Modified", dateFormat.format(new Date(lastModified)));
            }

            long contentLength = connection.getContentLengthLong();
            exchange.sendResponseHeaders(200, contentLength > 0 ? contentLength : 0);

            try (InputStream is = connection.getInputStream();
                 OutputStream responseBody = exchange.getResponseBody()) {
                is.transferTo(responseBody);
            }
        } catch (Exception e) {
            exchange.sendResponseHeaders(500, -1);
            e.printStackTrace();
            exchange.close();
        }
    }
}