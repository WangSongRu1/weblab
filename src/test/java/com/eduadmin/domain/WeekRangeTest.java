package com.eduadmin.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WeekRangeTest {

    @Test
    void parsesAndOverlapsIntervals() {
        assertThat(WeekRange.overlaps("1-16", "8-20")).isTrue();
        assertThat(WeekRange.overlaps("1-8", "9-16")).isFalse();
        assertThat(WeekRange.overlaps("1-8,10-16", "9")).isFalse();
        assertThat(WeekRange.overlaps("1-8,10-16", "16-18")).isTrue();
        assertThat(WeekRange.overlaps("1，3，5-7周", "6")).isTrue();
    }

    @Test
    void rejectsMalformedOrOutOfRangeExpressions() {
        assertThatThrownBy(() -> WeekRange.parse("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WeekRange.parse("8-1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WeekRange.parse("1-99")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WeekRange.parse("a-b")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WeekRange.parse("1,,2")).isInstanceOf(IllegalArgumentException.class);
    }
}
