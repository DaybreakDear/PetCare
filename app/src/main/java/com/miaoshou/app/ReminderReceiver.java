package com.miaoshou.app;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.time.LocalDate;

public class ReminderReceiver extends BroadcastReceiver {
  @Override // android.content.BroadcastReceiver
  public void onReceive(Context c, Intent i) {
    Store s = new Store(c);
    Store.Plan p = s.plan(i.getStringExtra("plan"));
    if (p == null || !s.enabled || !p.active) {
      return;
    }
    if (!"snooze".equals(i.getAction())
        && (p.snooze > System.currentTimeMillis()
            || (p.snooze == 0 && LocalDate.now().isBefore(p.due.minusDays(p.lead))))) {
      Reminders.schedule(c, s, p);
      return;
    }
    if ("snooze".equals(i.getAction())) {
      p.snooze = System.currentTimeMillis() + 1800000;
      ((NotificationManager) c.getSystemService(NotificationManager.class)).cancel(p.id, 1);
    } else {
      Reminders.notify(c, s, p);
      p.lastSent = System.currentTimeMillis();
      p.snooze = 0L;
    }
    s.save();
    Reminders.schedule(c, s, p);
  }
}
