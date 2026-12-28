package cn.shuxiang.room.dto.generator;

import java.util.Map;

/** 生成模块提交的字段答案和版本号，编辑时用版本号防止覆盖别人的修改。 */
public record GeneratedRecordRequest(Integer rev, Map<String, String> answers) {}
