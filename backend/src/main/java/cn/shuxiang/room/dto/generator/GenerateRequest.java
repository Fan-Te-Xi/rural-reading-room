package cn.shuxiang.room.dto.generator;


import cn.shuxiang.room.service.FormSchema.Field;

import jakarta.validation.constraints.*;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** title 是页面显示名称，module 用作路径和表名的一部分，fields 决定字段定义。 */
public record GenerateRequest(
        @NotBlank @Size(max = 40) String title,
        @NotNull @jakarta.validation.constraints.Pattern(regexp = "[a-z][a-z0-9_]{1,31}")
                String module,
        List<Field> fields) {}
