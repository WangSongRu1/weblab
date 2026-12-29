package com.eduadmin.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 自动排课使用的教室池（B2）。
 *
 * <p>现有 schedule 表只有 classroom 名称、没有教室容量字段，因此先由配置提供
 * “可用教室 + 可容纳人数”。B1 后续若增加正式教室表，只需替换这个数据来源。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "eduadmin.schedule")
public class ScheduleProperties {

    /**
     * 默认值与种子数据的教室命名保持一致；可在 application.yml 覆盖为学校真实教室和容量。
     */
    private List<Room> autoRooms = new ArrayList<>(List.of(
            new Room("教 101", 120),
            new Room("教 201", 90),
            new Room("教 202", 60),
            new Room("教 301", 60),
            new Room("教 302", 60),
            new Room("实验楼 A-201", 50),
            new Room("实验楼 B-201", 40)
    ));

    @Data
    public static class Room {
        private String name;
        private int capacity;

        public Room() {
        }

        public Room(String name, int capacity) {
            this.name = name;
            this.capacity = capacity;
        }
    }
}
