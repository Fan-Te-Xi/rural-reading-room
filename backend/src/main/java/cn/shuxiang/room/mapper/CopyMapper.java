package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Copy;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/** 馆藏实物映射。copy 中每行代表手里的一册书，条码唯一。 */
public interface CopyMapper extends BaseMapper<Copy> {

    /** 列出书目下的每一册，供借出弹窗选择。 */
    @Select("select id,barcode,state,created_at from copy where book_id=#{bookId} order by id")
    List<Row> copies(long bookId);

    /** 维修或注销前按主键锁定目标。 */
    @Select("select * from copy where id=#{id} for update")
    Copy lockCopy(long id);

    /** 借出前按条码锁定实物。同一册书的第二个请求必须等第一个事务结束。 */
    @Select("select * from copy where barcode=#{barcode} for update")
    Copy lockByBarcode(@Param("barcode") String barcode);

    /** 只有在架的书能改成在借，返回值是实际改动的行数。 */
    @Update("update copy set state='ON_LOAN' where id=#{id} and state='AVAILABLE'")
    int lendCopy(long id);

    /** 成功归还后重新上架。 */
    @Update("update copy set state='AVAILABLE' where id=#{id} and state='ON_LOAN'")
    int releaseCopy(long id);

    /** 馆员可将未借出的书改为维修或注销。 */
    @Update("update copy set state=#{state} where id=#{id} and state<>'ON_LOAN'")
    int updateState(long id, String state);
}
