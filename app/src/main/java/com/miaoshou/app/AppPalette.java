package com.miaoshou.app;

import android.graphics.Color;

public final class AppPalette {
  public final int background;
  public final int border;
  public final String id;
  public final String name;
  public final int pale;
  public final int primary;
  public final int style;
  public static final String DEFAULT = "coral";
  public static final AppPalette[] ALL = {
    new AppPalette(DEFAULT, "珊瑚橙", -33185, -329999, -4633, R.style.Theme_Coral),
    new AppPalette("rose", "樱花粉", -3913879, -199177, -268050, R.style.Theme_Rose),
    new AppPalette("orange", "活力橙", -4629478, -198671, -267043, R.style.Theme_Orange),
    new AppPalette("amber", "暖阳黄", -7050478, -197904, -594225, R.style.Theme_Amber),
    new AppPalette("green", "森林绿", -14125490, -788237, -2035483, R.style.Theme_Green),
    new AppPalette("teal", "薄荷青", -15172231, -919305, -2232083, R.style.Theme_Teal),
    new AppPalette("blue", "晴空蓝", -14127691, -788484, -1905158, R.style.Theme_Blue),
    new AppPalette("indigo", "靛青蓝", -11249488, -657924, -1447430, R.style.Theme_Indigo),
    new AppPalette("purple", "薰衣紫", -8236370, -461573, -989704, R.style.Theme_Purple),
    new AppPalette("slate", "石墨灰", -11179394, -723208, -1709072, R.style.Theme_Slate)
  };

  private AppPalette(String id, String name, int primary, int background, int pale, int style) {
    this.id = id;
    this.name = name;
    this.primary = primary;
    this.background = background;
    this.pale = pale;
    this.border = blend(-1, primary, 0.13f);
    this.style = style;
  }

  public static AppPalette of(String id) {
    for (AppPalette palette : ALL) {
      if (palette.id.equals(id)) {
        return palette;
      }
    }
    return ALL[0];
  }

  public static boolean valid(String id) {
    for (AppPalette palette : ALL) {
      if (palette.id.equals(id)) {
        return true;
      }
    }
    return false;
  }

  private static int blend(int base, int color, float amount) {
    return Color.rgb(
        Math.round((Color.red(base) * (1.0f - amount)) + (Color.red(color) * amount)),
        Math.round((Color.green(base) * (1.0f - amount)) + (Color.green(color) * amount)),
        Math.round((Color.blue(base) * (1.0f - amount)) + (Color.blue(color) * amount)));
  }
}
