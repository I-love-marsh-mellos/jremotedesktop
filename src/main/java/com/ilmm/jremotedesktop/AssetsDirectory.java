package com.ilmm.jremotedesktop;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AssetsDirectory implements HttpHandler {
    public static final SimpleDateFormat HTTP_DATE_FORMAT = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
    private final File directory;
    private final String path;

    public AssetsDirectory(File directory, String path) {
        this.directory = directory;
        this.path = path;
        if (this.directory.isFile()) {
            throw new RuntimeException("directory is not a directory");
        }
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String requestedPath = URLDecoder.decode(exchange.getRequestURI().getRawPath(), StandardCharsets.UTF_8).replace(path, "");
            File file = new File(directory, requestedPath);
            if (Utils.isPathUnsafe(directory, file)) {
                exchange.sendResponseHeaders(403, -1);
                exchange.close();
                return;
            }

            OutputStream responseBody = exchange.getResponseBody();
            if (file.exists() && file.isFile()) {
                String ifModifiedSince = exchange.getRequestHeaders().getFirst("If-Modified-Since");
                long lastModified = file.lastModified();
                String lastModifiedStr = HTTP_DATE_FORMAT.format(new Date(lastModified));

                if (ifModifiedSince != null) {
                    try {
                        Date ifModifiedSinceDate = HTTP_DATE_FORMAT.parse(ifModifiedSince);
                        if (ifModifiedSinceDate.getTime() >= lastModified) {
                            exchange.sendResponseHeaders(304, -1);
                            exchange.close();
                            return;
                        }
                    } catch (
                            Exception ignored) {
                    }
                }

                String type = Files.probeContentType(file.toPath());
                if (type == null) {
                    type = "application/octet-stream";
                }

                exchange.getResponseHeaders().set("Cache-Control", "public, max-age=86400");
                exchange.getResponseHeaders().set("Content-Type", type);
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.getResponseHeaders().set("Last-Modified", lastModifiedStr);

                exchange.sendResponseHeaders(200, file.length());

                try (FileInputStream fileInputStream = new FileInputStream(file)) {
                    fileInputStream.transferTo(responseBody);
                }
            } else {
                exchange.sendResponseHeaders(404, -1);
                System.out.println(file);
            }

            responseBody.close();
        } catch (Exception e) {
            exchange.sendResponseHeaders(500, -1);
            e.printStackTrace();
            exchange.close();
        }
    }
}