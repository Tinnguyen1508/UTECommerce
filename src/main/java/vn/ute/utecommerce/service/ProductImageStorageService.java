package vn.ute.utecommerce.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductImageStorageService {
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_TOTAL_BYTES = 25L * 1024 * 1024;
    private final Path root;

    public ProductImageStorageService(@Value("${PUBLIC_MEDIA_DIR:D:/utecommerce_public_media}") String storagePath) {
        this.root = Path.of(storagePath).toAbsolutePath().normalize();
    }

    public List<String> store(List<MultipartFile> uploads) {
        if (uploads == null) return List.of();
        List<MultipartFile> files = uploads.stream().filter(file -> file != null && !file.isEmpty()).toList();
        if (files.size() > 5) throw new IllegalArgumentException("Tối đa 5 ảnh preview.");
        long totalBytes = files.stream().mapToLong(MultipartFile::getSize).sum();
        if (totalBytes > MAX_TOTAL_BYTES) throw new IllegalArgumentException("Tổng dung lượng ảnh preview không được vượt 25 MB.");

        List<String> storedUrls = new ArrayList<>(files.size());
        for (MultipartFile file : files) storedUrls.add(storeOne(file));
        return storedUrls;
    }

    private String storeOne(MultipartFile file) {
        if (file.getSize() > MAX_IMAGE_BYTES) throw new IllegalArgumentException("Mỗi ảnh preview tối đa 5 MB.");
        String originalName = file.getOriginalFilename();
        String extension = originalName == null || !originalName.contains(".")
            ? "" : originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String expectedType = switch (extension) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> throw new IllegalArgumentException("Ảnh chỉ nhận định dạng JPG, PNG hoặc WebP.");
        };
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank() && !contentType.equalsIgnoreCase(expectedType)
                && !contentType.equalsIgnoreCase("application/octet-stream")) {
            throw new IllegalArgumentException("Định dạng ảnh không khớp với tệp đã chọn.");
        }

        try (InputStream input = file.getInputStream()) {
            byte[] signature = input.readNBytes(12);
            boolean valid = switch (extension) {
                case "jpg", "jpeg" -> signature.length >= 3 && (signature[0] & 0xff) == 0xff
                    && (signature[1] & 0xff) == 0xd8 && (signature[2] & 0xff) == 0xff;
                case "png" -> signature.length >= 8 && (signature[0] & 0xff) == 0x89
                    && signature[1] == 'P' && signature[2] == 'N' && signature[3] == 'G'
                    && signature[4] == 13 && signature[5] == 10 && signature[6] == 26 && signature[7] == 10;
                case "webp" -> signature.length >= 12 && signature[0] == 'R' && signature[1] == 'I'
                    && signature[2] == 'F' && signature[3] == 'F' && signature[8] == 'W'
                    && signature[9] == 'E' && signature[10] == 'B' && signature[11] == 'P';
                default -> false;
            };
            if (!valid) throw new IllegalArgumentException("Tệp không có cấu trúc ảnh hợp lệ.");

            String filename = UUID.randomUUID() + "." + extension;
            Path target = root.resolve("products").resolve(filename).normalize();
            if (!target.startsWith(root)) throw new IllegalArgumentException("Đường dẫn ảnh không hợp lệ.");
            Files.createDirectories(target.getParent());
            try (InputStream fileInput = file.getInputStream()) {
                Files.copy(fileInput, target);
            }
            return "/media/products/" + filename;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Không lưu được ảnh preview.", ex);
        }
    }
}
