package com.miaoshou.app;

import static org.junit.Assert.*;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.TextView;
import java.time.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class CalendarTest {
  Context c;
  Store s;

  @Before
  public void setup() {
    c = RuntimeEnvironment.getApplication();
    s = TestData.sample(c);
    s.recordWeight(null, s.cats.get(0).id, LocalDate.now().minusDays(4), 4.2, "");
  }

  @Test
  public void calendarAlignsMondayAndHandlesSixWeeksAndLeapFebruary() {
    List<LocalDate> november = RecordCalendar.cells(YearMonth.of(2026, 11));
    assertEquals(42, november.size());
    assertEquals(LocalDate.of(2026, 10, 26), november.get(0));
    assertEquals(LocalDate.of(2026, 12, 6), november.get(41));
    List<LocalDate> leap = RecordCalendar.cells(YearMonth.of(2024, 2));
    assertTrue(leap.contains(LocalDate.of(2024, 2, 29)));
    assertEquals(35, leap.size());
    assertEquals(28, RecordCalendar.cells(YearMonth.of(2021, 2)).size());
  }

  @Test
  public void careAnnotationsRespectPetAndActivityWhileWeightStaysFixed() {
    LocalDate day = LocalDate.now().minusDays(4);
    String pet = s.cats.get(0).id;
    assertEquals(2, RecordCalendar.careOn(s, day, null, "全部").size());
    assertEquals(1, RecordCalendar.careOn(s, day, pet, "体内驱虫").size());
    assertTrue(RecordCalendar.careOn(s, day, pet, "疫苗").isEmpty());
    assertEquals(1, RecordCalendar.weightsOn(s, day, pet).size());
    assertTrue(RecordCalendar.weightsOn(s, day, s.cats.get(1).id).isEmpty());
  }

  @Test
  public void careLabelsDeduplicateAndSummarizeOverflow() {
    List<Store.Record> records = new ArrayList<>();
    String pet = s.cats.get(0).id;
    for (String type : new String[] {"体内驱虫", "体内驱虫", "疫苗", "体检"})
      records.add(new Store.Record(pet, type, LocalDate.now(), "", ""));
    assertEquals("内·疫+", RecordCalendar.careLabel(records));
  }

  @Test
  public void selectingDayFiltersListAndViewAllRestoresIt() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.tab = 2;
      a.render();
      LocalDate selected = LocalDate.now().minusDays(4);
      assertNotNull(a.root.findViewWithTag("record-calendar"));
      a.root.findViewWithTag("calendar:day:" + selected).performClick();
      assertEquals(selected, a.recordDay);
      assertNotNull(a.root.findViewWithTag("record:" + s.records.get(1).id));
      TestData.text(a.root, "查看全部").performClick();
      assertNull(a.recordDay);
    }
  }

  @Test
  public void calendarPetAndTypeSelectionLeavesDailyWeightVisible() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.tab = 2;
      a.recordPetFilter = s.cats.get(0).id;
      a.recordTypeFilter = "疫苗";
      a.render();
      TextView label = a.root.findViewWithTag("calendar:weight:" + LocalDate.now().minusDays(4));
      assertEquals("4.2kg", label.getText().toString());
      TextView care = a.root.findViewWithTag("calendar:care:" + LocalDate.now().minusDays(4));
      assertTrue(care.getText().toString().trim().isEmpty());
    }
  }

  @Test
  public void changingMonthResetsDayAndSurvivesActivityRecreation() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.tab = 2;
      a.recordDay = LocalDate.now();
      a.recordPetFilter = s.cats.get(1).id;
      a.recordTypeFilter = Care.WEIGHT;
      a.render();
      a.root.findViewWithTag("calendar:action:上个月").performClick();
      YearMonth month = YearMonth.now().minusMonths(1);
      assertEquals(month, a.recordMonth);
      assertNull(a.recordDay);
      controller.recreate();
      a = controller.get();
      assertEquals(month, a.recordMonth);
      assertEquals(s.cats.get(1).id, a.recordPetFilter);
      assertEquals(Care.WEIGHT, a.recordTypeFilter);
    }
  }

  @Test
  public void futureDayDoesNotAllowWeightRecording() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.tab = 2;
      a.recordDay = LocalDate.now().plusDays(1);
      a.recordMonth = YearMonth.from(a.recordDay);
      a.render();
      assertFalse(a.root.findViewWithTag("weight:add").isEnabled());
    }
  }

  @Test
  public void weightFormSavesSelectedPetAndDateAndCanCancel() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.tab = 2;
      a.recordPetFilter = s.cats.get(1).id;
      a.recordDay = LocalDate.now();
      a.render();
      a.root.findViewWithTag("weight:add").performClick();
      AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
      TestData.field(d, "体重（kg）").setText("8.5");
      TestData.click(d, AlertDialog.BUTTON_POSITIVE);
      assertFalse(d.isShowing());
      assertEquals(8.5, new Store(c).weightOn(s.cats.get(1).id, LocalDate.now()).weightKg, 0);
      a.weightDialog(null, LocalDate.now().minusDays(1));
      d = ShadowAlertDialog.getLatestAlertDialog();
      TestData.field(d, "体重（kg）").setText("8.4");
      TestData.click(d, AlertDialog.BUTTON_NEGATIVE);
      assertNull(new Store(c).weightOn(s.cats.get(1).id, LocalDate.now().minusDays(1)));
    }
  }

  @Test
  public void weightRecordOpensWeightEditorAndDeleteConfirmation() {
    Store.Record record = s.weightOn(s.cats.get(0).id, LocalDate.now().minusDays(4));
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.tab = 2;
      a.render();
      a.root.findViewWithTag("record:" + record.id).performClick();
      AlertDialog detail = ShadowAlertDialog.getLatestAlertDialog();
      assertEquals("编辑体重", detail.getButton(-1).getText().toString());
      TestData.click(detail, -1);
      AlertDialog editor = ShadowAlertDialog.getLatestAlertDialog();
      TestData.field(editor, "体重（kg）").setText("4.3");
      TestData.click(editor, -1);
      assertEquals(4.3, new Store(c).record(record.id).weightKg, 0);
      a.weightDetails(record.id);
      TestData.click(ShadowAlertDialog.getLatestAlertDialog(), AlertDialog.BUTTON_NEUTRAL);
      AlertDialog confirmation = ShadowAlertDialog.getLatestAlertDialog();
      assertNotNull(new Store(c).record(record.id));
      TestData.click(confirmation, AlertDialog.BUTTON_POSITIVE);
      assertNull(new Store(c).record(record.id));
    }
  }
}
