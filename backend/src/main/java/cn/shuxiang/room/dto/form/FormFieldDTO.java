package cn.shuxiang.room.dto.form;

import java.util.List;

/**
 * 在线表单和代码生成器共用的单个字段定义。
 *
 * @param key 提交答案时使用的字段标识
 * @param label 填写表单时看到的问题或标题
 * @param type 决定页面使用的输入控件和后端校验方式
 * @param required 为 true 时，提交表单前必须填写该字段
 * @param options 下拉框等选择类控件提供的可选值
 */
public record FormFieldDTO(
        // 字段代码，例如 username。
        String key,

        // 页面显示的字段名称，例如用户名。
        String label,

        // 输入控件的类型，例如文本框或日期选择器。
        String type,

        // 该字段是否必填。
        boolean required,

        // 供用户选择的选项列表。
        List<String> options) {}
