package com.miaoshou.app;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;

public final class Timing {
  private Timing() {}

  public static LocalDate nextDue(LocalDate completed, int days) {
    if (days < 1) {
      throw new IllegalArgumentException("周期必须大于 0");
    }
    return completed.plusDays(days);
  }

  public static long nextAlarm(
      LocalDate due,
      int leadDays,
      int hour,
      int minute,
      long lastSent,
      long snooze,
      long now,
      ZoneId zone) {
    if (snooze > 0) {
      return Math.max(snooze, now + 1000);
    }
    LocalDate first = due.minusDays(leadDays);
    LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
    LocalDate target = first.isAfter(today) ? first : today;
    if (lastSent > 0) {
      LocalDate sent = Instant.ofEpochMilli(lastSent).atZone(zone).toLocalDate();
      if (!target.isAfter(sent)) {
        target = sent.plusDays(1L);
      }
    }
    long time = target.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli();
    return Math.max(time, now + 1000);
  }

  public static String age(LocalDate birthday, LocalDate today) {
    Period p = Period.between(birthday, today);
    return p.getYears() > 0
        ? p.getYears() + " 岁 " + p.getMonths() + " 个月"
        : p.getMonths() > 0 ? p.getMonths() + " 个月" : Math.max(0, p.getDays()) + " 天";
  }
}
