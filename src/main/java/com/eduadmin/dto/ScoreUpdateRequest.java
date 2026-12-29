package com.eduadmin.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ScoreUpdateRequest {

    /**
     * 传 null 表示清空成绩；否则必须在 0~100。
     */
    private BigDecimal score;
}
