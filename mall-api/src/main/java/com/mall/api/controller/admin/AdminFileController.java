package com.mall.api.controller.admin;

import com.mall.api.security.RequireAdmin;
import com.mall.api.service.FileService;
import com.mall.api.vo.UploadVO;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "后台-文件上传")
@RestController
@RequestMapping("/api/admin/files")
@RequireAdmin
public class AdminFileController {

    private final FileService fileService;

    public AdminFileController(FileService fileService) {
        this.fileService = fileService;
    }

    @Operation(summary = "上传图片")
    @PostMapping("/upload")
    public R<UploadVO> upload(@RequestParam("file") MultipartFile file) {
        return R.ok(fileService.upload(file));
    }
}
