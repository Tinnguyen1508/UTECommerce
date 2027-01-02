package vn.ute.utecommerce.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductVideoStorageService {
    private static final long MAX_UPLOAD = 50L * 1024 * 1024;
    private final Path root;
    private final CloudinaryStorageService cloudinary;

    public ProductVideoStorageService(@Value("${PUBLIC_MEDIA_DIR:D:/utecommerce_public_media}") String storagePath,
                                      CloudinaryStorageService cloudinary) {
        this.root = Path.of(storagePath).toAbsolutePath().normalize();
        this.cloudinary = cloudinary;
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) return null;
        if (file.getSize() > MAX_UPLOAD) throw new IllegalArgumentException("Video giới thiệu vượt giới hạn 50 MB.");

        String originalName = file.getOriginalFilename();
        String extension = originalName == null || !originalName.contains(".")
            ? "" : originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String expectedType = switch (extension) {
            case "mp4" -> "video/mp4";
            case "webm" -> "video/webm";
            case "ogv", "ogg" -> "video/ogg";
            default -> throw new IllegalArgumentException("Video chỉ nhận định dạng MP4, WebM hoặc OGV.");
        };
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()
                && !contentType.equalsIgnoreCase(expectedType)
                && !contentType.equalsIgnoreCase("application/octet-stream")) {
            throw new IllegalArgumentException("Định dạng file không khớp với video đã chọn.");
        }

        try (InputStream input = file.getInputStream()) {
            byte[] signature = input.readNBytes(12);
            boolean valid = switch (extension) {
                case "mp4" -> signature.length >= 8 && signature[4] == 'f' && signature[5] == 't'
                    && signature[6] == 'y' && signature[7] == 'p';
                case "webm" -> signature.length >= 4 && (signature[0] & 0xff) == 0x1a
                    && (signature[1] & 0xff) == 0x45 && (signature[2] & 0xff) == 0xdf
                    && (signature[3] & 0xff) == 0xa3;
                case "ogv", "ogg" -> signature.length >= 4 && signature[0] == 'O'
                    && signature[1] == 'g' && signature[2] == 'g' && signature[3] == 'S';
                default -> false;
            };
            if (!valid) throw new IllegalArgumentException("File không có cấu trúc video hợp lệ.");

            if (cloudinary.configured()) {
                var cloudUrl = cloudinary.uploadPublicVideo(file.getBytes(), UUID.randomUUID() + "." + extension);
                if (cloudUrl.isPresent()) return cloudUrl.get();
            }

            String filename = UUID.randomUUID() + "." + extension;
            Path target = root.resolve("products").resolve(filename).normalize();
            if (!target.startsWith(root)) throw new IllegalArgumentException("Đường dẫn video không hợp lệ.");
            Files.createDirectories(target.getParent());
            try (InputStream fileInput = file.getInputStream()) {
                Files.copy(fileInput, target);
            }
            return "/media/products/" + filename;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Không lưu được video giới thiệu.", ex);
        }
    }
}
