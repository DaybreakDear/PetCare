package com.miaoshou.app;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import org.json.JSONObject;
import org.robolectric.Shadows;

final class TestData {
  static Store sample(Context context) {
    context.getSharedPreferences("care", 0).edit().clear().commit();
    Store s = new Store(context, new JSONObject());
    Store.Cat cat = new Store.Cat("团子", LocalDate.now().minusYears(2), "妹妹");
    cat.avatar = "orange";
    cat.breed = "英国短毛猫";
    Store.Cat dog = new Store.Cat("可乐", LocalDate.now().minusYears(1), "弟弟");
    dog.species = "狗";
    dog.avatar = "dog-shiba";
    dog.breed = "柴犬";
    s.cats.add(cat);
    s.cats.add(dog);
    Store.Plan plan = new Store.Plan(cat.id, "体内驱虫", LocalDate.now().plusDays(5), 30, 3);
    plan.dose = "半片";
    s.plans.add(plan);
    s.records.add(new Store.Record(cat.id, "体内驱虫", LocalDate.now().minusDays(4), "拜宠清", "饭后"));
    s.records.add(new Store.Record(dog.id, "疫苗", LocalDate.now().minusDays(4), "", "正常"));
    s.save();
    return s;
  }

  static View text(View view, String value) {
    if (view instanceof TextView && value.contentEquals(((TextView) view).getText())) return view;
    if (view instanceof ViewGroup)
      for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
        View found = text(((ViewGroup) view).getChildAt(i), value);
        if (found != null) return found;
      }
    return null;
  }

  static List<Spinner> spinners(View view) {
    List<Spinner> list = new ArrayList<>();
    if (view instanceof Spinner) list.add((Spinner) view);
    if (view instanceof ViewGroup)
      for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
        list.addAll(spinners(((ViewGroup) view).getChildAt(i)));
    return list;
  }

  static void click(AlertDialog dialog, int which) {
    dialog.getButton(which).performClick();
    Shadows.shadowOf(Looper.getMainLooper()).idle();
  }

  static EditText field(AlertDialog dialog, String label) {
    return dialog.getWindow().getDecorView().findViewWithTag("field:" + label);
  }
}
