package cn.shuxiang.room.dto.generator;

import cn.shuxiang.room.dto.form.FormFieldDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * title 是页面显示名称，module 用作路径和表名的一部分，fields 决定字段定义。
 *
 * @param title 生成页面的标题
 * @param module 用来生成接口路径和表名的英文标识，须以小写字母开头
 * @param fields 要生成的业务字段，决定建表列和页面输入控件
 */
public record GenerateRequest(
        @NotBlank @Size(max = 40) String title,
        @NotNull @Pattern(regexp = "[a-z][a-z0-9_]{1,31}") String module,
        List<FormFieldDTO> fields) {}
