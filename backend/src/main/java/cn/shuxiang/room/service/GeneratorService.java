package cn.shuxiang.room.service;

import cn.shuxiang.room.dto.generator.GenerateRequest;
import cn.shuxiang.room.security.Actor;

import org.springframework.http.ResponseEntity;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** 代码生成业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.GeneratorServiceImpl}。 */
public interface GeneratorService {
    /** 校验模块名后逐列构造 DDL、参数顺序和读写映射，按相对路径返回六份文件的内容。 */
    Map<String, String> preview(GenerateRequest spec);

    /** 复用预览逻辑，以 UTF-8 文件名打包并记录下载动作。生成文件保存在响应中，不写入项目目录。 */
    ResponseEntity<byte[]> zip(GenerateRequest spec, Actor actor) throws IOException;
}
