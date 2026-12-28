package cn.shuxiang.room.dto.generator;

import cn.shuxiang.room.dto.form.FormFieldDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 生成业务模块源码时提交的页面和字段配置。
 *
 * @param title 生成页面的标题
 * @param module 用来生成接口路径和表名的英文标识，须以小写字母开头
 * @param fields 要生成的业务字段，决定建表列和页面输入控件
 */
public record GenerateRequest(
        // 生成的页面标题。
        @NotBlank @Size(max = 40) String title,

        // 模块英文名，用于生成接口路径和数据库表名。
        @NotNull @Pattern(regexp = "[a-z][a-z0-9_]{1,31}") String module,

        // 需要生成的业务字段列表。
        List<FormFieldDTO> fields) {}
