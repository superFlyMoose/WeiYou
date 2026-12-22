package com.weiyou.mall;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 应用启动类，扫描 module 包下的 Mapper。
 */
@SpringBootApplication
@MapperScan("com.weiyou.mall.module")
public class WeiyouMallApplication {

    public static void main(String[] args) {
        SpringApplication.run(WeiyouMallApplication.class, args);
    }
}
