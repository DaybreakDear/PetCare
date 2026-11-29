package com.miaoshou.app;

import android.graphics.Color;
import java.time.LocalDate;
import java.util.Arrays;

/** Calendar periods and stable care categories, shared by plans, records and backups. */
public final class Care {
  private Care() {}

  public static final String WEIGHT = "体重";
  public static final String[] SPECIES = {"猫", "狗", "兔子", "仓鼠", "鸟", "其他"};
  public static final String[] TYPES = {"体内驱虫", "体外驱虫", "疫苗", "用药", "体检", "洗护", "其他", "内外同驱"};
  public static final String[] RECORD_TYPES = {
    "体内驱虫", "体外驱虫", "疫苗", "用药", "体检", "洗护", "其他", "内外同驱", WEIGHT
  };
  public static final String[] UNITS = {"天", "周", "个月", "年"};
  public static final int[] COLORS = {
    0xff7C6BF0, 0xff3FA9F5, 0xff2FB98A, 0xffFF8A3D, 0xffE8567F, 0xff00B3B0, 0xff8A8078, 0xff9D74D3
  };

  public static int index(String[] items, String value) {
    for (int i = 0; i < items.length; i++) if (items[i].equals(value)) return i;
    return 0;
  }

  public static boolean species(String value) {
    return Arrays.asList(SPECIES).contains(value);
  }

  public static boolean type(String value) {
    return Arrays.asList(TYPES).contains(value);
  }

  public static boolean recordType(String value) {
    return WEIGHT.equals(value) || type(value);
  }

  public static int color(String type) {
    return WEIGHT.equals(type) ? 0xff008E86 : COLORS[index(TYPES, type)];
  }

  public static String shortLabel(String type) {
    return WEIGHT.equals(type)
        ? WEIGHT
        : new String[] {"内驱", "外驱", "疫苗", "用药", "体检", "洗护", "其他", "同驱"}[index(TYPES, type)];
  }

  public static String letter(String type) {
    return WEIGHT.equals(type)
        ? "重"
        : new String[] {"内", "外", "疫", "药", "体", "护", "其", "同"}[index(TYPES, type)];
  }

  public static int tint(String type) {
    int c = color(type);
    return Color.rgb(
        (int) (255 * .86 + Color.red(c) * .14),
        (int) (255 * .86 + Color.green(c) * .14),
        (int) (255 * .86 + Color.blue(c) * .14));
  }

  public static String kilograms(double value) {
    return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
  }

  public static int value(Store.Plan p) {
    return p.interval > 0 ? p.interval : p.days;
  }

  public static String title(Store.Plan p) {
    return p.title.trim().isEmpty() ? p.type : p.title;
  }

  public static String title(Store.Record r) {
    return WEIGHT.equals(r.type)
        ? "体重 · " + kilograms(r.weightKg) + " kg"
        : r.title.trim().isEmpty() ? r.type : r.title;
  }

  public static String period(Store.Plan p) {
    return "每 " + value(p) + " " + p.unit;
  }

  public static LocalDate nextDue(Store.Plan p, LocalDate completed) {
    return add(completed, value(p), p.unit);
  }

  public static LocalDate add(LocalDate date, int amount, String unit) {
    return shift(date, amount, unit, false);
  }

  public static LocalDate subtract(LocalDate date, int amount, String unit) {
    return shift(date, amount, unit, true);
  }

  private static LocalDate shift(LocalDate date, int amount, String unit, boolean backwards) {
    if (amount < 1 || amount > 3650) throw new IllegalArgumentException("周期请填写 1–3650");
    int n = backwards ? -amount : amount;
    switch (unit) {
      case "天":
        return date.plusDays(n);
      case "周":
        return date.plusWeeks(n);
      case "个月":
        return date.plusMonths(n);
      case "年":
        return date.plusYears(n);
      default:
        throw new IllegalArgumentException("请选择有效的周期单位");
    }
  }

  public static String sex(String sex) {
    return "妹妹".equals(sex) ? "母" : "弟弟".equals(sex) ? "公" : "未知";
  }

  public static String speciesFromReference(String type) {
    switch (type) {
      case "CAT":
        return "猫";
      case "DOG":
        return "狗";
      case "RABBIT":
        return "兔子";
      case "HAMSTER":
        return "仓鼠";
      case "BIRD":
        return "鸟";
      default:
        return "其他";
    }
  }

  public static String typeFromReference(String type) {
    switch (type) {
      case "DEWORM_INTERNAL":
        return "体内驱虫";
      case "DEWORM_EXTERNAL":
        return "体外驱虫";
      case "VACCINE":
        return "疫苗";
      case "MEDICATION":
        return "用药";
      case "CHECKUP":
        return "体检";
      case "GROOMING":
        return "洗护";
      default:
        return "其他";
    }
  }
}
