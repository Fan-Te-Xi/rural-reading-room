package cn.shuxiang.room.config;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.autoconfigure.ConfigurationCustomizer;
import com.baomidou.mybatisplus.core.injector.methods.*;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;

import java.util.List;

/** 统一配置数据库映射和分页，应用启动时只需加载一次。 */
@Configuration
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

    /** 按实体注册 MyBatis-Plus 的常用语句，每张表无需再写一个接口。 */
    @Bean
    public ConfigurationCustomizer registerEntities() {
        return configuration -> {
            var scanner = new ClassPathScanningCandidateComponentProvider(false);
            scanner.addIncludeFilter(new AnnotationTypeFilter(TableName.class));
            for (var bean : scanner.findCandidateComponents("cn.shuxiang.room")) {
                Class<?> type =
                        ClassUtils.resolveClassName(
                                bean.getBeanClassName(), getClass().getClassLoader());
                registerEntity(configuration, type);
            }
        };
    }

    /** 以实体全名区分不同表的同名操作。 */
    public static void registerEntity(
            org.apache.ibatis.session.Configuration configuration, Class<?> type) {
        var builder = new MapperBuilderAssistant(configuration, type.getName());
        builder.setCurrentNamespace(type.getName());
        var table = TableInfoHelper.initTableInfo(builder, type);
        for (var method :
                List.of(
                        new SelectById(),
                        new SelectList(),
                        new SelectCount(),
                        new SelectMaps(),
                        new Insert(),
                        new Update(),
                        new Delete())) {
            method.inject(builder, type, type, table);
        }
    }
}
