package com.miaoshou.app;

import java.time.*;
import org.json.*;

/** Compatibility with the original MiaoCare reference project's exported JSON. */
final class ReferenceBackup {
  private ReferenceBackup() {}

  static String day(long millis) {
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toString();
  }

  static String avatar(String preset, String species) {
    switch (preset) {
      case "cat_orange":
        return "orange";
      case "cat_tuxedo":
        return "tuxedo";
      case "cat_tabby":
        return "tabby";
      case "cat_ragdoll":
        return "ragdoll";
      case "cat_black":
        return "black";
      case "cat_white":
        return "white";
      case "dog_shiba":
        return "dog-shiba";
      case "dog_corgi":
        return "dog-corgi";
      case "dog_husky":
        return "dog-husky";
      case "dog_poodle":
        return "dog-poodle";
      default:
        return Avatars.defaultFor(species);
    }
  }

  static JSONObject convert(JSONObject source) throws JSONException {
    if (source.getInt("version") != 1) throw new IllegalArgumentException("不支持的 MiaoCare 备份版本");
    JSONArray pets = source.getJSONArray("pets"),
        plans = source.getJSONArray("plans"),
        records = source.getJSONArray("records");
    if (pets.length() > 200 || plans.length() > 1000 || records.length() > 50000)
      throw new IllegalArgumentException("数据数量超过支持范围");
    JSONArray a = new JSONArray(), b = new JSONArray(), c = new JSONArray();
    for (int i = 0; i < pets.length(); i++) {
      JSONObject x = pets.getJSONObject(i);
      long id = x.getLong("id");
      if (id <= 0) throw new IllegalArgumentException("宠物编号无效");
      String species = Care.speciesFromReference(x.optString("species")),
          gender = x.optString("gender");
      boolean birth = x.has("birthday") && !x.isNull("birthday");
      a.put(
          new JSONObject()
              .put("id", "ref-pet-" + id)
              .put("name", x.getString("name"))
              .put("species", species)
              .put("breed", x.optString("breed", ""))
              .put("birthday", birth ? day(x.getLong("birthday")) : LocalDate.now().toString())
              .put("birthdayKnown", birth)
              .put("sex", gender.equals("FEMALE") ? "妹妹" : gender.equals("MALE") ? "弟弟" : "未设置")
              .put("weight", x.isNull("weightKg") ? 0 : x.optDouble("weightKg", 0))
              .put("neutered", x.optBoolean("neutered", false))
              .put("note", x.optString("note", ""))
              .put("avatar", avatar(x.optString("avatarPresetId"), species))
              .put("photo", x.optString("avatarBase64", "")));
    }
    for (int i = 0; i < plans.length(); i++) {
      JSONObject x = plans.getJSONObject(i);
      long id = x.getLong("id");
      if (id <= 0) throw new IllegalArgumentException("计划编号无效");
      String unit = x.optString("intervalUnit", "DAY");
      String converted =
          unit.equals("WEEK") ? "周" : unit.equals("MONTH") ? "个月" : unit.equals("YEAR") ? "年" : "天";
      int n = x.getInt("intervalValue");
      b.put(
          new JSONObject()
              .put("id", "ref-plan-" + id)
              .put("catId", "ref-pet-" + x.getLong("petId"))
              .put("title", x.getString("title"))
              .put("type", Care.typeFromReference(x.getString("category")))
              .put("days", n)
              .put("interval", n)
              .put("unit", converted)
              .put("due", day(x.getLong("nextDueDate")))
              .put("lead", x.getInt("remindDaysBefore"))
              .put("active", x.optBoolean("active", true))
              .put("dose", x.optString("dose", ""))
              .put("note", x.optString("note", "")));
    }
    for (int i = 0; i < records.length(); i++) {
      JSONObject x = records.getJSONObject(i);
      long id = x.getLong("id");
      if (id <= 0) throw new IllegalArgumentException("记录编号无效");
      c.put(
          new JSONObject()
              .put("id", "ref-record-" + id)
              .put("catId", "ref-pet-" + x.getLong("petId"))
              .put("type", Care.typeFromReference(x.getString("category")))
              .put("title", x.getString("title"))
              .put("date", day(x.getLong("doneAt")))
              .put("medicine", "")
              .put("dose", x.optString("dose", ""))
              .put("note", x.optString("note", ""))
              .put("planId", x.isNull("planId") ? "" : "ref-plan-" + x.optLong("planId")));
    }
    JSONObject data =
        new JSONObject()
            .put("cats", a)
            .put("plans", b)
            .put("records", c)
            .put("hour", 9)
            .put("minute", 0)
            .put("enabled", true);
    return new JSONObject().put("format", "miaoshou-backup").put("version", 2).put("data", data);
  }
}
