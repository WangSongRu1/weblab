package com.eduadmin.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * 周次区间值对象。支持 "1-16"、"1-8,10-16"、"1,3,5-7" 以及中文逗号、可选的“周”字。
 * 采用闭区间；两端都包含。
 */
public final class WeekRange {

    private final List<int[]> ranges;

    private WeekRange(List<int[]> ranges) {
        this.ranges = ranges;
    }

    public static WeekRange parse(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("周次范围不能为空");
        }
        String normalized = expression.trim()
                .replace("周", "")
                .replace('，', ',')
                .replace('；', ',')
                .replace(';', ',');
        List<int[]> ranges = new ArrayList<>();
        for (String part : normalized.split(",")) {
            String piece = part.trim();
            if (piece.isEmpty()) {
                throw new IllegalArgumentException("周次范围格式错误：" + expression);
            }
            String[] bounds = piece.split("-", -1);
            if (bounds.length > 2) {
                throw new IllegalArgumentException("周次范围格式错误：" + expression);
            }
            int start = parsePositive(bounds[0], expression);
            int end = bounds.length == 2 ? parsePositive(bounds[1], expression) : start;
            if (start > end || end > 60) {
                throw new IllegalArgumentException("周次范围必须在 1~60 周内且起始周不大于结束周");
            }
            ranges.add(new int[]{start, end});
        }
        return new WeekRange(ranges);
    }

    private static int parsePositive(String text, String original) {
        try {
            int value = Integer.parseInt(text.trim());
            if (value < 1) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("周次范围格式错误：" + original);
        }
    }

    public boolean overlaps(WeekRange other) {
        for (int[] a : ranges) {
            for (int[] b : other.ranges) {
                if (a[0] <= b[1] && b[0] <= a[1]) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean overlaps(String left, String right) {
        return parse(left).overlaps(parse(right));
    }
}
