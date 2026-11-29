package com.miaoshou.app;

import static org.junit.Assert.*;

import android.content.Context;
import java.time.LocalDate;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class WeightRecordTest {
  Context c;
  Store s;
  String pet, dog;

  @Before
  public void setup() {
    c = RuntimeEnvironment.getApplication();
    s = TestData.sample(c);
    pet = s.cats.get(0).id;
    dog = s.cats.get(1).id;
  }

  @Test
  public void savingWeightPersistsAndUpdatesProfileWithoutAdvancingCare() {
    LocalDate due = s.plans.get(0).due;
    s.plans.get(0).lastSent = 123;
    s.plans.get(0).snooze = 456;
    Store.Record r = s.recordWeight(null, pet, LocalDate.now(), 4.25, "饭前");
    Store restored = new Store(c);
    assertEquals(Care.WEIGHT, restored.record(r.id).type);
    assertEquals(4.25, restored.record(r.id).weightKg, 0);
    assertEquals(4.25, restored.cat(pet).weight, 0);
    assertEquals(due, restored.plans.get(0).due);
    assertEquals(123, restored.plans.get(0).lastSent);
    assertEquals(456, restored.plans.get(0).snooze);
    assertEquals("", restored.record(r.id).planId);
  }

  @Test
  public void samePetAndDayUpdatesOneRecordRatherThanDuplicating() {
    Store.Record first = s.recordWeight(null, pet, LocalDate.now(), 4.1, "早");
    Store.Record second = s.recordWeight(null, pet, LocalDate.now(), 4.2, "复测");
    assertEquals(first.id, second.id);
    assertEquals(3, s.records.size());
    assertEquals(4.2, new Store(c).cat(pet).weight, 0);
    assertEquals("复测", new Store(c).record(first.id).note);
  }

  @Test
  public void differentPetsCanBothWeighOnSameDay() {
    s.recordWeight(null, pet, LocalDate.now(), 4.2, "");
    s.recordWeight(null, dog, LocalDate.now(), 8.6, "");
    assertEquals(2, RecordCalendar.weightsOn(s, LocalDate.now(), null).size());
    assertEquals(4.2, s.cat(pet).weight, 0);
    assertEquals(8.6, s.cat(dog).weight, 0);
  }

  @Test
  public void backdatedAndOlderEditsDoNotReplaceNewerProfileWeight() {
    Store.Record older = s.recordWeight(null, pet, LocalDate.now().minusDays(5), 4.1, "");
    s.recordWeight(null, pet, LocalDate.now(), 4.3, "");
    s.recordWeight(older.id, pet, older.date, 4.15, "修正");
    assertEquals(4.3, new Store(c).cat(pet).weight, 0);
  }

  @Test
  public void editingLatestAndDeletingItFallsBackToPreviousDate() {
    s.recordWeight(null, pet, LocalDate.now().minusDays(1), 4.1, "");
    Store.Record latest = s.recordWeight(null, pet, LocalDate.now(), 4.3, "");
    s.recordWeight(latest.id, pet, latest.date, 4.4, "");
    assertEquals(4.4, s.cat(pet).weight, 0);
    s.deleteRecord(latest.id);
    assertEquals(4.1, new Store(c).cat(pet).weight, 0);
  }

  @Test
  public void movingWeightToAnotherPetUpdatesBothProfiles() {
    Store.Record r = s.recordWeight(null, pet, LocalDate.now(), 4.3, "");
    s.recordWeight(r.id, dog, r.date, 8.4, "");
    assertEquals(0, new Store(c).cat(pet).weight, 0);
    assertEquals(8.4, new Store(c).cat(dog).weight, 0);
  }

  @Test
  public void duplicateTargetOnEditIsRejectedWithoutWriting() {
    Store.Record older = s.recordWeight(null, pet, LocalDate.now().minusDays(1), 4.1, "");
    s.recordWeight(null, pet, LocalDate.now(), 4.3, "");
    String before = prefs();
    assertThrows(
        IllegalArgumentException.class,
        () -> s.recordWeight(older.id, pet, LocalDate.now(), 4.4, ""));
    assertEquals(before, prefs());
  }

  @Test
  public void invalidWeightsAreRejectedWithoutWriting() {
    for (double value : new double[] {0, -1, 1000.01, Double.NaN, Double.POSITIVE_INFINITY}) {
      String before = prefs();
      assertThrows(
          IllegalArgumentException.class,
          () -> s.recordWeight(null, pet, LocalDate.now(), value, ""));
      assertEquals(before, prefs());
    }
  }

  @Test
  public void invalidDatesAndPetsAreRejected() {
    String before = prefs();
    assertThrows(
        IllegalArgumentException.class,
        () -> s.recordWeight(null, pet, LocalDate.now().plusDays(1), 4, ""));
    assertThrows(
        IllegalArgumentException.class,
        () -> s.recordWeight(null, pet, LocalDate.of(1899, 1, 1), 4, ""));
    assertThrows(
        IllegalArgumentException.class,
        () -> s.recordWeight(null, "missing", LocalDate.now(), 4, ""));
    assertEquals(before, prefs());
  }

  @Test
  public void deletingLastWeightMakesProfileUnknownAndDoesNotChangePlan() {
    LocalDate due = s.plans.get(0).due;
    Store.Record r = s.recordWeight(null, pet, LocalDate.now(), 4.2, "");
    s.deleteRecord(r.id);
    assertEquals(0, new Store(c).cat(pet).weight, 0);
    assertEquals(due, new Store(c).plans.get(0).due);
  }

  @Test
  public void smallAnimalMeasurementsRetainSubKilogramPrecision() {
    Store.Record r = s.recordWeight(null, pet, LocalDate.now(), .025, "");
    assertEquals("0.025", Care.kilograms(new Store(c).record(r.id).weightKg));
    assertEquals("10", Care.kilograms(10));
  }

  @Test
  public void genericCareEditorCannotAccidentallyTurnWeightIntoMedication() {
    Store.Record r = s.recordWeight(null, pet, LocalDate.now(), 4.2, "");
    assertThrows(
        IllegalArgumentException.class, () -> s.editRecord(r.id, pet, "用药", r.date, "", "", false));
  }

  String prefs() {
    return c.getSharedPreferences("care", 0).getString("data", "");
  }
}
