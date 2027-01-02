package vn.ute.utecommerce.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Lightweight Cloudinary Free-tier REST client using JDK HttpClient (no paid SDK or extra dependencies).
 * - Public images & videos: uploaded under utecommerce/previews and utecommerce/videos.
 * - Paid ZIP assets (<= 10 MB Free raw limit): uploaded with type=authenticated so they are never publicly accessible;
 *   downloads are fetched server-side via signed API request and streamed through authorized endpoints only.
 */
@Service
public class CloudinaryStorageService {
    public static final long FREE_RAW_MAX_BYTES = 10L * 1024 * 1024;

    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public CloudinaryStorageService(
            @Value("${cloudinary.cloud-name:${CLOUDINARY_CLOUD_NAME:}}") String cloudName,
            @Value("${cloudinary.api-key:${CLOUDINARY_API_KEY:}}") String apiKey,
            @Value("${cloudinary.api-secret:${CLOUDINARY_API_SECRET:}}") String apiSecret,
            ObjectMapper objectMapper) {
        this.cloudName = clean(cloudName);
        this.apiKey = clean(apiKey);
        this.apiSecret = clean(apiSecret);
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    }

    public boolean configured() {
        return !cloudName.isBlank() && !cloudName.startsWith("your_")
            && !apiKey.isBlank() && !apiKey.startsWith("your_")
            && !apiSecret.isBlank() && !apiSecret.startsWith("your_");
    }

    public Optional<String> uploadPublicVideo(byte[] data, String filename) {
        if (!configured() || data == null || data.length == 0) return Optional.empty();
        TreeMap<String, String> params = new TreeMap<>();
        params.put("folder", "utecommerce/videos");
        params.put("timestamp", Long.toString(Instant.now().getEpochSecond()));
        return upload("video", data, filename, "application/octet-stream", params)
            .map(resp -> resp.get("secure_url") instanceof String u ? u : null);
    }

    public Optional<String> uploadPublicImage(byte[] data, String filename) {
        if (!configured() || data == null || data.length == 0) return Optional.empty();
        TreeMap<String, String> params = new TreeMap<>();
        params.put("folder", "utecommerce/previews");
        params.put("timestamp", Long.toString(Instant.now().getEpochSecond()));
        return upload("image", data, filename, "application/octet-stream", params)
            .map(resp -> resp.get("secure_url") instanceof String u ? u : null);
    }

    public Optional<String> uploadAuthenticatedRawZip(byte[] data, String filename) {
        if (!configured() || data == null || data.length == 0 || data.length > FREE_RAW_MAX_BYTES) {
            return Optional.empty();
        }
        TreeMap<String, String> params = new TreeMap<>();
        params.put("folder", "utecommerce/private-zips");
        params.put("timestamp", Long.toString(Instant.now().getEpochSecond()));
        params.put("type", "authenticated");
        return upload("raw", data, filename, "application/zip", params)
            .map(resp -> resp.get("public_id") instanceof String id ? id : null);
    }

    public byte[] downloadAuthenticatedRaw(String publicId) {
        if (!configured() || publicId == null || publicId.isBlank()) return null;
        try {
            long expiresAt = Instant.now().getEpochSecond() + 60;
            TreeMap<String, String> params = new TreeMap<>();
            params.put("expires_at", Long.toString(expiresAt));
            params.put("public_id", publicId);
            params.put("timestamp", Long.toString(Instant.now().getEpochSecond()));
            params.put("type", "authenticated");
            String signature = sign(params);

            StringBuilder query = new StringBuilder();
            for (Map.Entry<String, String> entry : params.entrySet()) {
                if (query.length() > 0) query.append('&');
                query.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                     .append('=')
                     .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
            }
            query.append("&api_key=").append(URLEncoder.encode(apiKey, StandardCharsets.UTF_8));
            query.append("&signature=").append(URLEncoder.encode(signature, StandardCharsets.UTF_8));

            URI uri = URI.create("https://api.cloudinary.com/v1_1/" + cloudName + "/raw/download?" + query);
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).GET().build();
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            return response.statusCode() >= 200 && response.statusCode() < 300 ? response.body() : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private Optional<Map<String, Object>> upload(String resourceType, byte[] data, String filename,
                                                 String contentType, TreeMap<String, String> signedParams) {
        try {
            String signature = sign(signedParams);
            String boundary = "----UTECloudinaryBoundary" + UUID.randomUUID().toString().replace("-", "");
            ByteArrayOutputStream out = new ByteArrayOutputStream();

            for (Map.Entry<String, String> entry : signedParams.entrySet()) {
                writeField(out, boundary, entry.getKey(), entry.getValue());
            }
            writeField(out, boundary, "api_key", apiKey);
            writeField(out, boundary, "signature", signature);
            writeFile(out, boundary, "file", filename == null ? "asset.bin" : filename, contentType, data);
            out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

            URI uri = URI.create("https://api.cloudinary.com/v1_1/" + cloudName + "/" + resourceType + "/upload");
            HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(45))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return Optional.of(objectMapper.readValue(response.body(), new TypeReference<>() {}));
            }
            return Optional.empty();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String sign(TreeMap<String, String> params) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isBlank()) continue;
            if (sb.length() > 0) sb.append('&');
            sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        sb.append(apiSecret);
        byte[] digest = MessageDigest.getInstance("SHA-1").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    private void writeField(ByteArrayOutputStream out, String boundary, String name, String value) throws IOException {
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write((value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    private void writeFile(ByteArrayOutputStream out, String boundary, String name, String filename,
                           String contentType, byte[] bytes) throws IOException {
        String safeName = filename.replace("\"", "").replace("\r", "").replace("\n", "");
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"; filename=\"" + safeName + "\"\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
