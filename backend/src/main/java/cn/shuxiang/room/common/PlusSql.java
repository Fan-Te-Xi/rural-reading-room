package cn.shuxiang.room.common;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.stereotype.Component;

import java.util.*;

/** 使用当前事务执行 MyBatis-Plus 生成的单表语句和 XML 中的联表查询。 */
@Component
public class PlusSql {
    /** Spring 管理的数据库会话，和服务层共用事务。 */
    private final SqlSessionTemplate session;

    public PlusSql(SqlSessionTemplate session) {
        this.session = session;
    }

    /** 按主键查找一条记录。 */
    public <T> T selectById(Class<T> type, Object id) {
        return session.selectOne(type.getName() + ".selectById", id);
    }

    /** 按条件查一条记录，匹配多条时抛出异常。 */
    public <T> T selectOne(Class<T> type, Wrapper<T> query) {
        return session.selectOne(type.getName() + ".selectList", parameters(query, null));
    }

    /** 查询符合条件的实体列表。 */
    public <T> List<T> selectList(Class<T> type, Wrapper<T> query) {
        return session.selectList(type.getName() + ".selectList", parameters(query, null));
    }

    /** 分页查询实体，分页插件自动填入总条数。 */
    public <T> Page<T> selectPage(Class<T> type, Page<T> page, Wrapper<T> query) {
        page.setRecords(
                session.selectList(type.getName() + ".selectList", parameters(query, page)));
        return page;
    }

    /** 统计符合条件的行数。 */
    public <T> long selectCount(Class<T> type, Wrapper<T> query) {
        return session.<Long>selectOne(type.getName() + ".selectCount", parameters(query, null));
    }

    /** 判断是否存在匹配的记录。 */
    public <T> boolean exists(Class<T> type, Wrapper<T> query) {
        return selectCount(type, query) > 0;
    }

    /** 按查询列返回统计结果或日志列表。 */
    public <T> List<Row> selectRows(Class<T> type, Page<Row> page, Wrapper<T> query) {
        List<Map<String, Object>> rows =
                session.selectList(type.getName() + ".selectMaps", parameters(query, page));
        return rows.stream().map(Row::fromMap).toList();
    }

    /** 执行指定的联表查询，将日期等额外参数传给 XML。 */
    public List<Row> rows(
            String statement, Page<Row> page, Wrapper<?> query, Map<String, ?> extra) {
        var params = parameters(query, page);
        params.putAll(extra);
        return session.selectList(statement, params);
    }

    /** 新增记录，自动生成的主键会写回实体。 */
    public int insert(Object item) {
        return session.insert(item.getClass().getName() + ".insert", item);
    }

    /** 按条件更新指定字段，返回实际修改的行数。 */
    public <T> int update(Class<T> type, Wrapper<T> change) {
        return session.update(type.getName() + ".update", parameters(change, null));
    }

    /** 按条件删除记录，返回实际删除的行数。 */
    public <T> int delete(Class<T> type, Wrapper<T> query) {
        return session.delete(type.getName() + ".delete", parameters(query, null));
    }

    /** ew 是 MyBatis-Plus 读取查询条件时使用的参数名。 */
    private Map<String, Object> parameters(Wrapper<?> query, Page<?> page) {
        var values = new HashMap<String, Object>();
        values.put(Constants.WRAPPER, query);
        if (page != null) values.put("page", page);
        return values;
    }
}
