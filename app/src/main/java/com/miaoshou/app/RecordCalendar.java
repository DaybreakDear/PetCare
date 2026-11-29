package com.miaoshou.app;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Shared calendar selection rules; weight remains visible across activity filters. */
public final class RecordCalendar {
  private RecordCalendar() {}

  public static List<LocalDate> cells(YearMonth month) {
    LocalDate first = month.atDay(1);
    int offset = first.getDayOfWeek().getValue() - 1;
    int count = ((offset + month.lengthOfMonth() + 6) / 7) * 7;
    List<LocalDate> cells = new ArrayList<>();
    for (int i = 0; i < count; i++) cells.add(first.minusDays(offset).plusDays(i));
    return cells;
  }

  public static boolean matches(Store.Record record, String pet, String type) {
    return (pet == null || pet.equals(record.catId))
        && ("全部".equals(type) || type.equals(record.type));
  }

  public static List<Store.Record> careOn(Store store, LocalDate day, String pet, String type) {
    List<Store.Record> records = new ArrayList<>();
    for (Store.Record r : store.records)
      if (!Care.WEIGHT.equals(r.type) && r.date.equals(day) && matches(r, pet, type))
        records.add(r);
    return records;
  }

  public static List<Store.Record> weightsOn(Store store, LocalDate day, String pet) {
    List<Store.Record> records = new ArrayList<>();
    for (Store.Record r : store.records)
      if (Care.WEIGHT.equals(r.type) && r.date.equals(day) && (pet == null || pet.equals(r.catId)))
        records.add(r);
    return records;
  }

  public static String careLabel(List<Store.Record> records) {
    Set<String> types = new LinkedHashSet<>();
    for (Store.Record r : records) types.add(Care.letter(r.type));
    List<String> labels = new ArrayList<>(types);
    if (labels.isEmpty()) return "";
    return labels.get(0)
        + (labels.size() > 1 ? "·" + labels.get(1) : "")
        + (labels.size() > 2 ? "+" : "");
  }
}
