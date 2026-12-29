package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.entity.Copy;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import java.util.List;

/** 馆藏实物映射。copy 中每行代表手里的一册书，条码唯一。 */
public interface CopyTableMapper extends BaseMapper<Copy> {

    /** 列出书目下的每一册，供借出弹窗选择。 */
    default List<Copy> copies(long bookId) {
        return selectList(
                Wrappers.<Copy>lambdaQuery().eq(Copy::getBookId, bookId).orderByAsc(Copy::getId));
    }

    /** 维修或注销前按主键锁定目标。 */
    default Copy lockCopy(long id) {
        return selectOne(Wrappers.<Copy>lambdaQuery().eq(Copy::getId, id).last("FOR UPDATE"));
    }

    /** 借出前按条码锁定实物。同一册书的第二个请求必须等第一个事务结束。 */
    default Copy lockByBarcode(String barcode) {
        return selectOne(
                Wrappers.<Copy>lambdaQuery().eq(Copy::getBarcode, barcode).last("FOR UPDATE"));
    }

    /** 只有在架的书能改成在借，返回值是实际改动的行数。 */
    default int lendCopy(long id) {
        return update(
                Wrappers.<Copy>lambdaUpdate()
                        .set(Copy::getState, "ON_LOAN")
                        .eq(Copy::getId, id)
                        .eq(Copy::getState, "AVAILABLE"));
    }

    /** 成功归还后重新上架。 */
    default int releaseCopy(long id) {
        return update(
                Wrappers.<Copy>lambdaUpdate()
                        .set(Copy::getState, "AVAILABLE")
                        .eq(Copy::getId, id)
                        .eq(Copy::getState, "ON_LOAN"));
    }

    /** 馆员可将未借出的书改为维修或注销。 */
    default int updateState(long id, String state) {
        return update(
                Wrappers.<Copy>lambdaUpdate()
                        .set(Copy::getState, state)
                        .eq(Copy::getId, id)
                        .ne(Copy::getState, "ON_LOAN"));
    }
}
