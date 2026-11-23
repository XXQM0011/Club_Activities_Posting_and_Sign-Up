package com.club.platform.controller;

import com.club.platform.common.Result;
import com.club.platform.entity.SysFile;
import com.club.platform.security.UserContext;
import com.club.platform.security.annotation.OperationLog;
import com.club.platform.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传接口
 */
@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    /**
     * 上传单个文件
     *
     * @param file    文件
     * @param bizType 业务类型：activity-cover / user-avatar / club-logo / notice-image
     */
    @PostMapping("/upload")
    @OperationLog(module = "文件管理", value = "上传文件", saveParams = false)
    public Result<SysFile> upload(@RequestParam("file") MultipartFile file,
                                  @RequestParam(defaultValue = "common") String bizType) {
        SysFile result = fileService.upload(file, bizType);
        return Result.success("上传成功", result);
    }

    /**
     * 删除文件
     */
    @DeleteMapping("/{id}")
    @OperationLog(module = "文件管理", value = "删除文件")
    public Result<Void> delete(@PathVariable Long id) {
        fileService.delete(id);
        return Result.success("删除成功", null);
    }

    /**
     * 当前登录状态检查（前端用于判断 token 是否有效）
     */
    @GetMapping("/ping")
    public Result<Boolean> ping() {
        return Result.success(UserContext.getUserIdOrNull() != null);
    }
}
