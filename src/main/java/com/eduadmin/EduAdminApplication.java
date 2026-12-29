package com.eduadmin;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * EduAdmin 智慧教务管理系统启动类 [B1]
 */
@SpringBootApplication
@MapperScan("com.eduadmin.mapper")
public class EduAdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(EduAdminApplication.class, args);
    }
}
