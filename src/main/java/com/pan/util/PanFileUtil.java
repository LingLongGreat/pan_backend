package com.pan.util;

import com.pan.common.Constants;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;

@Component
public class PanFileUtil {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM");

    @Value("${pan.storage.local-path:./uploads}")
    private String localPath;

    private static String STATIC_LOCAL_PATH;

    @PostConstruct
    public void init() {
        STATIC_LOCAL_PATH = localPath;
    }

    /**
     * 获取存储基础路径
     */
    public static String getStorageBasePath() {
        return STATIC_LOCAL_PATH;
    }

    /**
     * 保存文件到本地存储
     */
    public static void saveFile(String relativePath, byte[] content) throws IOException {
        Path path = Paths.get(STATIC_LOCAL_PATH, relativePath);
        Files.createDirectories(path.getParent());
        Files.write(path, content);
    }

    /**
     * 保存文件到本地存储（使用输入流）
     */
    public static void saveFile(String relativePath, InputStream inputStream) throws IOException {
        Path path = Paths.get(STATIC_LOCAL_PATH, relativePath);
        Files.createDirectories(path.getParent());
        Files.copy(inputStream, path);
    }

    /**
     * 删除文件
     */
    public static void deleteFile(String relativePath) throws IOException {
        Path path = Paths.get(STATIC_LOCAL_PATH, relativePath);
        if (Files.exists(path)) {
            Files.delete(path);
        }
    }

    /**
     * 获取文件的访问URL
     */
    public static String getFileUrl(String relativePath) {
        return "/uploads/" + relativePath;
    }

    /**
     * 检查文件是否存在
     */
    public static boolean exists(String relativePath) {
        Path path = Paths.get(STATIC_LOCAL_PATH, relativePath);
        return Files.exists(path);
    }

    /**
     * 获取文件大小
     */
    public static long getFileSize(String relativePath) throws IOException {
        Path path = Paths.get(STATIC_LOCAL_PATH, relativePath);
        return Files.size(path);
    }

    /**
     * 追加写入文件（用于分片上传）
     */
    public static void appendToFile(String relativePath, byte[] content) throws IOException {
        Path path = Paths.get(STATIC_LOCAL_PATH, relativePath);
        Files.createDirectories(path.getParent());
        try (RandomAccessFile raf = new RandomAccessFile(path.toFile(), "rw")) {
            raf.seek(raf.length());
            raf.write(content);
        }
    }

    /**
     * 创建目录
     */
    public static void createDirectory(String relativePath) throws IOException {
        Path path = Paths.get(STATIC_LOCAL_PATH, relativePath);
        Files.createDirectories(path);
    }

    /**
     * 删除目录及其内容
     */
    public static void deleteDirectory(String relativePath) throws IOException {
        Path path = Paths.get(STATIC_LOCAL_PATH, relativePath);
        if (Files.exists(path)) {
            Files.walk(path)
                    .sorted((a, b) -> b.compareTo(a))
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                        } catch (IOException ignored) {
                        }
                    });
        }
    }

    /**
     * 生成文件存储路径
     */
    public static String generateStoragePath(Long userId, String fileName) {
        String datePath = LocalDate.now().format(DATE_FORMATTER);
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String ext = getFileExt(fileName);
        return userId + "/" + datePath + "/" + uuid + (ext.isEmpty() ? "" : "." + ext);
    }

    /**
     * 获取文件扩展名
     */
    public static String getFileExt(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
    }

    /**
     * 判断文件类型
     */
    public static String getFileType(String ext) {
        if (ext == null || ext.isEmpty()) {
            return Constants.FILE_TYPE_OTHER;
        }
        ext = ext.toLowerCase();

        if (Arrays.asList(Constants.IMAGE_EXTENSIONS).contains(ext)) {
            return Constants.FILE_TYPE_IMAGE;
        }
        if (Arrays.asList(Constants.VIDEO_EXTENSIONS).contains(ext)) {
            return Constants.FILE_TYPE_VIDEO;
        }
        if (Arrays.asList(Constants.AUDIO_EXTENSIONS).contains(ext)) {
            return Constants.FILE_TYPE_AUDIO;
        }
        if (Arrays.asList(Constants.DOC_EXTENSIONS).contains(ext)) {
            return Constants.FILE_TYPE_DOC;
        }
        return Constants.FILE_TYPE_OTHER;
    }

    /**
     * 计算文件MD5
     */
    public static String getFileMd5(InputStream inputStream) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] buffer = new byte[8192];
            int length;
            while ((length = inputStream.read(buffer)) != -1) {
                md.update(buffer, 0, length);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException | IOException e) {
            throw new RuntimeException("计算MD5失败", e);
        }
    }

    /**
     * 计算文件MD5
     */
    public static String getFileMd5(MultipartFile file) {
        try {
            return getFileMd5(file.getInputStream());
        } catch (IOException e) {
            throw new RuntimeException("计算MD5失败", e);
        }
    }

    /**
     * 格式化文件大小
     */
    public static String formatFileSize(long size) {
        if (size < 1024) {
            return size + " B";
        }
        int exp = (int) (Math.log(size) / Math.log(1024));
        String pre = "KMGTPE".charAt(exp - 1) + "";
        return String.format("%.2f %sB", size / Math.pow(1024, exp), pre);
    }

    /**
     * 判断文件名是否合法
     */
    public static boolean isValidFileName(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return false;
        }
        // 禁止的字符
        String invalidChars = "/\\:*?\"<>|";
        for (char c : invalidChars.toCharArray()) {
            if (fileName.contains(String.valueOf(c))) {
                return false;
            }
        }
        return true;
    }
}
