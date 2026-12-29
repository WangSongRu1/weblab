package com.eduadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @param type       TEACHER / CLASS / CLASSROOM
 * @param scheduleId 与当前候选排课冲突的已存在排课记录 id
 * @param message    可直接展示给用户的中文说明
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Conflict {

    private String type;
    private Long scheduleId;
    private String message;
}
