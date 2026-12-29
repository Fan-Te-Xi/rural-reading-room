package cn.shuxiang.room.mapper;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 代码生成器从项目资源读取源码模板，不需要数据库表。 */
@Repository
public class GeneratorMapper {
    /** 只从应用自带的 codegen 目录读取固定模板，用户输入不会被当成文件路径。 */
    public String template(String name) throws IOException {
        return new ClassPathResource("codegen/" + name + ".tpl")
                .getContentAsString(StandardCharsets.UTF_8);
    }
}
