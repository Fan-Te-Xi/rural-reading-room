package cn.shuxiang.room.controller;

import cn.shuxiang.room.dto.generator.GenerateRequest;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.GeneratorService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** 根据字段定义生成可审查的 Spring 接口、Vue 页面和建表脚本。下载操作不修改运行中的源码或表结构。 */
@RestController
@RequestMapping("/api/generator")
@PreAuthorize("hasAuthority('code.generate')")
public class GeneratorController {
    private final GeneratorService service;

    public GeneratorController(GeneratorService service) {
        this.service = service;
    }

    /** 校验模块名后逐列构造 DDL、参数顺序和读写映射，按相对路径返回四份文件的内容。 */
    @PostMapping("/preview")
    public Map<String, String> preview(@Valid @RequestBody GenerateRequest spec) {
        return service.preview(spec);
    }

    /** 复用预览逻辑，以 UTF-8 文件名打包并记录下载动作。生成文件保存在响应中，不写入项目目录。 */
    @PostMapping("/download")
    public ResponseEntity<byte[]> zip(
            @Valid @RequestBody GenerateRequest spec, @AuthenticationPrincipal Actor actor)
            throws IOException {
        return service.zip(spec, actor);
    }
}
