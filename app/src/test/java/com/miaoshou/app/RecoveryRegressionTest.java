package com.miaoshou.app;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.content.*;
import android.graphics.drawable.ColorDrawable;
import java.nio.charset.StandardCharsets;
import java.time.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class RecoveryRegressionTest {
  Context c;
  Store s;

  @Before
  public void setup() {
    c = RuntimeEnvironment.getApplication();
    s = TestData.sample(c);
    Reminders.channel(c);
  }

  JSONObject document() throws Exception {
    return new JSONObject(new String(Backup.export(s), StandardCharsets.UTF_8));
  }

  @Test
  public void oldVersionTwoBackupRetainsPhotosSettingsDatesAndAllFields() throws Exception {
    s.theme = "blue";
    s.defaultLead = 7;
    s.cats.get(0).weight = 4.2;
    JSONObject doc = document().put("version", 2);
    JSONObject data = doc.getJSONObject("data");
    for (int i = 0; i < data.getJSONArray("records").length(); i++)
      data.getJSONArray("records").getJSONObject(i).remove("weightKg");
    Store loaded = Backup.parse(c, doc.toString().getBytes(StandardCharsets.UTF_8));
    assertEquals("blue", loaded.theme);
    assertEquals(7, loaded.defaultLead);
    assertEquals(4.2, loaded.cats.get(0).weight, 0);
    assertEquals(s.plans.get(0).due, loaded.plans.get(0).due);
    assertEquals("半片", loaded.plans.get(0).dose);
    assertEquals("orange", loaded.cats.get(0).avatar);
    assertEquals(0, RecordCalendar.weightsOn(loaded, LocalDate.now(), null).size());
  }

  @Test
  public void oldestBackupDefaultsDoNotRecalculateAnyDate() throws Exception {
    JSONObject doc = document().put("version", 1), data = doc.getJSONObject("data");
    data.remove("theme");
    data.remove("defaultLead");
    JSONObject pet = data.getJSONArray("cats").getJSONObject(0);
    pet.remove("avatar");
    pet.remove("species");
    JSONObject plan = data.getJSONArray("plans").getJSONObject(0);
    plan.remove("unit");
    plan.remove("interval");
    plan.remove("cycleStart");
    Store loaded = Backup.parse(c, doc.toString().getBytes(StandardCharsets.UTF_8));
    assertEquals("coral", loaded.theme);
    assertEquals(3, loaded.defaultLead);
    assertEquals("猫", loaded.cats.get(0).species);
    assertEquals("天", loaded.plans.get(0).unit);
    assertEquals(s.plans.get(0).due, loaded.plans.get(0).due);
  }

  @Test
  public void versionThreeRoundTripsWeightAndCycleStart() throws Exception {
    Store.Plan plan = s.plans.get(0);
    plan.cycleStart = LocalDate.now().minusDays(25);
    s.theme = "green";
    Store.Record r = s.recordWeight(null, s.cats.get(0).id, LocalDate.now(), 4.25, "称重");
    assertEquals(3, document().getInt("version"));
    Store loaded = Backup.parse(c, Backup.export(s));
    assertEquals(4.25, loaded.record(r.id).weightKg, 0);
    assertEquals(plan.cycleStart, loaded.plan(plan.id).cycleStart);
    assertEquals("green", loaded.theme);
  }

  @Test
  public void mergeAddsIndependentPlansAndRetainsLocalDuplicateWeight() throws Exception {
    Store.Record local = s.recordWeight(null, s.cats.get(0).id, LocalDate.now(), 4.2, "");
    Store incoming = new Store(c, s.json());
    incoming.records.removeIf(r -> Care.WEIGHT.equals(r.type));
    Store.Record other = new Store.Record(s.cats.get(0).id, Care.WEIGHT, LocalDate.now(), "", "");
    other.weightKg = 4.9;
    incoming.records.add(other);
    Store.Cat cat = new Store.Cat("新伙伴", LocalDate.now().minusYears(1), "未设置");
    incoming.cats.add(cat);
    incoming.plans.add(new Store.Plan(cat.id, "疫苗", LocalDate.now().plusDays(10), 365, 7));
    Store result = Backup.combine(c, s, incoming, false);
    assertEquals(2, result.plans.size());
    assertEquals(4.2, result.record(local.id).weightKg, 0);
    assertEquals(1, RecordCalendar.weightsOn(result, LocalDate.now(), s.cats.get(0).id).size());
  }

  @Test
  public void invalidWeightBackupNeverWritesCurrentData() throws Exception {
    Store.Record r = s.recordWeight(null, s.cats.get(0).id, LocalDate.now(), 4.2, "");
    JSONObject doc = document();
    doc.getJSONObject("data").getJSONArray("records").getJSONObject(0).put("weightKg", 1001);
    String before = c.getSharedPreferences("care", 0).getString("data", "");
    assertThrows(
        java.io.IOException.class,
        () -> Backup.parse(c, doc.toString().getBytes(StandardCharsets.UTF_8)));
    assertEquals(before, c.getSharedPreferences("care", 0).getString("data", ""));
    assertEquals(4.2, new Store(c).record(r.id).weightKg, 0);
  }

  @Test
  public void duplicateWeightsAndWeightPlansAreRejectedOnImport() throws Exception {
    s.recordWeight(null, s.cats.get(0).id, LocalDate.now(), 4.2, "");
    JSONObject doc = document();
    JSONArray records = doc.getJSONObject("data").getJSONArray("records");
    records.put(new JSONObject(records.getJSONObject(0).toString()).put("id", "other"));
    assertThrows(
        java.io.IOException.class,
        () -> Backup.parse(c, doc.toString().getBytes(StandardCharsets.UTF_8)));
    JSONObject planDoc = document();
    planDoc.getJSONObject("data").getJSONArray("plans").getJSONObject(0).put("type", Care.WEIGHT);
    assertThrows(
        java.io.IOException.class,
        () -> Backup.parse(c, planDoc.toString().getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  public void recoveredPeriodEditorReschedulesCountdownAndOldAlarm() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      Store.Plan plan = a.store.plans.get(0);
      a.planDialog(plan, null);
      AlertDialog editor = ShadowAlertDialog.getLatestAlertDialog();
      TestData.field(editor, "重复周期").setText("90");
      TestData.click(editor, -1);
      assertFalse(editor.isShowing());
      assertEquals(LocalDate.now().plusDays(65), new Store(c).plans.get(0).due);
      assertEquals(65, a.days(a.store.plans.get(0)));
      assertEquals(1, shadowOf(c.getSystemService(AlarmManager.class)).getScheduledAlarms().size());
    }
  }

  @Test
  public void calendarPeriodsPreserveMonthEndAndLeapYears() {
    assertEquals(LocalDate.of(2024, 2, 29), Care.add(LocalDate.of(2024, 1, 31), 1, "个月"));
    assertEquals(LocalDate.of(2025, 2, 28), Care.add(LocalDate.of(2024, 2, 29), 1, "年"));
    assertThrows(IllegalArgumentException.class, () -> Care.add(LocalDate.now(), 1, "bad"));
  }

  @Test
  public void careRecordEditAndDeleteDoNotSilentlyAdvancePlan() {
    Store.Record record = s.records.get(0);
    LocalDate due = s.plans.get(0).due;
    s.editRecord(record.id, record.catId, record.type, record.date.minusDays(1), "更正", "", false);
    assertEquals(due, new Store(c).plans.get(0).due);
    s.deleteRecord(record.id);
    assertEquals(due, new Store(c).plans.get(0).due);
  }

  @Test
  public void recoveredManualRecordFormChoosesSelectedPetAndSaves() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.tab = 2;
      a.recordPetFilter = s.cats.get(1).id;
      a.recordDay = LocalDate.now().minusDays(1);
      a.manualRecord(null);
      AlertDialog editor = ShadowAlertDialog.getLatestAlertDialog();
      TestData.field(editor, "药品 / 产品（可选）").setText("产品");
      TestData.click(editor, -1);
      assertFalse(editor.isShowing());
      Store saved = new Store(c);
      assertEquals(3, saved.records.size());
      assertEquals(s.cats.get(1).id, saved.records.get(0).catId);
      assertEquals(LocalDate.now().minusDays(1), saved.records.get(0).date);
    }
  }

  @Test
  public void recoveredThemeSelectionStillPersistsAndAllMainTabsOpen() {
    assertEquals(10, AppPalette.ALL.length);
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      for (int i = 0; i < 4; i++) {
        a.tab = i;
        a.render();
        assertNotNull(a.root);
      }
      assertNotNull(TestData.text(a.root, "版本 " + BuildConfig.VERSION_NAME));
      a.themeDialog();
      AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
      dialog.getWindow().getDecorView().findViewWithTag("theme:blue").performClick();
      assertEquals("blue", new Store(c).theme);
      assertEquals(
          AppPalette.of("blue").background, ((ColorDrawable) a.root.getBackground()).getColor());
    }
  }

  @Test
  public void staleAlarmAfterPeriodExtensionCannotSendEarlyNotification() {
    Store.Plan plan = s.plans.get(0);
    plan.due = LocalDate.now().plusDays(60);
    s.save();
    new ReminderReceiver().onReceive(c, new Intent("remind").putExtra("plan", plan.id));
    assertTrue(
        shadowOf(c.getSystemService(NotificationManager.class)).getAllNotifications().isEmpty());
  }
}
