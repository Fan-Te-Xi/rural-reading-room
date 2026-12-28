package cn.shuxiang.room.dto.generator;

import java.util.Map;

/**
 * 代码生成器生成的业务模块用它接收新增或修改的数据。
 *
 * @param rev 编辑时与数据库中的版本号比较，避免覆盖别人的修改
 * @param answers 按字段代码保存输入值，由后端按字段类型转换
 */
public record GeneratedRecordRequest(
        // 编辑记录时使用的版本号。
        Integer rev,

        // 各个业务字段对应的输入值。
        Map<String, String> answers) {}
