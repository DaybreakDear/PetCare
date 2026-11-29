package com.miaoshou.app;

import android.content.Context;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class Store {
  public final List<Cat> cats;
  final Context context;
  public int defaultLead;
  public boolean enabled;
  public int hour;
  public int minute;
  public final List<Plan> plans;
  public final List<Record> records;
  public String revision;
  public String theme;

  public Store(Context c) {
    this(c, read(c));
  }

  private static JSONObject read(Context c) {
    try {
      return new JSONObject(c.getSharedPreferences("care", 0).getString("data", "{}"));
    } catch (JSONException e) {
      throw new IllegalStateException("本地数据无法读取，请保留应用数据并联系支持", e);
    }
  }

  Store(Context c, JSONObject root) {
    this.cats = new ArrayList();
    this.plans = new ArrayList();
    this.records = new ArrayList();
    this.hour = 9;
    this.minute = 0;
    this.defaultLead = 3;
    this.enabled = true;
    this.revision = "";
    String str = AppPalette.DEFAULT;
    this.theme = AppPalette.DEFAULT;
    this.context = c.getApplicationContext();
    try {
      this.hour = root.optInt("hour", 9);
      this.minute = root.optInt("minute", 0);
      this.defaultLead = root.optInt("defaultLead", 3);
      this.enabled = root.optBoolean("enabled", true);
      String themeId = root.optString("theme", AppPalette.DEFAULT);
      this.theme = AppPalette.valid(themeId) ? themeId : str;
      this.revision = root.optString("revision", "");
      JSONArray a = root.optJSONArray("cats");
      if (a != null) {
        for (int i = 0; i < a.length(); i++) {
          this.cats.add(new Cat(a.getJSONObject(i)));
        }
      }
      JSONArray a2 = root.optJSONArray("plans");
      if (a2 != null) {
        for (int i2 = 0; i2 < a2.length(); i2++) {
          this.plans.add(new Plan(a2.getJSONObject(i2)));
        }
      }
      JSONArray a3 = root.optJSONArray("records");
      if (a3 != null) {
        for (int i3 = 0; i3 < a3.length(); i3++) {
          this.records.add(new Record(a3.getJSONObject(i3)));
        }
      }
    } catch (DateTimeException | JSONException e) {
      throw new IllegalStateException("数据格式无法读取", e);
    }
  }

  JSONObject json() throws JSONException {
    JSONObject r = new JSONObject();
    JSONArray c = new JSONArray();
    JSONArray p = new JSONArray();
    JSONArray h = new JSONArray();
    for (Cat x : this.cats) {
      c.put(x.json());
    }
    for (Plan x2 : this.plans) {
      p.put(x2.json());
    }
    for (Record x3 : this.records) {
      h.put(x3.json());
    }
    return r.put("cats", c)
        .put("plans", p)
        .put("records", h)
        .put("hour", this.hour)
        .put("minute", this.minute)
        .put("defaultLead", this.defaultLead)
        .put("enabled", this.enabled)
        .put("theme", this.theme)
        .put("revision", this.revision);
  }

  public synchronized void save() {
    try {
      if (!this.context
          .getSharedPreferences("care", 0)
          .edit()
          .putString("data", json().toString())
          .commit()) {
        throw new IllegalStateException("保存失败，请检查存储空间");
      }
    } catch (JSONException e) {
      throw new IllegalStateException(e);
    }
  }

  public Cat cat(String id) {
    for (Cat c : this.cats) {
      if (c.id.equals(id)) {
        return c;
      }
    }
    return null;
  }

  public Plan plan(String id) {
    for (Plan p : this.plans) {
      if (p.id.equals(id)) {
        return p;
      }
    }
    return null;
  }

  public void complete(Plan p, LocalDate date, String medicine, String note) {
    complete(p, date, medicine, note, p.dose);
  }

  public void complete(Plan p, LocalDate date, String medicine, String note, String dose) {
    if (date.isAfter(LocalDate.now())) {
      throw new IllegalArgumentException("实际完成日期不能晚于今天");
    }
    Record record = new Record(p.catId, p.type, date, medicine, note);
    record.title = Care.title(p);
    record.dose = dose;
    record.planId = p.id;
    this.records.add(0, record);
    p.due = Care.nextDue(p, date);
    p.cycleStart = date;
    p.lastSent = 0L;
    p.snooze = 0L;
    save();
    Reminders.clear(this.context, p);
    Reminders.schedule(this.context, this, p);
  }

  public LocalDate cycleStart(Plan plan) {
    if (plan.cycleStart != null) {
      return plan.cycleStart;
    }
    Record aligned = null;
    Record latest = null;
    for (Record record : this.records) {
      if (record.planId.equals(plan.id)
          && record.catId.equals(plan.catId)
          && record.type.equals(plan.type)) {
        if (latest == null || record.date.isAfter(latest.date)) {
          latest = record;
        }
        if (Care.nextDue(plan, record.date).equals(plan.due)
            && (aligned == null || record.date.isAfter(aligned.date))) {
          aligned = record;
        }
      }
    }
    return aligned != null
        ? aligned.date
        : latest != null ? latest.date : Care.subtract(plan.due, Care.value(plan), plan.unit);
  }

  public Record record(String id) {
    for (Record r : this.records) {
      if (r.id.equals(id)) {
        return r;
      }
    }
    return null;
  }

  public Plan matchingPlan(String catId, String type) {
    for (Plan p : this.plans) {
      if (p.catId.equals(catId) && p.type.equals(type)) {
        return p;
      }
    }
    return null;
  }

  public Plan planForRecord(Record record, String catId, String type) {
    Plan linked = plan(record.planId);
    if (linked != null && linked.catId.equals(catId) && linked.type.equals(type)) {
      return linked;
    }
    Plan match = null;
    for (Plan p : this.plans) {
      if (p.catId.equals(catId) && p.type.equals(type)) {
        if (match != null) {
          return null;
        }
        match = p;
      }
    }
    return match;
  }

  public void editRecord(
      String id,
      String catId,
      String type,
      LocalDate date,
      String medicine,
      String note,
      boolean updatePlan) {
    Record prior = record(id);
    editRecord(
        id,
        catId,
        type,
        date,
        medicine,
        note,
        updatePlan,
        prior == null ? "" : prior.title,
        prior != null ? prior.dose : "");
  }

  public void editRecord(
      String id,
      String catId,
      String type,
      LocalDate date,
      String medicine,
      String note,
      boolean updatePlan,
      String title,
      String dose) {
    Record r = record(id);
    if (r == null) {
      throw new IllegalArgumentException("此记录已不存在，请刷新记录页");
    }
    if (Care.WEIGHT.equals(r.type) || Care.WEIGHT.equals(type))
      throw new IllegalArgumentException("请使用体重记录表单");
    if (cat(catId) == null || !Backup.type(type)) {
      throw new IllegalArgumentException("请选择有效的猫咪和驱虫类型");
    }
    if (date == null || date.isAfter(LocalDate.now()) || date.isBefore(LocalDate.of(1900, 1, 1))) {
      throw new IllegalArgumentException("驱虫日期须在 1900 年至今天之间");
    }
    if (medicine.length() > 10000 || note.length() > 10000) {
      throw new IllegalArgumentException("药品或备注不能超过 10000 个字");
    }
    if (title.length() > 120 || dose.length() > 1000) {
      throw new IllegalArgumentException("事项最多 120 字，用量最多 1000 字");
    }
    Plan p = planForRecord(r, catId, type);
    if (updatePlan && p == null) {
      throw new IllegalArgumentException("没有唯一对应计划，请取消同步并到计划页选择具体计划");
    }
    if (!r.catId.equals(catId) || !r.type.equals(type)) {
      r.planId = "";
    }
    r.catId = catId;
    r.type = type;
    r.date = date;
    r.medicine = medicine;
    r.note = note;
    r.title = title;
    r.dose = dose;
    if (updatePlan) {
      r.planId = p.id;
      p.due = Care.nextDue(p, date);
      p.cycleStart = date;
      p.lastSent = 0L;
      p.snooze = 0L;
    }
    save();
    if (updatePlan) {
      Reminders.clear(this.context, p);
      Reminders.schedule(this.context, this, p);
    }
  }

  public void deleteRecord(String id) {
    Record r = record(id);
    if (r == null) {
      throw new IllegalArgumentException("此记录已不存在，请刷新记录页");
    }
    this.records.remove(r);
    if (Care.WEIGHT.equals(r.type)) updateLatestWeight(r.catId);
    save();
  }

  public Record weightOn(String catId, LocalDate date) {
    for (Record r : records)
      if (Care.WEIGHT.equals(r.type) && r.catId.equals(catId) && r.date.equals(date)) return r;
    return null;
  }

  public Record recordWeight(String id, String catId, LocalDate date, double kg, String note) {
    if (cat(catId) == null) throw new IllegalArgumentException("请选择宠物");
    if (date == null || date.isAfter(LocalDate.now()) || date.isBefore(LocalDate.of(1900, 1, 1)))
      throw new IllegalArgumentException("记录日期须在 1900 年至今天之间");
    if (!Double.isFinite(kg) || kg <= 0 || kg > 1000)
      throw new IllegalArgumentException("体重请填写大于 0 且不超过 1000 的 kg 数值");
    if (note.length() > 10000) throw new IllegalArgumentException("备注最多 10000 字");
    Record target = id == null ? weightOn(catId, date) : record(id);
    if (id != null && (target == null || !Care.WEIGHT.equals(target.type)))
      throw new IllegalArgumentException("体重记录已不存在");
    Record duplicate = weightOn(catId, date);
    if (duplicate != null && duplicate != target)
      throw new IllegalArgumentException("这只宠物当天已有体重记录，请编辑当天记录");
    String oldCat = target == null ? null : target.catId;
    if (target == null) {
      target = new Record(catId, Care.WEIGHT, date, "", note);
      records.add(0, target);
    }
    target.catId = catId;
    target.date = date;
    target.type = Care.WEIGHT;
    target.title = Care.WEIGHT;
    target.weightKg = kg;
    target.note = note;
    target.medicine = "";
    target.dose = "";
    target.planId = "";
    updateLatestWeight(catId);
    if (oldCat != null && !oldCat.equals(catId)) updateLatestWeight(oldCat);
    save();
    return target;
  }

  void refreshRecordedWeights() {
    java.util.Set<String> pets = new java.util.HashSet<>();
    for (Record record : records) if (Care.WEIGHT.equals(record.type)) pets.add(record.catId);
    for (String pet : pets) updateLatestWeight(pet);
  }

  private void updateLatestWeight(String catId) {
    Cat pet = cat(catId);
    if (pet == null) return;
    Record latest = null;
    for (Record r : records)
      if (Care.WEIGHT.equals(r.type)
          && r.catId.equals(catId)
          && (latest == null || r.date.isAfter(latest.date))) latest = r;
    pet.weight = latest == null ? 0 : latest.weightKg;
  }

  static String id() {
    return UUID.randomUUID().toString();
  }

  public static class Cat {
    public String avatar;
    public LocalDate birthday;
    public boolean birthdayKnown;
    public String breed;
    public String id;
    public String name;
    public boolean neutered;
    public String note;
    public String photo;
    public String sex;
    public String species;
    public double weight;

    public Cat(String n, LocalDate b, String s) {
      this.id = Store.id();
      this.avatar = Avatars.DEFAULT;
      this.photo = "";
      this.species = "猫";
      this.breed = "";
      this.note = "";
      this.weight = 0.0d;
      this.neutered = false;
      this.birthdayKnown = true;
      this.sex = "未设置";
      this.name = n;
      this.birthday = b;
      this.sex = s;
    }

    Cat(JSONObject o) throws JSONException {
      this.id = Store.id();
      this.avatar = Avatars.DEFAULT;
      this.photo = "";
      this.species = "猫";
      this.breed = "";
      this.note = "";
      this.weight = 0.0d;
      this.neutered = false;
      this.birthdayKnown = true;
      this.sex = "未设置";
      this.id = o.getString("id");
      this.name = o.getString("name");
      this.birthday = LocalDate.parse(o.getString("birthday"));
      this.sex = o.optString("sex", "未设置");
      this.avatar = o.optString("avatar", Avatars.DEFAULT);
      this.photo = o.optString("photo", "");
      this.species = o.optString("species", "猫");
      this.breed = o.optString("breed", "");
      this.note = o.optString("note", "");
      this.weight = o.optDouble("weight", 0.0d);
      this.neutered = o.optBoolean("neutered", false);
      this.birthdayKnown = o.optBoolean("birthdayKnown", true);
    }

    JSONObject json() throws JSONException {
      return new JSONObject()
          .put("id", this.id)
          .put("name", this.name)
          .put("birthday", this.birthday)
          .put("sex", this.sex)
          .put("avatar", this.avatar)
          .put("photo", this.photo)
          .put("species", this.species)
          .put("breed", this.breed)
          .put("weight", this.weight)
          .put("neutered", this.neutered)
          .put("birthdayKnown", this.birthdayKnown)
          .put("note", this.note);
    }
  }

  public static class Plan {
    public boolean active;
    public String catId;
    public LocalDate cycleStart;
    public int days;
    public String dose;
    public LocalDate due;
    public String id;
    public int interval;
    public long lastSent;
    public int lead;
    public String note;
    public long snooze;
    public String title;
    public String type;
    public String unit;

    public Plan(String c, String t, LocalDate d, int interval, int advance) {
      this.id = Store.id();
      this.lastSent = 0L;
      this.snooze = 0L;
      this.title = "";
      this.unit = "天";
      this.dose = "";
      this.note = "";
      this.interval = 0;
      this.active = true;
      this.catId = c;
      this.type = t;
      this.due = d;
      this.days = interval;
      this.lead = advance;
    }

    Plan(JSONObject o) throws JSONException {
      this.id = Store.id();
      this.lastSent = 0L;
      this.snooze = 0L;
      this.title = "";
      this.unit = "天";
      this.dose = "";
      this.note = "";
      this.interval = 0;
      this.active = true;
      this.id = o.getString("id");
      this.catId = o.getString("catId");
      this.type = o.getString("type");
      this.due = LocalDate.parse(o.getString("due"));
      this.days = o.getInt("days");
      this.lead = o.getInt("lead");
      this.lastSent = o.optLong("lastSent");
      this.snooze = o.optLong("snooze");
      this.title = o.optString("title", "");
      this.unit = o.optString("unit", "天");
      this.dose = o.optString("dose", "");
      this.note = o.optString("note", "");
      this.interval = o.optInt("interval", 0);
      this.active = o.optBoolean("active", true);
      String origin = o.optString("cycleStart", "");
      this.cycleStart = origin.isEmpty() ? null : LocalDate.parse(origin);
    }

    JSONObject json() throws JSONException {
      return new JSONObject()
          .put("id", this.id)
          .put("catId", this.catId)
          .put("type", this.type)
          .put("due", this.due)
          .put("cycleStart", this.cycleStart == null ? "" : this.cycleStart.toString())
          .put("days", this.days)
          .put("lead", this.lead)
          .put("lastSent", this.lastSent)
          .put("snooze", this.snooze)
          .put("title", this.title)
          .put("unit", this.unit)
          .put("interval", this.interval)
          .put("dose", this.dose)
          .put("note", this.note)
          .put("active", this.active);
    }
  }

  public static class Record {
    public String catId;
    public LocalDate date;
    public double weightKg = 0;
    public String dose;
    public String id;
    public String medicine;
    public String note;
    public String planId;
    public String title;
    public String type;

    public Record(String c, String t, LocalDate d, String m, String n) {
      this.id = Store.id();
      this.title = "";
      this.dose = "";
      this.planId = "";
      this.catId = c;
      this.type = t;
      this.date = d;
      this.medicine = m;
      this.note = n;
    }

    Record(JSONObject o) throws JSONException {
      this.id = Store.id();
      this.title = "";
      this.dose = "";
      this.planId = "";
      this.id = o.getString("id");
      this.catId = o.getString("catId");
      this.type = o.getString("type");
      this.date = LocalDate.parse(o.getString("date"));
      this.weightKg = o.optDouble("weightKg", 0);
      this.medicine = o.optString("medicine");
      this.note = o.optString("note");
      this.title = o.optString("title", "");
      this.dose = o.optString("dose", "");
      this.planId = o.optString("planId", "");
    }

    JSONObject json() throws JSONException {
      return new JSONObject()
          .put("id", this.id)
          .put("catId", this.catId)
          .put("type", this.type)
          .put("date", this.date)
          .put("medicine", this.medicine)
          .put("note", this.note)
          .put("title", this.title)
          .put("dose", this.dose)
          .put("planId", this.planId)
          .put("weightKg", this.weightKg);
    }
  }
}
