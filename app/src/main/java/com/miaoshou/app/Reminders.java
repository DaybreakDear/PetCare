package com.miaoshou.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

public final class Reminders {
  public static final String CHANNEL = "deworming_v1";

  private Reminders() {}

  public static void channel(Context c) {
    NotificationChannel n =
        new NotificationChannel(CHANNEL, "宠物照护提醒", NotificationManager.IMPORTANCE_HIGH);
    n.setDescription("驱虫、疫苗、用药、体检等照护计划的提前和到期提醒");
    n.enableVibration(true);
    ((NotificationManager) c.getSystemService(NotificationManager.class))
        .createNotificationChannel(n);
  }

  static PendingIntent alarmIntent(Context c, Store.Plan p) {
    Intent i =
        new Intent(c, (Class<?>) ReminderReceiver.class)
            .setAction("remind")
            .setData(Uri.parse("miaoshou://alarm/" + p.id))
            .putExtra("plan", p.id);
    return PendingIntent.getBroadcast(
        c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  public static void schedule(Context c, Store s, Store.Plan p) {
    AlarmManager a = (AlarmManager) c.getSystemService(AlarmManager.class);
    a.cancel(alarmIntent(c, p));
    if (!s.enabled || !p.active || s.cat(p.catId) == null) {
      return;
    }
    long at =
        Timing.nextAlarm(
            p.due,
            p.lead,
            s.hour,
            s.minute,
            p.lastSent,
            p.snooze,
            System.currentTimeMillis(),
            ZoneId.systemDefault());
    try {
      if (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms()) {
        a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(c, p));
      } else {
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(c, p));
      }
    } catch (SecurityException e) {
      a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(c, p));
    }
  }

  public static void restore(Context c) {
    channel(c);
    Store s = new Store(c);
    for (Store.Plan p : s.plans) {
      schedule(c, s, p);
    }
  }

  public static void clear(Context c, Store.Plan p) {
    ((AlarmManager) c.getSystemService(AlarmManager.class)).cancel(alarmIntent(c, p));
    ((NotificationManager) c.getSystemService(NotificationManager.class)).cancel(p.id, 1);
  }

  public static void notify(Context c, Store s, Store.Plan p) {
    String text;
    channel(c);
    Store.Cat cat = s.cat(p.catId);
    if (cat == null) {
      return;
    }
    if (Build.VERSION.SDK_INT >= 33
        && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
            != PackageManager.PERMISSION_GRANTED) {
      return;
    }
    Intent open =
        new Intent(c, (Class<?>) MainActivity.class)
            .setData(Uri.parse("miaoshou://complete/" + p.id))
            .putExtra("complete", p.id)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    PendingIntent content =
        PendingIntent.getActivity(
            c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Intent snooze =
        new Intent(c, (Class<?>) ReminderReceiver.class)
            .setAction("snooze")
            .setData(Uri.parse("miaoshou://snooze/" + p.id))
            .putExtra("plan", p.id);
    PendingIntent later =
        PendingIntent.getBroadcast(
            c, 0, snooze, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    long d = ChronoUnit.DAYS.between(LocalDate.now(), p.due);
    if (d > 0) {
      text = "还有 " + d + " 天到期，计划日期 " + p.due;
    } else {
      text = d == 0 ? "今天有照护计划到期，完成后请记录。" : "已逾期 " + (-d) + " 天，完成后请记录。";
    }
    Notification n =
        new Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_cat)
            .setColor(AppPalette.of(s.theme).primary)
            .setContentTitle(cat.name + " · " + Care.title(p) + "提醒")
            .setContentText(text)
            .setStyle(new Notification.BigTextStyle().bigText(text))
            .setContentIntent(content)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .addAction(new Notification.Action.Builder((Icon) null, "记录完成", content).build())
            .addAction(new Notification.Action.Builder((Icon) null, "30 分钟后提醒", later).build())
            .build();
    ((NotificationManager) c.getSystemService(NotificationManager.class)).notify(p.id, 1, n);
  }
}
