package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 安装信息实体，对应 install_info 表中的一行。 */
@TableName("install_info")
public class InstallInfo {
    /** 单例编号，固定为 1。 */
    @TableId(type = IdType.INPUT)
    private Integer id;

    /** 是否使用演示模式，防止混用环境。 */
    private Boolean demo;

    /** 首次初始化时间。 */
    private LocalDateTime installedAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Boolean getDemo() {
        return demo;
    }

    public void setDemo(Boolean demo) {
        this.demo = demo;
    }

    public LocalDateTime getInstalledAt() {
        return installedAt;
    }

    public void setInstalledAt(LocalDateTime installedAt) {
        this.installedAt = installedAt;
    }
}
