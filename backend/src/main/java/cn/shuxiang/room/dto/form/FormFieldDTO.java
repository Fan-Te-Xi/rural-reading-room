package cn.shuxiang.room.dto.form;

import java.util.List;

/** 表单和代码生成器共用的字段定义，包含字段名、标题、类型、必填标记和选项。 */
public record FormFieldDTO(
        String key, String label, String type, boolean required, List<String> options) {}
