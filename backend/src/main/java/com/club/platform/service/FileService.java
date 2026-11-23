package com.club.platform.service;

import com.club.platform.common.BusinessException;
import com.club.platform.common.ResultCode;
import com.club.platform.entity.SysFile;
import com.club.platform.mapper.SysFileMapper;
import com.club.platform.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 文件上传服务
 * <p>安全措施：</p>
 * <ul>
 *   <li>扩展名白名单；</li>
 *   <li><b>魔数校验</b>——不信任客户端传来的 Content-Type，读取文件头判断真实类型；</li>
 *   <li>重命名存储（UUID），避免路径穿越与中文名问题；</li>
 *   <li>按日期分目录，避免单目录文件过多。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    /** 允许的图片扩展名 */
    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp");
    /** 允许的文档扩展名 */
    private static final Set<String> DOC_EXT = Set.of("pdf", "doc", "docx", "xls", "xlsx", "zip", "rar");
    /** 通用白名单 */
    private static final Set<String> ALLOW_EXT;

    static {
        Set<String> all = new HashSet<>(IMAGE_EXT);
        all.addAll(DOC_EXT);
        ALLOW_EXT = Collections.unmodifiableSet(all);
    }

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final SysFileMapper fileMapper;

    @Value("${club.upload.path:./uploads}")
    private String uploadPath;

    @Value("${club.upload.url-prefix:/files}")
    private String urlPrefix;

    /**
     * 上传文件
     *
     * @param file    文件
     * @param bizType 业务类型（如 activity-cover、user-avatar、club-logo）
     */
    @Transactional(rollbackFor = Exception.class)
    public SysFile upload(MultipartFile file, String bizType) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.FILE_EMPTY);
        }

        String originalName = Optional.ofNullable(file.getOriginalFilename()).orElse("unknown");
        // 只取最后一段，防路径穿越
        originalName = Paths.get(originalName).getFileName().toString();
        String ext = extensionOf(originalName);
        if (!ALLOW_EXT.contains(ext)) {
            throw new BusinessException(ResultCode.FILE_TYPE_ERROR,
                    "不支持的文件类型：" + (ext.isEmpty() ? "未知" : ext));
        }

        // 魔数校验
        byte[] head = readHead(file, 12);
        if (!magicMatches(head, ext)) {
            throw new BusinessException(ResultCode.FILE_TYPE_ERROR, "文件内容与扩展名不符");
        }

        String dateDir = LocalDate.now().format(DATE_FMT);
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        Path baseDir = Paths.get(uploadPath).toAbsolutePath().normalize();
        Path targetDir = baseDir.resolve(dateDir);
        Path target = targetDir.resolve(fileName);

        try {
            Files.createDirectories(targetDir);
            file.transferTo(target.toFile());
        } catch (IOException e) {
            log.error("文件保存失败 {}", target, e);
            throw new BusinessException(ResultCode.ERROR, "文件保存失败");
        }

        String url = urlPrefix + "/" + dateDir + "/" + fileName;

        SysFile record = new SysFile();
        record.setOriginalName(originalName);
        record.setFileName(fileName);
        record.setFilePath(target.toString());
        record.setUrl(url);
        record.setSize(file.getSize());
        record.setContentType(file.getContentType());
        record.setBizType(bizType == null ? "common" : bizType);
        record.setUploaderId(UserContext.getUserIdOrNull());
        fileMapper.insert(record);

        log.info("文件上传成功 id={} url={} size={}", record.getId(), url, record.getSize());
        return record;
    }

    /**
     * 读取文件头部若干字节
     */
    private byte[] readHead(MultipartFile file, int len) {
        try (var in = file.getInputStream()) {
            byte[] buf = new byte[len];
            int read = in.readNBytes(buf, 0, len);
            return read == len ? buf : Arrays.copyOf(buf, Math.max(read, 0));
        } catch (IOException e) {
            throw new BusinessException(ResultCode.ERROR, "读取文件失败");
        }
    }

    /**
     * 魔数校验
     */
    private boolean magicMatches(byte[] head, String ext) {
        if (head.length < 4) {
            // 太短，只有纯文本类才可能合法，本平台不接受
            return false;
        }
        int b0 = head[0] & 0xFF;
        int b1 = head[1] & 0xFF;
        int b2 = head[2] & 0xFF;
        int b3 = head[3] & 0xFF;

        switch (ext) {
            case "jpg", "jpeg" -> {
                // FF D8 FF
                return b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF;
            }
            case "png" -> {
                // 89 50 4E 47
                return b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47;
            }
            case "gif" -> {
                // GIF8
                return b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38;
            }
            case "webp" -> {
                // RIFF....WEBP
                boolean riff = b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46;
                if (!riff || head.length < 12) {
                    return false;
                }
                return head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
            }
            case "bmp" -> {
                // BM
                return b0 == 0x42 && b1 == 0x4D;
            }
            case "pdf" -> {
                // %PDF
                return b0 == 0x25 && b1 == 0x50 && b2 == 0x44 && b3 == 0x46;
            }
            case "zip", "docx", "xlsx" -> {
                // PK 03 04（docx/xlsx 本质是 zip）
                return b0 == 0x50 && b1 == 0x4B && b2 == 0x03 && b3 == 0x04;
            }
            case "doc", "xls" -> {
                // OLE2: D0 CF 11 E0
                return b0 == 0xD0 && b1 == 0xCF && b2 == 0x11 && b3 == 0xE0;
            }
            case "rar" -> {
                // Rar! 52 61 72 21
                return b0 == 0x52 && b1 == 0x61 && b2 == 0x72 && b3 == 0x21;
            }
            default -> {
                return false;
            }
        }
    }

    private String extensionOf(String name) {
        int idx = name.lastIndexOf('.');
        if (idx < 0 || idx == name.length() - 1) {
            return "";
        }
        return name.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * 删除文件（逻辑删除数据库记录 + 物理删除，失败不影响业务）
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysFile record = fileMapper.selectById(id);
        if (record == null) {
            return;
        }
        fileMapper.deleteById(id);
        try {
            Files.deleteIfExists(Paths.get(record.getFilePath()));
        } catch (IOException e) {
            log.warn("物理删除文件失败 {}", record.getFilePath());
        }
    }
}
