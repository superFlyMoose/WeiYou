package com.weiyou.mall.module.infra.controller;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.module.infra.service.UploadService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

/**
 * 后台图片上传接口，返回可直接访问的文件 URL。
 */
@RestController
@RequestMapping("/api/b/upload")
public class UploadController {

    @Autowired
    private UploadService uploadService;

    /** 上传单张图片，返回文件访问地址 */
    @PostMapping("/image")
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        String url = uploadService.upload(file);
        Map<String, String> data = new HashMap<>(2);
        data.put("fileUrl", url);
        return Result.success(data);
    }
}
