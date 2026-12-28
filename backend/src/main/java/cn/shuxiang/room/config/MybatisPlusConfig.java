package cn.shuxiang.room.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 统一配置数据库映射和分页，应用启动时只需加载一次。 */
@Configuration
// 扫描这里的 Mapper 接口，由 MyBatis 创建实现对象，再交给 Spring 注入服务层。
@MapperScan("cn.shuxiang.room.mapper")
public class MybatisPlusConfig {
    /** 分页插件根据连接识别 H2 或 PostgreSQL，自动查询总条数并只取指定页。 */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        var interceptor = new MybatisPlusInterceptor();
        var pagination = new PaginationInnerInterceptor();
        pagination.setMaxLimit(100L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
