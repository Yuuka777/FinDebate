package com.findebate.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 持久层配置：扫描 Mapper 接口与注册分页插件。
 */
@Configuration
@MapperScan(MybatisPlusConfig.MAPPER_PACKAGE)
public class MybatisPlusConfig {

    /**
     * Mapper 接口所在包
     */
    public static final String MAPPER_PACKAGE = "com.findebate.mapper";

    /**
     * 创建 MyBatis-Plus 拦截器链并注册 MySQL 分页插件。
     *
     * @return 拦截器链
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        //创建拦截器链
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        //注册分页插件，分页语句由插件改写
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        //返回拦截器链
        return interceptor;
    }
}
