package cn.shuxiang.room.mapper.generated;

import cn.shuxiang.room.generated.entity.@@class@@Entity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/** MyBatis-Plus 根据实体映射提供增删改查。 */
public interface @@class@@Mapper extends BaseMapper<@@class@@Entity> {
    /** 按编号倒序分页，最新添加的记录显示在最前面。 */
    default Page<@@class@@Entity> newestFirst(Page<@@class@@Entity> page) {
        return selectPage(page, Wrappers.<@@class@@Entity>lambdaQuery()
                .orderByDesc(@@class@@Entity::getId));
    }
}
