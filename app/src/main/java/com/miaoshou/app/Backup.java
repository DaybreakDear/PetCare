package com.miaoshou.app;

import android.content.Context;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class Backup {
  public static final int MAX_BYTES = 20971520;

  private Backup() {}

  public static byte[] export(Store store) throws IOException {
    try {
      JSONObject data = store.json();
      JSONArray plans = data.getJSONArray("plans");
      for (int i = 0; i < plans.length(); i++) {
        plans.getJSONObject(i).put("lastSent", 0).put("snooze", 0);
      }
      byte[] bytes =
          new JSONObject()
              .put("format", "miaoshou-backup")
              .put("version", 3)
              .put("exportedAt", Instant.now().toString())
              .put("data", data)
              .toString()
              .getBytes(StandardCharsets.UTF_8);
      if (bytes.length > 20971520) {
        throw new IOException("备份超过 20 MB，暂不支持导出");
      }
      return bytes;
    } catch (JSONException e) {
      throw new IOException("无法生成备份", e);
    }
  }

  public static Store parse(Context c, InputStream in) throws IOException {
    return parse(c, Avatars.readLimited(in, MAX_BYTES));
  }

  public static Store parse(Context c, byte[] bytes) throws IOException {
    if (bytes.length > 20971520) {
      throw new IOException("备份文件不能超过 20 MB");
    }
    try {
      JSONObject root = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
      if ("MiaoCare".equals(root.optString("app"))) {
        root = ReferenceBackup.convert(root);
      }
      if (!"miaoshou-backup".equals(root.getString("format"))
          || (root.getInt("version") != 1
              && root.getInt("version") != 2
              && root.getInt("version") != 3)) {
        throw new IOException("请选择喵守导出的 JSON 完整备份文件");
      }
      JSONObject data = root.getJSONObject("data");
      JSONArray cats = data.getJSONArray("cats");
      JSONArray plans = data.getJSONArray("plans");
      JSONArray records = data.getJSONArray("records");
      if (cats.length() > 200 || plans.length() > 1000 || records.length() > 50000) {
        throw new IOException("备份中的数据数量超过支持范围");
      }
      int hour = data.getInt("hour");
      int minute = data.getInt("minute");
      data.getBoolean("enabled");
      int defaultLead = data.has("defaultLead") ? data.getInt("defaultLead") : 3;
      if (defaultLead < 0 || defaultLead > 365) {
        throw new IOException("默认提前提醒天数无效");
      }
      if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
        throw new IOException("提醒时间无效");
      }
      if (data.has("theme") && !AppPalette.valid(data.getString("theme"))) {
        throw new IOException("主题设置无效");
      }
      Store snapshot = new Store(c, data);
      validate(snapshot);
      for (Store.Plan p : snapshot.plans) {
        p.lastSent = 0L;
        p.snooze = 0L;
      }
      return snapshot;
    } catch (IllegalArgumentException | IllegalStateException | JSONException e) {
      throw new IOException("备份格式无效或已损坏，未修改现有数据", e);
    }
  }

  private static void validate(Store s) throws IOException {
    if (!AppPalette.valid(s.theme)) {
      throw new IOException("主题设置无效");
    }
    Set<String> cats = new HashSet<>();
    Set<String> plans = new HashSet<>();
    Set<String> records = new HashSet<>();
    Set<String> types = new HashSet<>();
    for (Store.Cat c : s.cats) {
      id(c.id, cats);
      if (c.name.trim().isEmpty()
          || c.name.length() > 30
          || c.birthday.isAfter(LocalDate.now())
          || c.birthday.isBefore(LocalDate.of(1900, 1, 1))) {
        throw new IOException("宠物档案数据无效");
      }
      if (!Arrays.asList("未设置", "妹妹", "弟弟").contains(c.sex) || !Avatars.valid(c.avatar)) {
        throw new IOException("宠物性别或头像类型无效");
      }
      if (!Care.species(c.species)
          || c.breed.length() > 120
          || c.note.length() > 10000
          || !Double.isFinite(c.weight)
          || c.weight < 0.0d
          || c.weight > 1000.0d) {
        throw new IOException("宠物档案字段无效");
      }
      Avatars.validatePhoto(c.photo);
    }
    for (Store.Plan p : s.plans) {
      id(p.id, plans);
      if (!cats.contains(p.catId)
          || !Care.type(p.type)
          || !types.add(p.catId + "/" + p.type + "/" + Care.title(p))
          || p.days < 1
          || p.days > 3650
          || Care.value(p) < 1
          || Care.value(p) > 3650
          || !Arrays.asList(Care.UNITS).contains(p.unit)
          || p.title.length() > 120
          || p.dose.length() > 1000
          || p.note.length() > 10000
          || p.lead < 0
          || p.lead > 365
          || p.due.isBefore(LocalDate.of(1900, 1, 1))
          || p.due.isAfter(LocalDate.of(9999, 12, 31))
          || (p.cycleStart != null && !p.cycleStart.isBefore(p.due))) {
        throw new IOException("照护计划数据无效或重复");
      }
    }
    Set<String> weightDays = new HashSet<>();
    for (Store.Record r : s.records) {
      id(r.id, records);
      if (Care.WEIGHT.equals(r.type)) {
        if (!Double.isFinite(r.weightKg)
            || r.weightKg <= 0
            || r.weightKg > 1000
            || !r.planId.isEmpty()
            || !weightDays.add(r.catId + "/" + r.date))
          throw new IOException("体重记录无效，或同一宠物当天存在重复体重");
      } else if (r.weightKg != 0) throw new IOException("照护记录包含无效体重字段");
      if (!cats.contains(r.catId)
          || !type(r.type)
          || r.date.isAfter(LocalDate.now())
          || r.date.isBefore(LocalDate.of(1900, 1, 1))
          || r.title.length() > 120
          || r.dose.length() > 1000
          || r.medicine.length() > 10000
          || r.note.length() > 10000) {
        throw new IOException("照护记录数据无效");
      }
    }
  }

  static boolean type(String s) {
    return Care.recordType(s);
  }

  static void id(String id, Set<String> seen) throws IOException {
    if (id.trim().isEmpty() || id.length() > 80 || !seen.add(id)) {
      throw new IOException("备份存在无效或重复的数据编号");
    }
  }

  public static Store combine(Context context, Store current, Store incoming, boolean replace)
      throws IOException {
    try {
      Store result =
          replace ? new Store(context, incoming.json()) : new Store(context, current.json());
      if (!replace) {
        for (Store.Cat cat : incoming.cats) {
          if (result.cat(cat.id) == null) {
            result.cats.add(new Store.Cat(cat.json()));
          }
        }
        for (Store.Plan p : incoming.plans) {
          boolean found = false;
          for (Store.Plan old : result.plans) {
            if (old.id.equals(p.id)
                || (old.catId.equals(p.catId)
                    && old.type.equals(p.type)
                    && Care.title(old).equals(Care.title(p)))) {
              found = true;
              break;
            }
          }
          if (!found) {
            result.plans.add(new Store.Plan(p.json()));
          }
        }
        Set<String> ids = new HashSet<>();
        Iterator<Store.Record> it = result.records.iterator();
        while (it.hasNext()) {
          ids.add(it.next().id);
        }
        for (Store.Record r : incoming.records) {
          if (Care.WEIGHT.equals(r.type) && result.weightOn(r.catId, r.date) != null) continue;
          if (ids.add(r.id)) result.records.add(new Store.Record(r.json()));
        }
      }
      validate(result);
      result.refreshRecordedWeights();
      if (result.cats.size() > 200 || result.plans.size() > 1000 || result.records.size() > 50000) {
        throw new IOException("合并后的数据数量超过支持范围");
      }
      for (Store.Plan p2 : result.plans) {
        if (replace || current.plan(p2.id) == null) {
          p2.lastSent = 0L;
          p2.snooze = 0L;
        }
      }
      if (result.json().toString().getBytes(StandardCharsets.UTF_8).length > 20971520) {
        throw new IOException("合并后数据超过 20 MB");
      }
      return result;
    } catch (JSONException e) {
      throw new IOException("无法准备导入数据", e);
    }
  }

  public static Store apply(Context c, Store incoming, boolean replace) throws IOException {
    Store current = new Store(c);
    Store result = combine(c, current, incoming, replace);
    result.revision = Store.id();
    try {
      result.save();
      for (Store.Plan p : current.plans) {
        Reminders.clear(c, p);
      }
      for (Store.Plan p2 : result.plans) {
        Reminders.schedule(c, result, p2);
      }
      return result;
    } catch (IllegalStateException e) {
      throw new IOException("保存失败，未变更提醒安排", e);
    }
  }
}
