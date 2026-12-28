package cn.shuxiang.room.mapper.generated;

import cn.shuxiang.room.common.GeneratedId;
import cn.shuxiang.room.common.Row;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;
import java.util.List;
import java.time.LocalDateTime;

/** 分页由 MyBatis-Plus 处理。字段值按定义顺序绑定，修改和删除都核对版本。 */
public interface @@class@@Mapper {
    @Select("select * from @@table@@ order by id desc")
    Page<Row> list(Page<Row> page);

    @Insert("insert into @@table@@(@@columns@@,creator_id,created_at) values(@@placeholders@@,#{actorId},#{now})")
    @Options(useGeneratedKeys=true,keyColumn="id",keyProperty="key.id")
    int add(@Param("key") GeneratedId key,@Param("values") List<Object> values,
            @Param("actorId") long actorId,@Param("now") LocalDateTime now);

    @Update("update @@table@@ set @@update@@,rev=rev+1 where id=#{id} and rev=#{rev}")
    int edit(@Param("values") List<Object> values,@Param("id") long id,@Param("rev") Integer rev);

    @Delete("delete from @@table@@ where id=#{id} and rev=#{rev}")
    int remove(@Param("id") long id,@Param("rev") int rev);
}
