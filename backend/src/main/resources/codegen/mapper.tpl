package cn.shuxiang.room.mapper.generated;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.generated.entity.@@class@@Entity;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Repository;

/** 使用 MyBatis-Plus 读写扩展表。 */
@Repository
public class @@class@@Mapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public @@class@@Mapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 按编号倒序分页，最新添加的记录显示在最前面。 */
    public Page<@@class@@Entity> newestFirst(Page<@@class@@Entity> page) {
        return sql.selectPage(@@class@@Entity.class, page,
                Wrappers.<@@class@@Entity>lambdaQuery().orderByDesc(@@class@@Entity::getId));
    }

    /** 新增一条记录。 */
    public int insert(@@class@@Entity item) {
        return sql.insert(item);
    }

    /** 按编号和版本号修改记录。 */
    public int update(Wrapper<@@class@@Entity> change) {
        return sql.update(@@class@@Entity.class, change);
    }

    /** 按编号和版本号删除记录。 */
    public int delete(Wrapper<@@class@@Entity> query) {
        return sql.delete(@@class@@Entity.class, query);
    }
}
