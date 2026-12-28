package cn.shuxiang.room.controller;

import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.dto.generator.GenerateRequest;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.GeneratorService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

/**
 * 根据字段配置生成 Spring 接口、Vue 页面和建表脚本。类上的 {@code @PreAuthorize} 同时限制预览和下载。下载 ZIP 不会自动建表，也不会改动正在运行的项目。
 */
@RestController
@RequestMapping("/api/generator")
@PreAuthorize("hasAuthority('code.generate')")
public class GeneratorController {
    /** 根据字段配置预览源码并生成下载包。 */
    private final GeneratorService service;

    public GeneratorController(GeneratorService service) {
        this.service = service;
    }

    /** 校验模块名后逐列构造 DDL、参数顺序和读写映射，按相对路径返回生成的文件内容。 */
    @PostMapping("/preview")
    public Result<Map<String, String>> preview(@Valid @RequestBody GenerateRequest spec) {
        return Result.success(service.preview(spec));
    }

    /** 复用预览逻辑，以 UTF-8 文件名打包并记录下载动作。生成文件保存在响应中，不写入项目目录。 */
    @PostMapping("/download")
    public ResponseEntity<byte[]> zip(
            @Valid @RequestBody GenerateRequest spec, @AuthenticationPrincipal Actor actor)
            throws IOException {
        return service.zip(spec, actor);
    }
}
