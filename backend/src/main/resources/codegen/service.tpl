package cn.shuxiang.room.generated.service;

import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.generator.GeneratedRecordRequest;
import cn.shuxiang.room.security.Actor;

import java.util.Map;

/** @@module@@ 模块的业务接口，控制器通过该接口访问数据。 */
public interface @@class@@Service {

    /** 按页读取记录。 */
    PageResult list(int page, int size);

    /** 保存新记录并返回编号。 */
    Map<String, Long> add(GeneratedRecordRequest input, Actor actor);

    /** 核对版本后保存修改。 */
    void update(long id, GeneratedRecordRequest input, Actor actor);

    /** 按编号和版本删除记录。 */
    void delete(long id, int rev, Actor actor);
}
