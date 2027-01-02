package vn.ute.utecommerce.service;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PrivateFileStorageService {
    private static final long MAX_UPLOAD = 50L * 1024 * 1024;
    private static final long MAX_EXPANDED = 500L * 1024 * 1024;
    private static final String CLOUDINARY_RAW_PREFIX = "cloudinary:raw:";
    private final Path root;
    private final CloudinaryStorageService cloudinary;

    public PrivateFileStorageService(@Value("${PRIVATE_STORAGE_DIR:D:/utecommerce_private_files}") String storagePath,
                                     CloudinaryStorageService cloudinary) {
        this.root = Path.of(storagePath).toAbsolutePath().normalize();
        this.cloudinary = cloudinary;
    }

    public StoredFile storeZip(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Chọn file ZIP sản phẩm.");
        if (file.getSize() > MAX_UPLOAD) throw new IllegalArgumentException("ZIP vượt giới hạn 50 MB.");
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".zip")) {
            throw new IllegalArgumentException("Chỉ nhận file có đuôi .zip.");
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()
                && !contentType.equalsIgnoreCase("application/zip")
                && !contentType.equalsIgnoreCase("application/x-zip-compressed")
                && !contentType.equalsIgnoreCase("application/octet-stream")) {
            throw new IllegalArgumentException("MIME type không phải ZIP.");
        }
        try {
            validateZip(file);
            if (cloudinary.configured() && file.getSize() <= CloudinaryStorageService.FREE_RAW_MAX_BYTES) {
                byte[] bytes = file.getBytes();
                var uploaded = cloudinary.uploadAuthenticatedRawZip(bytes, UUID.randomUUID() + ".zip");
                if (uploaded.isPresent()) {
                    return new StoredFile(CLOUDINARY_RAW_PREFIX + uploaded.get(), bytes.length, sha256(bytes));
                }
            }
            String key = "products/" + UUID.randomUUID() + ".zip";
            Path target = resolve(key);
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) { Files.copy(in, target); }
            return new StoredFile(key, file.getSize(), sha256(target));
        } catch (IOException ex) {
            throw new IllegalArgumentException("Không đọc được ZIP. Kiểm tra cấu trúc file.", ex);
        }
    }

    public byte[] readIfPresent(String storageKey) {
        if (storageKey == null || storageKey.isBlank() || storageKey.startsWith("demo/")) return null;
        if (storageKey.startsWith(CLOUDINARY_RAW_PREFIX)) {
            return cloudinary.downloadAuthenticatedRaw(storageKey.substring(CLOUDINARY_RAW_PREFIX.length()));
        }
        try {
            Path path = resolve(storageKey);
            if (!Files.isRegularFile(path) || Files.size(path) > MAX_UPLOAD) return null;
            return Files.readAllBytes(path);
        } catch (IOException ex) { return null; }
    }

    private void validateZip(MultipartFile file) throws IOException {
        try (InputStream raw = new BufferedInputStream(file.getInputStream())) {
            byte[] signature = raw.readNBytes(4);
            boolean validHeader = signature.length >= 4 && signature[0] == 'P' && signature[1] == 'K'
                && ((signature[2] == 3 && signature[3] == 4)
                    || (signature[2] == 5 && signature[3] == 6)
                    || (signature[2] == 7 && signature[3] == 8));
            if (!validHeader) throw new IllegalArgumentException("File không có cấu trúc ZIP hợp lệ.");
        }
        long expanded = 0;
        int entries = 0;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(file.getInputStream()))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                if (++entries > 5000) throw new IllegalArgumentException("ZIP có quá nhiều mục.");
                if (entry.getName().startsWith("/") || entry.getName().contains("\\")
                        || entry.getName().matches("(?i)^[a-z]:.*")
                        || java.util.Arrays.asList(entry.getName().split("/")).contains("..")) {
                    throw new IllegalArgumentException("ZIP chứa đường dẫn không an toàn.");
                }
                int read;
                while ((read = zip.read(buffer)) != -1) {
                    expanded += read;
                    if (expanded > MAX_EXPANDED || expanded > file.getSize() * 100L + 10L * 1024 * 1024) {
                        throw new IllegalArgumentException("ZIP có dấu hiệu nén bất thường.");
                    }
                }
                zip.closeEntry();
            }
            if (entries == 0) throw new IllegalArgumentException("ZIP không có file bên trong.");
        }
    }

    private Path resolve(String key) {
        Path result = root.resolve(key).normalize();
        if (!result.startsWith(root)) throw new IllegalArgumentException("Đường dẫn lưu trữ không hợp lệ.");
        return result;
    }

    private String sha256(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) digest.update(buffer, 0, read);
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    private String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    public record StoredFile(String storageKey, long sizeBytes, String sha256) {}
}