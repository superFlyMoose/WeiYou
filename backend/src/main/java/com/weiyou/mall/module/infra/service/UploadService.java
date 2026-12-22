package com.weiyou.mall.module.infra.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.io.InputStream;

/**
 * 图片上传：校验后缀后按日期分目录、UUID 重命名，返回可访问 URL。
 *
 * 存储目录和访问前缀可用 WEIYOU_FILE_UPLOAD_PATH、WEIYOU_FILE_ACCESS_PREFIX 覆盖。
 */
@Service
public class UploadService {

    @Value("${WEIYOU_FILE_UPLOAD_PATH:./upload/}")
    private String uploadPath;

    @Value("${WEIYOU_FILE_ACCESS_PREFIX:/files/}")
    private String accessPrefix;

    private static final List<String> ALLOWED = Arrays.asList(".jpg", ".jpeg", ".png", ".webp", ".gif");

    @Value("${app.upload.max-image-bytes:10485760}")
    private long maxImageBytes = 10L * 1024 * 1024;

    /** 保存图片并返回访问路径 */
    public String upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "文件不能为空");
        }
        String original = file.getOriginalFilename();
        String ext = (original != null && original.contains("."))
                ? original.substring(original.lastIndexOf('.')).toLowerCase() : "";
        if (!ALLOWED.contains(ext)) {
            throw new BizException(ResultCode.PARAM_ERROR, "仅支持 jpg/jpeg/png/webp/gif 图片");
        }
        if (file.getSize() <= 0 || file.getSize() > maxImageBytes) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "图片大小不能超过 " + (maxImageBytes / 1024 / 1024) + " MB");
        }
        validateImageHeader(file, ext);
        String dateDir = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String newName = UUID.randomUUID().toString().replace("-", "") + ext;
        File dir = new File(uploadPath + dateDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new BizException(ResultCode.FAIL, "创建上传目录失败");
        }
        try {
            file.transferTo(new File(dir, newName));
        } catch (IOException e) {
            throw new BizException(ResultCode.FAIL, "文件上传失败");
        }
        return accessPrefix + dateDir + "/" + newName;
    }

    private void validateImageHeader(MultipartFile file, String ext) {
        try (InputStream input = file.getInputStream()) {
            byte[] header = input.readNBytes(12);
            boolean valid = switch (ext) {
                case ".jpg", ".jpeg" -> startsWith(header, 0xFF, 0xD8, 0xFF);
                case ".png" -> startsWith(header, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
                case ".gif" -> startsWith(header, 'G', 'I', 'F', '8');
                case ".webp" -> startsWith(header, 'R', 'I', 'F', 'F')
                        && header.length >= 12
                        && header[8] == 'W' && header[9] == 'E'
                        && header[10] == 'B' && header[11] == 'P';
                default -> false;
            };
            if (!valid) {
                throw new BizException(ResultCode.PARAM_ERROR, "图片内容与扩展名不匹配");
            }
        } catch (IOException e) {
            throw new BizException(ResultCode.PARAM_ERROR, "无法读取图片内容");
        }
    }

    private boolean startsWith(byte[] bytes, int... signature) {
        if (bytes.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((bytes[i] & 0xFF) != (signature[i] & 0xFF)) {
                return false;
            }
        }
        return true;
    }
}
