package cn.shuxiang.room.service;

import cn.shuxiang.room.dto.generator.GenerateRequest;
import cn.shuxiang.room.security.Actor;

import org.springframework.http.ResponseEntity;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** 代码生成业务接口。 */
public interface GeneratorService {
    /** 按路径返回控制器、服务接口及实现、映射接口、页面、建表脚本和接入说明。 */
    Map<String, String> preview(GenerateRequest spec);

    /** 复用预览逻辑，以 UTF-8 文件名打包并记录下载动作。生成文件保存在响应中，不写入项目目录。 */
    ResponseEntity<byte[]> zip(GenerateRequest spec, Actor actor) throws IOException;
}
