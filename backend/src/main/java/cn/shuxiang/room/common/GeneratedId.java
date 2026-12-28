package cn.shuxiang.room.common;

/** 对于没有实体的写入，MyBatis 将数据库生成的主键写到这里，服务层可继续用它建立外键关联。 */
public class GeneratedId {
    private Long id;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
