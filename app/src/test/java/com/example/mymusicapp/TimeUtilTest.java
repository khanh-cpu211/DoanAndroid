package com.example.mymusicapp;

import static org.junit.Assert.assertEquals;

import com.example.mymusicapp.util.TimeUtil;

import org.junit.Test;

/** A7: kiểm thử hàm định dạng thời gian dùng ở Player / mini-player. */
public class TimeUtilTest {
    @Test public void zero() { assertEquals("00:00", TimeUtil.format(0)); }
    @Test public void negativeIsZero() { assertEquals("00:00", TimeUtil.format(-5000)); }
    @Test public void minutesSeconds() { assertEquals("01:23", TimeUtil.format(83_000)); }
    @Test public void dropsMillis() { assertEquals("00:59", TimeUtil.format(59_999)); }
    @Test public void hours() { assertEquals("1:02:03", TimeUtil.format(3_723_000)); }
}
