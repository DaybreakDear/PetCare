package com.miaoshou.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class RestoreReceiver extends BroadcastReceiver {
  @Override // android.content.BroadcastReceiver
  public void onReceive(Context c, Intent i) {
    String action = i.getAction();
    if ("android.intent.action.BOOT_COMPLETED".equals(action)
        || "android.intent.action.TIMEZONE_CHANGED".equals(action)
        || "android.intent.action.TIME_SET".equals(action)
        || "android.intent.action.MY_PACKAGE_REPLACED".equals(action)
        || "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(action)) {
      Reminders.restore(c);
    }
  }
}
