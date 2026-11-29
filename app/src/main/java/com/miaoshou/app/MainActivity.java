package com.miaoshou.app;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.NotificationManager;
import android.app.ProgressDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.SpinnerAdapter;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.chrono.ChronoLocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

public class MainActivity extends Activity {
  static final int EXPORT_BACKUP = 411;
  static final int IMPORT_BACKUP = 412;
  static final int INK = -13949406;
  static final int MUTED = -8621205;
  static final int PHOTO = 410;
  static final int WHITE = -1;
  LinearLayout body;
  AlertDialog catEditor;
  EditorDraft editorDraft;
  String pendingComplete;
  String pendingPhotoUri;
  boolean photoLoading;
  AlertDialog recordDetails;
  AlertDialog recordEditor;
  Bundle restoreEditor;
  LinearLayout root;
  Store store;
  YearMonth recordMonth = YearMonth.now();
  LocalDate recordDay;
  AppPalette palette = AppPalette.of(AppPalette.DEFAULT);
  int BG = this.palette.background;
  int GREEN = this.palette.primary;
  int PALE = this.palette.pale;
  int tab = 0;
  boolean petPage = false;
  boolean backupPage = false;
  String selectedPet = null;
  String planPetFilter = null;
  String recordPetFilter = null;
  String planTypeFilter = "全部";
  String recordTypeFilter = "全部";
  String planState = "全部";
  final ExecutorService fileWork = Executors.newSingleThreadExecutor();
  final List<Dialog> fileDialogs = new ArrayList();
  final SharedPreferences.OnSharedPreferenceChangeListener reminderUpdates =
      new SharedPreferences.OnSharedPreferenceChangeListener() {
        @Override // android.content.SharedPreferences.OnSharedPreferenceChangeListener
        public final void onSharedPreferenceChanged(
            SharedPreferences sharedPreferences, String str) {
          MainActivity.this.handle_new_0(sharedPreferences, str);
        }
      };
  final String[] tabs = {"首页", "计划", "记录", "我的"};

  interface Save {
    boolean run();
  }

  public void handle_new_0(SharedPreferences prefs, String key) {
    if (this.store == null || !"data".equals(key)) {
      return;
    }
    Store saved = new Store(this);
    if (!saved.revision.equals(this.store.revision)) {
      if (this.catEditor != null) {
        this.catEditor.dismiss();
      }
      if (this.recordDetails != null) {
        this.recordDetails.dismiss();
      }
      if (this.recordEditor != null) {
        this.recordEditor.dismiss();
      }
      this.store = saved;
      if (this.root != null) {
        render();
        return;
      }
      return;
    }
    for (Store.Plan p : this.store.plans) {
      Store.Plan latest = saved.plan(p.id);
      if (latest != null) {
        p.lastSent = latest.lastSent;
        p.snooze = latest.snooze;
      }
    }
  }

  @Override // android.app.Activity
  public void onCreate(Bundle b) {
    this.store = new Store(this);
    applyPalette();
    super.onCreate(b);
    if (b != null) {
      this.tab = b.getInt("tab", 0);
      try {
        recordMonth = YearMonth.parse(b.getString("recordMonth", YearMonth.now().toString()));
        String savedDay = b.getString("recordDay");
        recordDay = savedDay == null ? null : LocalDate.parse(savedDay);
      } catch (DateTimeException ignored) {
        recordMonth = YearMonth.now();
        recordDay = null;
      }
      recordPetFilter = b.getString("recordPetFilter");
      recordTypeFilter = b.getString("recordTypeFilter", "全部");
      this.petPage = b.getBoolean("petPage");
      this.backupPage = b.getBoolean("backupPage");
      this.selectedPet = b.getString("selectedPet");
      this.restoreEditor = b.getBundle("editor");
      this.pendingPhotoUri = b.getString("pendingPhotoUri");
    }
    Reminders.channel(this);
    getSharedPreferences("care", 0).registerOnSharedPreferenceChangeListener(this.reminderUpdates);
    handleIntent(getIntent());
  }

  @Override // android.app.Activity
  protected void onDestroy() {
    getSharedPreferences("care", 0)
        .unregisterOnSharedPreferenceChangeListener(this.reminderUpdates);
    for (Dialog dialog : this.fileDialogs) {
      dialog.dismiss();
    }
    if (this.catEditor != null) {
      this.catEditor.dismiss();
    }
    if (this.recordDetails != null) {
      this.recordDetails.dismiss();
    }
    if (this.recordEditor != null) {
      this.recordEditor.dismiss();
    }
    this.fileWork.shutdown();
    super.onDestroy();
  }

  @Override // android.app.Activity
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("tab", this.tab);
    b.putString("recordMonth", recordMonth.toString());
    b.putString("recordDay", recordDay == null ? null : recordDay.toString());
    b.putString("recordPetFilter", recordPetFilter);
    b.putString("recordTypeFilter", recordTypeFilter);
    b.putBoolean("petPage", this.petPage);
    b.putBoolean("backupPage", this.backupPage);
    b.putString("selectedPet", this.selectedPet);
    if (this.editorDraft != null && this.catEditor != null && this.catEditor.isShowing()) {
      b.putBundle("editor", this.editorDraft.snapshot());
    }
    b.putString("pendingPhotoUri", this.pendingPhotoUri);
  }

  @Override // android.app.Activity
  protected void onResume() {
    super.onResume();
    if (this.store == null) {
      this.store = new Store(this);
    }
    Reminders.restore(this);
    render();
    if (this.restoreEditor != null) {
      Bundle saved = this.restoreEditor;
      this.restoreEditor = null;
      String id = saved.getString("catId");
      Store.Cat cat = id == null ? null : this.store.cat(id);
      if (id == null || cat != null) {
        catDialog(cat);
        this.editorDraft.name.setText(saved.getString("name", ""));
        this.editorDraft.birth[0] = LocalDate.parse(saved.getString("birth"));
        this.editorDraft.birthView.setText(this.editorDraft.birth[0].toString());
        this.editorDraft.sex.setSelection(saved.getInt("sex"));
        this.editorDraft.species.setSelection(saved.getInt("species"));
        this.editorDraft.breed.setText(saved.getString("breed", ""));
        this.editorDraft.weight.setText(saved.getString("weight", ""));
        this.editorDraft.note.setText(saved.getString("petNote", ""));
        this.editorDraft.neutered.setChecked(saved.getBoolean("neutered"));
        this.editorDraft.birthdayKnown.setChecked(saved.getBoolean("birthdayKnown", true));
        this.editorDraft.avatar = saved.getString("avatar", Avatars.DEFAULT);
        this.editorDraft.photo = saved.getString("photo", "");
        this.editorDraft.portrait();
      }
    }
    if (this.pendingPhotoUri != null && this.editorDraft != null && !this.photoLoading) {
      loadPhoto();
    }
    if (this.pendingComplete != null) {
      Store.Plan p = this.store.plan(this.pendingComplete);
      this.pendingComplete = null;
      if (p != null) {
        completeDialog(p);
      }
    }
  }

  @Override // android.app.Activity
  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    handleIntent(i);
  }

  void handleIntent(Intent i) {
    this.pendingComplete = i.getStringExtra("complete");
    i.removeExtra("complete");
  }

  int dp(float x) {
    return (int) ((getResources().getDisplayMetrics().density * x) + 0.5f);
  }

  GradientDrawable bg(int color, int radius) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(radius));
    return g;
  }

  TextView text(String s, int size, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    if (bold) {
      t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    }
    t.setLineSpacing(dp(3.0f), 1.0f);
    return t;
  }

  void space(LinearLayout l, int h) {
    View v = new View(this);
    l.addView(v, new LinearLayout.LayoutParams(1, dp(h)));
  }

  LinearLayout vertical() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  LinearLayout row() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.HORIZONTAL);
    l.setGravity(16);
    return l;
  }

  void weighted(LinearLayout r, View v) {
    r.addView(v, new LinearLayout.LayoutParams(0, -2, 1.0f));
  }

  TextView button(String s, boolean primary, final Runnable click) {
    TextView b = text(s, 14, primary ? -1 : this.GREEN, true);
    b.setGravity(17);
    b.setPadding(dp(16.0f), dp(14.0f), dp(16.0f), dp(14.0f));
    b.setBackground(bg(primary ? this.GREEN : this.PALE, 16));
    b.setMinHeight(dp(48.0f));
    b.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            click.run();
          }
        });
    return b;
  }

  LinearLayout card(LinearLayout parent, int color) {
    LinearLayout l = vertical();
    l.setPadding(dp(16.0f), dp(16.0f), dp(16.0f), dp(16.0f));
    l.setBackground(color == -1 ? outlined(color, 23) : bg(color, 23));
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.bottomMargin = dp(14.0f);
    parent.addView(l, p);
    return l;
  }

  void title(String s, String detail) {
    this.body.addView(text(s, 28, INK, true));
    space(this.body, 5);
    this.body.addView(text(detail, 14, MUTED, false));
    space(this.body, 24);
  }

  void section(String title, String action, Runnable run) {
    LinearLayout r = row();
    weighted(r, text(title, 19, INK, true));
    if (action != null) {
      r.addView(textAction(action, run));
    }
    this.body.addView(r);
    space(this.body, 12);
  }

  TextView textAction(String label, final Runnable click) {
    TextView action = text(label, 14, this.GREEN, true);
    action.setGravity(17);
    action.setPadding(dp(10.0f), dp(10.0f), 0, dp(10.0f));
    action.setMinHeight(dp(44.0f));
    action.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            click.run();
          }
        });
    return action;
  }

  GradientDrawable outlined(int color, int radius) {
    GradientDrawable drawable = bg(color, radius);
    drawable.setStroke(dp(1.0f), this.palette.border);
    return drawable;
  }

  void gap(LinearLayout row, int width) {
    row.addView(new View(this), new LinearLayout.LayoutParams(dp(width), 1));
  }

  TextView categoryBadge(String type, boolean large) {
    TextView badge =
        text(
            large ? Care.letter(type) : Care.shortLabel(type),
            large ? 20 : 11,
            Care.color(type),
            true);
    badge.setGravity(17);
    badge.setBackground(bg(Care.tint(type), large ? 15 : 10));
    if (large) {
      badge.setLayoutParams(new LinearLayout.LayoutParams(dp(48.0f), dp(48.0f)));
    } else {
      badge.setPadding(dp(9.0f), dp(4.0f), dp(9.0f), dp(4.0f));
    }
    return badge;
  }

  TextView dueBadge(Store.Plan p) {
    boolean urgent = p.active && days(p) <= 0;
    TextView badge = text(p.active ? status(p) : "已暂停", 11, urgent ? -1153718 : MUTED, true);
    badge.setPadding(dp(9.0f), dp(4.0f), dp(9.0f), dp(4.0f));
    badge.setBackground(bg(urgent ? -4633 : -659221, 10));
    badge.setGravity(17);
    return badge;
  }

  void avatar(LinearLayout line, Store.Cat pet, int size) {
    if (pet == null) {
      return;
    }
    line.addView(
        new Avatars.Portrait(this, pet.avatar, pet.photo),
        new LinearLayout.LayoutParams(dp(size), dp(size)));
  }

  TextView limited(String value, int size, int color, boolean bold, int lines) {
    TextView label = text(value, size, color, bold);
    label.setMaxLines(lines);
    label.setEllipsize(TextUtils.TruncateAt.END);
    return label;
  }

  void applyPalette() {
    this.palette = AppPalette.of(this.store == null ? AppPalette.DEFAULT : this.store.theme);
    this.BG = this.palette.background;
    this.GREEN = this.palette.primary;
    this.PALE = this.palette.pale;
    setTheme(this.palette.style);
  }

  void render() {
    applyPalette();
    getWindow().setStatusBarColor(this.BG);
    getWindow().setNavigationBarColor(Build.VERSION.SDK_INT >= 27 ? this.BG : INK);
    this.root = vertical();
    this.root.setBackgroundColor(this.BG);
    this.root.setFitsSystemWindows(true);
    this.root.setOnApplyWindowInsetsListener(
        new View.OnApplyWindowInsetsListener() {
          @Override // android.view.View.OnApplyWindowInsetsListener
          public final WindowInsets onApplyWindowInsets(View view, WindowInsets windowInsets) {
            return MainActivity.handle_render_3(view, windowInsets);
          }
        });
    if (this.selectedPet != null && this.store.cat(this.selectedPet) == null) {
      this.selectedPet = null;
    }
    int i = 0;
    boolean mainPage = (this.selectedPet != null || this.petPage || this.backupPage) ? false : true;
    boolean floating = mainPage && this.tab < 3;
    FrameLayout content = new FrameLayout(this);
    ScrollView scroll = new ScrollView(this);
    scroll.setTag("content-scroll");
    scroll.setFillViewport(true);
    scroll.setVerticalScrollBarEnabled(false);
    scroll.setClipToPadding(false);
    this.body = vertical();
    this.body.setPadding(dp(20.0f), dp(16.0f), dp(20.0f), dp(floating ? 100.0f : 18.0f));
    scroll.addView(this.body);
    content.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
    this.root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1.0f));
    if (this.selectedPet != null) {
      petDetail(this.store.cat(this.selectedPet));
    } else if (this.backupPage) {
      backupScreen();
    } else if (this.petPage) {
      cats();
    } else if (this.tab == 0) {
      home();
    } else if (this.tab == 1) {
      plans();
    } else if (this.tab == 2) {
      history();
    } else {
      settings();
    }
    float f = 8.0f;
    if (floating) {
      TextView fab =
          button(
              this.tab == 2 ? "＋  补记一笔" : "＋  新建计划",
              true,
              new Runnable() {
                @Override // java.lang.Runnable
                public final void run() {
                  MainActivity.this.handle_render_4();
                }
              });
      fab.setTag(this.tab == 2 ? "fab:new-record" : "fab:new-plan");
      fab.setTextSize(16.0f);
      fab.setPadding(dp(22.0f), dp(16.0f), dp(22.0f), dp(16.0f));
      fab.setMinHeight(dp(56.0f));
      fab.setBackground(bg(this.GREEN, 19));
      fab.setElevation(dp(8.0f));
      FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-2, -2, 8388693);
      params.setMargins(dp(20.0f), dp(16.0f), dp(20.0f), dp(16.0f));
      content.addView(fab, params);
    }
    View divider = new View(this);
    divider.setBackgroundColor(this.palette.border);
    this.root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1.0f)));
    LinearLayout nav = row();
    nav.setPadding(dp(8.0f), dp(6.0f), dp(8.0f), dp(6.0f));
    nav.setBackgroundColor(-1);
    int[] icons = {
      R.drawable.ic_nav_home,
      R.drawable.ic_nav_plans,
      R.drawable.ic_nav_records,
      R.drawable.ic_nav_profile
    };
    int j = 0;
    while (j < 4) {
      final int selected = j;
      LinearLayout item = vertical();
      item.setGravity(17);
      item.setPadding(i, dp(f), i, dp(f));
      item.setContentDescription(this.tabs[j]);
      item.setTag("nav:" + j);
      ImageView icon = new ImageView(this);
      icon.setImageResource(icons[j]);
      icon.setColorFilter(this.tab == j ? this.GREEN : -5068899);
      icon.setImportantForAccessibility(2);
      item.addView(icon, new LinearLayout.LayoutParams(dp(23.0f), dp(23.0f)));
      space(item, 4);
      TextView label = text(this.tabs[j], 12, this.tab == j ? this.GREEN : MUTED, this.tab == j);
      label.setGravity(17);
      item.addView(label);
      item.setOnClickListener(
          new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
              MainActivity.this.handle_render_5(selected, view);
            }
          });
      weighted(nav, item);
      j++;
      i = 0;
      f = 8.0f;
    }
    this.root.addView(nav);
    setContentView(this.root);
    this.root.requestApplyInsets();
  }

  static WindowInsets handle_render_3(View v, WindowInsets insets) {
    v.setPadding(
        insets.getSystemWindowInsetLeft(),
        insets.getSystemWindowInsetTop(),
        insets.getSystemWindowInsetRight(),
        insets.getSystemWindowInsetBottom());
    return insets;
  }

  public void handle_render_4() {
    if (this.tab != 2) {
      planDialog(null, null);
    } else {
      manualRecord(null);
    }
  }

  public void handle_render_5(int selected, View v) {
    this.tab = selected;
    this.petPage = false;
    this.backupPage = false;
    this.selectedPet = null;
    render();
  }

  void refresh() {
    this.store.save();
    Reminders.restore(this);
    render();
  }

  long days(Store.Plan p) {
    return ChronoUnit.DAYS.between(LocalDate.now(), p.due);
  }

  String status(Store.Plan p) {
    StringBuilder sbAppend;
    long d = days(p);
    if (d < 0) {
      sbAppend = new StringBuilder().append("已逾期 ").append(-d);
    } else {
      if (d == 0) {
        return "今天";
      }
      sbAppend = new StringBuilder().append("还有 ").append(d);
    }
    return sbAppend.append(" 天").toString();
  }

  void home() {
    String str;
    ArrayList arrayList;
    int hour = LocalTime.now().getHour();
    LinearLayout linearLayoutRow = row();
    LinearLayout linearLayoutVertical = vertical();
    if (hour < 6) {
      str = "夜深了";
    } else if (hour < 12) {
      str = "上午好";
    } else {
      str = hour < 18 ? "下午好" : "晚上好";
    }
    boolean z = true;
    linearLayoutVertical.addView(text(str, 28, INK, true));
    linearLayoutVertical.addView(text("喵守 · 把每一次照护都记下来", 13, MUTED, false));
    weighted(linearLayoutRow, linearLayoutVertical);
    ImageView imageView = new ImageView(this);
    imageView.setImageResource(R.drawable.ic_bell);
    imageView.setColorFilter(MUTED);
    imageView.setPadding(dp(9.0f), dp(9.0f), dp(9.0f), dp(9.0f));
    imageView.setBackground(outlined(-1, 24));
    imageView.setContentDescription("提醒设置");
    imageView.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_home_6(view);
          }
        });
    linearLayoutRow.addView(imageView, new LinearLayout.LayoutParams(dp(48.0f), dp(48.0f)));
    this.body.addView(linearLayoutRow);
    space(this.body, 12);
    HorizontalScrollView horizontalScrollView = new HorizontalScrollView(this);
    horizontalScrollView.setHorizontalScrollBarEnabled(false);
    LinearLayout linearLayoutRow2 = row();
    for (final Store.Cat cat : this.store.cats) {
      boolean z2 = z;
      LinearLayout linearLayoutVertical2 = vertical();
      linearLayoutVertical2.setGravity(17);
      avatar(linearLayoutVertical2, cat, 66);
      space(linearLayoutVertical2, 7);
      ImageView imageView2 = imageView;
      LinearLayout linearLayout = linearLayoutRow2;
      HorizontalScrollView horizontalScrollView2 = horizontalScrollView;
      TextView textViewLimited = limited(cat.name, 14, INK, false, 1);
      textViewLimited.setGravity(17);
      linearLayoutVertical2.addView(textViewLimited);
      linearLayoutVertical2.setOnClickListener(
          new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
              MainActivity.this.handle_home_7(cat, view);
            }
          });
      LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(dp(88.0f), -2);
      layoutParams.rightMargin = dp(10.0f);
      linearLayout.addView(linearLayoutVertical2, layoutParams);
      horizontalScrollView = horizontalScrollView2;
      linearLayoutRow2 = linearLayout;
      z = z2;
      imageView = imageView2;
    }
    HorizontalScrollView horizontalScrollView3 = horizontalScrollView;
    LinearLayout linearLayout2 = linearLayoutRow2;
    boolean z3 = z;
    LinearLayout linearLayoutVertical3 = vertical();
    linearLayoutVertical3.setGravity(17);
    TextView textViewText = text("＋", 28, -5068899, false);
    textViewText.setGravity(17);
    textViewText.setBackground(outlined(-1, 36));
    linearLayoutVertical3.addView(
        textViewText, new LinearLayout.LayoutParams(dp(66.0f), dp(66.0f)));
    space(linearLayoutVertical3, 7);
    TextView textViewText2 = text("添加", 14, MUTED, false);
    textViewText2.setGravity(17);
    linearLayoutVertical3.addView(textViewText2);
    linearLayoutVertical3.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_home_8(view);
          }
        });
    linearLayout2.addView(linearLayoutVertical3, new LinearLayout.LayoutParams(dp(88.0f), -2));
    horizontalScrollView3.addView(linearLayout2);
    this.body.addView(horizontalScrollView3);
    space(this.body, 18);
    ArrayList arrayList2 = new ArrayList();
    for (Store.Plan plan : this.store.plans) {
      if (plan.active && this.store.cat(plan.catId) != null) {
        arrayList2.add(plan);
      }
    }
    arrayList2.sort(
        Comparator.comparing(
            new Function() {
              @Override // java.util.function.Function
              public final Object apply(Object obj) {
                return ((Store.Plan) obj).due;
              }
            }));
    int i = 0;
    Iterator<Store.Record> it = this.store.records.iterator();
    while (it.hasNext()) {
      if (YearMonth.from(it.next().date).equals(YearMonth.now())) {
        i++;
      }
    }
    LinearLayout linearLayoutRow3 = row();
    int[] iArr = {this.GREEN, -12601953, -8623120};
    String[] strArr = new String[3];
    boolean z4 = false;
    strArr[0] = "" + this.store.cats.size();
    strArr[z3 ? 1 : 0] = "" + arrayList2.size();
    strArr[2] = "" + i;
    String[] strArr2 = new String[3];
    strArr2[0] = "宠物";
    strArr2[z3 ? 1 : 0] = "进行中计划";
    strArr2[2] = "本月完成";
    int i2 = 0;
    while (i2 < 3) {
      LinearLayout linearLayoutVertical4 = vertical();
      TextView textView = textViewText;
      TextView textView2 = textViewText2;
      linearLayoutVertical4.setTag("stat:" + strArr2[i2]);
      int i3 = i;
      int i4 = hour;
      linearLayoutVertical4.setPadding(dp(13.0f), dp(14.0f), dp(13.0f), dp(14.0f));
      linearLayoutVertical4.setBackground(outlined(-1, 18));
      linearLayoutVertical4.addView(text(strArr[i2], 24, iArr[i2], z3));
      space(linearLayoutVertical4, 6);
      linearLayoutVertical4.addView(text(strArr2[i2], 11, -5661036, z4));
      weighted(linearLayoutRow3, linearLayoutVertical4);
      if (i2 < 2) {
        gap(linearLayoutRow3, 10);
      }
      i2++;
      textViewText = textView;
      textViewText2 = textView2;
      i = i3;
      hour = i4;
      z4 = false;
      z3 = true;
    }
    this.body.addView(linearLayoutRow3);
    space(this.body, 24);
    ArrayList arrayList3 = new ArrayList();
    ArrayList arrayList4 = new ArrayList();
    ArrayList arrayList5 = new ArrayList();
    Iterator it2 = arrayList2.iterator();
    while (it2.hasNext()) {
      Store.Plan plan2 = (Store.Plan) it2.next();
      if (days(plan2) < 0) {
        arrayList3.add(plan2);
      } else if (days(plan2) == 0) {
        arrayList4.add(plan2);
      } else {
        arrayList5.add(plan2);
      }
    }
    if (arrayList3.isEmpty()) {
      arrayList = arrayList4;
    } else {
      arrayList = arrayList4;
      this.body.addView(text("需要补上", 19, INK, true));
      this.body.addView(text("已超过计划日期，别忘了补做或记录", 13, MUTED, false));
      space(this.body, 12);
      Iterator it3 = arrayList3.iterator();
      while (it3.hasNext()) {
        homeCareCard((Store.Plan) it3.next());
      }
      space(this.body, 8);
    }
    LinearLayout linearLayoutRow4 = row();
    LinearLayout linearLayoutVertical5 = vertical();
    linearLayoutVertical5.addView(text("今天要做", 19, INK, true));
    linearLayoutVertical5.addView(text("共 " + arrayList.size() + " 项", 13, MUTED, false));
    weighted(linearLayoutRow4, linearLayoutVertical5);
    linearLayoutRow4.addView(
        textAction(
            "全部计划",
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.handle_home_10();
              }
            }));
    this.body.addView(linearLayoutRow4);
    space(this.body, 12);
    Iterator it4 = arrayList.iterator();
    while (it4.hasNext()) {
      homeCareCard((Store.Plan) it4.next());
    }
    if (arrayList.isEmpty()) {
      quietEmpty("今天暂无到期照护，好好陪伴它吧。");
    }
    space(this.body, 12);
    section("接下来的照护", null, null);
    Iterator it5 = arrayList5.iterator();
    while (it5.hasNext()) {
      upcomingCard((Store.Plan) it5.next());
    }
    if (arrayList5.isEmpty()) {
      quietEmpty("暂无接下来的照护计划");
    }
    space(this.body, 14);
    section(
        "最近记录",
        "查看全部",
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.handle_home_11();
          }
        });
    ArrayList arrayList6 = new ArrayList(this.store.records);
    arrayList6.sort(
        new Comparator() {
          @Override // java.util.Comparator
          public final int compare(Object obj, Object obj2) {
            return ((Store.Record) obj2)
                .date.compareTo((ChronoLocalDate) ((Store.Record) obj).date);
          }
        });
    if (arrayList6.isEmpty()) {
      quietEmpty("还没有照护记录，完成计划或补记一笔吧。");
      return;
    }
    LinearLayout linearLayoutCard = card(this.body, -1);
    int i5 = 0;
    while (true) {
      LinearLayout linearLayout3 = linearLayoutRow4;
      if (i5 < Math.min(3, arrayList6.size())) {
        if (i5 > 0) {
          divider(linearLayoutCard);
        }
        recentRow(linearLayoutCard, (Store.Record) arrayList6.get(i5));
        i5++;
        linearLayoutRow4 = linearLayout3;
      } else {
        return;
      }
    }
  }

  public void handle_home_6(View v) {
    reminderOptions();
  }

  public void handle_home_7(Store.Cat pet, View v) {
    this.selectedPet = pet.id;
    render();
  }

  public void handle_home_8(View v) {
    catDialog(null);
  }

  public void handle_home_10() {
    this.tab = 1;
    render();
  }

  public void handle_home_11() {
    this.tab = 2;
    render();
  }

  void quietEmpty(String label) {
    LinearLayout card = card(this.body, -1);
    card.addView(text(label, 13, MUTED, false));
  }

  void homeCareCard(final Store.Plan p) {
    Store.Cat pet = this.store.cat(p.catId);
    LinearLayout linearLayoutCard = card(this.body, -1);
    LinearLayout line = row();
    line.addView(categoryBadge(p.type, true));
    gap(line, 12);
    LinearLayout names = vertical();
    names.addView(limited(Care.title(p), 16, INK, true, 2));
    names.addView(limited(pet.name + " · " + Care.period(p), 12, MUTED, false, 1));
    weighted(line, names);
    gap(line, 8);
    line.addView(dueBadge(p));
    gap(line, 10);
    ImageView done = new ImageView(this);
    done.setImageResource(R.drawable.ic_check);
    done.setColorFilter(this.GREEN);
    done.setPadding(dp(12.0f), dp(12.0f), dp(12.0f), dp(12.0f));
    done.setBackground(bg(this.PALE, 24));
    done.setContentDescription("记录完成：" + Care.title(p));
    done.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_homeCareCard_13(p, view);
          }
        });
    line.addView(done, new LinearLayout.LayoutParams(dp(44.0f), dp(44.0f)));
    linearLayoutCard.addView(line);
    linearLayoutCard.setTag("home-care:" + p.id);
    linearLayoutCard.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_homeCareCard_14(p, view);
          }
        });
  }

  public void handle_homeCareCard_13(Store.Plan p, View v) {
    completeDialog(p);
  }

  public void handle_homeCareCard_14(Store.Plan p, View v) {
    completeDialog(p);
  }

  void upcomingCard(final Store.Plan p) {
    LinearLayout card = card(this.body, -1);
    card.setTag("upcoming:" + p.id);
    LinearLayout top = row();
    weighted(top, text(p.due.format(DateTimeFormatter.ofPattern("M月d日")), 13, MUTED, false));
    top.addView(text("还有 " + days(p) + " 天", 12, Care.color(p.type), true));
    card.addView(top);
    space(card, 8);
    card.addView(text(Care.title(p), 16, INK, true));
    card.setContentDescription(
        this.store.cat(p.catId).name + "，" + p.due + "，还有 " + days(p) + " 天，" + Care.title(p));
    card.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_upcomingCard_15(p, view);
          }
        });
  }

  public void handle_upcomingCard_15(Store.Plan p, View v) {
    completeDialog(p);
  }

  void divider(LinearLayout group) {
    View line = new View(this);
    line.setBackgroundColor(this.palette.border);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1.0f));
    params.setMargins(0, dp(12.0f), 0, dp(12.0f));
    group.addView(line, params);
  }

  void recentRow(LinearLayout group, final Store.Record record) {
    LinearLayout line = row();
    TextView dot = text("●", 14, Care.color(record.type), true);
    line.addView(dot);
    gap(line, 12);
    Store.Cat pet = this.store.cat(record.catId);
    LinearLayout names = vertical();
    names.addView(limited(Care.title(record), 16, INK, true, 1));
    names.addView(
        limited(
            (pet == null ? "已删除宠物" : pet.name)
                + " · "
                + record.date.format(DateTimeFormatter.ofPattern("M月d日"))
                + (record.dose.isEmpty() ? "" : " · " + record.dose),
            12,
            MUTED,
            false,
            1));
    weighted(line, names);
    gap(line, 8);
    line.addView(categoryBadge(record.type, false));
    line.setMinimumHeight(dp(48.0f));
    line.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_recentRow_16(record, view);
          }
        });
    group.addView(line);
  }

  public void handle_recentRow_16(Store.Record record, View v) {
    recordDetails(record.id);
  }

  void chips(String[] labels, String selected, final Consumer<String> change) {
    HorizontalScrollView horizontalScrollView = new HorizontalScrollView(this);
    horizontalScrollView.setHorizontalScrollBarEnabled(false);
    LinearLayout line = row();
    for (final String label : labels) {
      boolean chosen = label.equals(selected);
      String display =
          Care.type(label) ? Care.shortLabel(label) : label.equals("全部") ? "全部类型" : label;
      TextView pill =
          filterPill(
              display,
              chosen,
              new Runnable() {
                @Override // java.lang.Runnable
                public final void run() {
                  change.accept(label);
                }
              });
      LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
      params.rightMargin = dp(8.0f);
      line.addView(pill, params);
    }
    horizontalScrollView.addView(line);
    this.body.addView(horizontalScrollView);
    space(this.body, 12);
  }

  TextView filterPill(String label, boolean selected, final Runnable click) {
    GradientDrawable gradientDrawableOutlined;
    TextView pill = text(label, 14, selected ? -1 : MUTED, true);
    pill.setGravity(17);
    pill.setPadding(dp(17.0f), dp(9.0f), dp(17.0f), dp(9.0f));
    pill.setMinHeight(dp(40.0f));
    if (!selected) {
      gradientDrawableOutlined = outlined(-1, 24);
    } else {
      gradientDrawableOutlined = bg(this.GREEN, 24);
    }
    pill.setBackground(gradientDrawableOutlined);
    pill.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            click.run();
          }
        });
    return pill;
  }

  String[] categoryFilters() {
    String[] all = new String[Care.TYPES.length + 1];
    all[0] = "全部";
    System.arraycopy(Care.TYPES, 0, all, 1, Care.TYPES.length);
    return all;
  }

  void petFilter(String current, final Consumer<String> change) {
    HorizontalScrollView horizontalScrollView = new HorizontalScrollView(this);
    horizontalScrollView.setHorizontalScrollBarEnabled(false);
    LinearLayout line = row();
    int i = -1;
    while (i < this.store.cats.size()) {
      Store.Cat pet = i < 0 ? null : this.store.cats.get(i);
      final String id = pet != null ? pet.id : null;
      TextView pill =
          filterPill(
              pet == null ? "全部" : pet.name,
              Objects.equals(id, current),
              new Runnable() {
                @Override // java.lang.Runnable
                public final void run() {
                  change.accept(id);
                }
              });
      LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
      params.rightMargin = dp(8.0f);
      line.addView(pill, params);
      i++;
    }
    horizontalScrollView.addView(line);
    this.body.addView(horizontalScrollView);
    space(this.body, 14);
  }

  void plans() {
    int count = 0;
    Iterator<Store.Plan> it = this.store.plans.iterator();
    while (it.hasNext()) {
      if (it.next().active) {
        count++;
      }
    }
    LinearLayout heading = row();
    weighted(heading, text("照护计划", 28, INK, true));
    heading.addView(
        textAction(
            "筛选",
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.planFilters();
              }
            }));
    this.body.addView(heading);
    space(this.body, 5);
    this.body.addView(
        text("共 " + this.store.plans.size() + " 项 · 进行中 " + count + " 项", 13, MUTED, false));
    space(this.body, 18);
    petFilter(
        this.planPetFilter,
        new Consumer() {
          @Override // java.util.function.Consumer
          public final void accept(Object obj) {
            MainActivity.this.handle_plans_20((String) obj);
          }
        });
    if (!this.planState.equals("全部") || !this.planTypeFilter.equals("全部")) {
      this.body.addView(text(this.planState + " · " + this.planTypeFilter, 12, MUTED, false));
      space(this.body, 12);
    }
    ArrayList<Store.Plan> sorted = new ArrayList<>();
    for (Store.Plan p : this.store.plans) {
      if (this.planPetFilter == null || p.catId.equals(this.planPetFilter)) {
        if (this.planTypeFilter.equals("全部") || p.type.equals(this.planTypeFilter)) {
          if (this.planState.equals("全部")
              || ((this.planState.equals("进行中") && p.active)
                  || (this.planState.equals("已暂停") && !p.active))) {
            sorted.add(p);
          }
        }
      }
    }
    sorted.sort(
        Comparator.comparing(
            new Function() {
              @Override // java.util.function.Function
              public final Object apply(Object obj) {
                return ((Store.Plan) obj).due;
              }
            }));
    if (sorted.isEmpty()) {
      quietEmpty("暂无匹配计划，可切换筛选或新建计划。");
    }
    Iterator<Store.Plan> it2 = sorted.iterator();
    while (it2.hasNext()) {
      planCard(it2.next());
    }
  }

  public void handle_plans_20(String value) {
    this.planPetFilter = value;
    render();
  }

  void planFilters() {
    LinearLayout form = form();
    final String[] states = {"全部", "进行中", "已暂停"};
    final Spinner state = spinner(form, "计划状态", states, Care.index(states, this.planState));
    final Spinner type =
        spinner(
            form, "照护类别", categoryFilters(), Care.index(categoryFilters(), this.planTypeFilter));
    dialog(
        "筛选计划",
        form,
        "应用",
        new Save() {
          @Override // com.miaoshou.app.MainActivity.Save
          public final boolean run() {
            return MainActivity.this.handle_planFilters_22(states, state, type);
          }
        });
  }

  public boolean handle_planFilters_22(String[] states, Spinner state, Spinner type) {
    this.planState = states[state.getSelectedItemPosition()];
    this.planTypeFilter = categoryFilters()[type.getSelectedItemPosition()];
    render();
    return true;
  }

  LinearLayout stat(String number, String label) {
    LinearLayout l = vertical();
    l.addView(text(number, 28, -1, true));
    space(l, 3);
    l.addView(text(label, 11, -6178, false));
    return l;
  }

  void empty(String heading, String description, String action, Runnable click) {
    LinearLayout c = card(this.body, -1);
    TextView icon = text("=^･ω･^=", 32, this.GREEN, true);
    icon.setGravity(17);
    c.addView(icon);
    space(c, 18);
    TextView h = text(heading, 18, INK, true);
    h.setGravity(17);
    c.addView(h);
    space(c, 8);
    TextView d = text(description, 14, MUTED, false);
    d.setGravity(17);
    c.addView(d);
    space(c, 20);
    c.addView(button(action, true, click));
  }

  void planCard(final Store.Plan p) {
    Store.Cat cat = this.store.cat(p.catId);
    if (cat == null) {
      return;
    }
    LinearLayout card = card(this.body, -1);
    card.setTag("plan:" + p.id);
    LinearLayout line = row();
    line.addView(categoryBadge(p.type, true));
    gap(line, 9);
    avatar(line, cat, 34);
    gap(line, 10);
    LinearLayout names = vertical();
    names.addView(limited(Care.title(p), 16, INK, true, 2));
    names.addView(limited(cat.name + " · " + Care.period(p), 12, MUTED, false, 1));
    weighted(line, names);
    gap(line, 8);
    line.addView(dueBadge(p));
    card.addView(line);
    space(card, 12);
    LinearLayout detail = row();
    detail.addView(categoryBadge(p.type, false));
    if (!p.dose.isEmpty()) {
      gap(detail, 9);
      weighted(detail, limited("剂量 " + p.dose, 13, MUTED, false, 1));
    }
    card.addView(detail);
    card.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_planCard_23(p, view);
          }
        });
    card.setOnLongClickListener(
        new View.OnLongClickListener() {
          @Override // android.view.View.OnLongClickListener
          public final boolean onLongClick(View view) {
            return MainActivity.this.handle_planCard_24(p, view);
          }
        });
    card.setContentDescription(
        cat.name + "，" + Care.title(p) + "，" + (p.active ? status(p) : "已暂停") + "，点击编辑计划，长按更多操作");
  }

  public void handle_planCard_23(Store.Plan p, View v) {
    planDialog(p, null);
  }

  public boolean handle_planCard_24(Store.Plan p, View v) {
    planActions(p);
    return true;
  }

  void planActions(final Store.Plan p) {
    String[] items;
    if (p.active) {
      items = new String[] {"记录完成", "编辑计划", "稍后 30 分钟提醒", "暂停计划"};
    } else {
      items = new String[] {"记录完成", "编辑计划", "恢复计划"};
    }
    new AlertDialog.Builder(this)
        .setTitle(Care.title(p))
        .setItems(
            items,
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.handle_planActions_25(p, dialogInterface, i);
              }
            })
        .setNegativeButton("关闭", (DialogInterface.OnClickListener) null)
        .show();
  }

  public void handle_planActions_25(Store.Plan p, DialogInterface dialog, int which) {
    if (which != 0) {
      if (which != 1) {
        if (p.active && which == 2) {
          if (!this.store.enabled) {
            toast("请先开启照护提醒");
            return;
          }
          Reminders.clear(this, p);
          p.snooze = System.currentTimeMillis() + 1800000;
          refresh();
          toast("已安排 30 分钟后提醒");
          return;
        }
        Reminders.clear(this, p);
        p.active = true ^ p.active;
        p.lastSent = 0L;
        p.snooze = 0L;
        refresh();
        return;
      }
      planDialog(p, null);
      return;
    }
    completeDialog(p);
  }

  void cats() {
    this.body.addView(
        button(
            "‹ 返回",
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.handle_cats_26();
              }
            }));
    space(this.body, 16);
    title("我的宠物", "共 " + this.store.cats.size() + " 只伙伴 · 每一只都值得用心照顾");
    this.body.addView(
        button(
            "＋ 添加宠物",
            true,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.handle_cats_27();
              }
            }));
    space(this.body, 16);
    if (this.store.cats.isEmpty()) {
      empty(
          "从认识它开始",
          "名字、种类、生日和专属照护计划，都在这里。",
          "添加宠物",
          new Runnable() {
            @Override // java.lang.Runnable
            public final void run() {
              MainActivity.this.handle_cats_28();
            }
          });
    }
    for (final Store.Cat cat : this.store.cats) {
      LinearLayout c = card(this.body, -1);
      LinearLayout r = row();
      r.addView(
          new Avatars.Portrait(this, cat.avatar, cat.photo),
          new LinearLayout.LayoutParams(dp(68.0f), dp(68.0f)));
      LinearLayout info = vertical();
      info.setPadding(dp(14.0f), 0, 0, 0);
      info.addView(text(cat.name, 21, INK, true));
      info.addView(
          text(cat.species + (cat.breed.isEmpty() ? "" : " · " + cat.breed), 13, MUTED, false));
      info.addView(text(petAge(cat) + " · " + Care.sex(cat.sex), 12, MUTED, false));
      weighted(r, info);
      c.addView(r);
      space(c, 14);
      c.addView(
          button(
              "查看档案与照护记录 ›",
              false,
              new Runnable() {
                @Override // java.lang.Runnable
                public final void run() {
                  MainActivity.this.handle_cats_29(cat);
                }
              }));
    }
  }

  public void handle_cats_26() {
    this.petPage = false;
    render();
  }

  public void handle_cats_27() {
    catDialog(null);
  }

  public void handle_cats_28() {
    catDialog(null);
  }

  public void handle_cats_29(Store.Cat cat) {
    this.selectedPet = cat.id;
    render();
  }

  String petAge(Store.Cat pet) {
    return pet.birthdayKnown ? Timing.age(pet.birthday, LocalDate.now()) : "年龄未填写";
  }

  void petDetail(final Store.Cat pet) {
    this.body.addView(
        button(
            "‹ 返回",
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.handle_petDetail_30();
              }
            }));
    space(this.body, 18);
    LinearLayout c = card(this.body, -1);
    LinearLayout r = row();
    r.addView(
        new Avatars.Portrait(this, pet.avatar, pet.photo),
        new LinearLayout.LayoutParams(dp(90.0f), dp(90.0f)));
    LinearLayout info = vertical();
    info.setPadding(dp(16.0f), 0, 0, 0);
    info.addView(text(pet.name, 26, INK, true));
    info.addView(
        text(pet.species + (pet.breed.isEmpty() ? "" : " · " + pet.breed), 14, MUTED, false));
    info.addView(text(petAge(pet) + " · " + Care.sex(pet.sex), 13, MUTED, false));
    weighted(r, info);
    c.addView(r);
    space(c, 18);
    c.addView(
        text(
            "生日  "
                + (pet.birthdayKnown ? pet.birthday : "未填写")
                + "\n体重  "
                + (pet.weight > 0.0d ? pet.weight + " kg" : "未填写")
                + "\n绝育  "
                + (pet.neutered ? "已绝育" : "未绝育 / 未设置"),
            14,
            MUTED,
            false));
    if (!pet.note.isEmpty()) {
      space(c, 10);
      c.addView(text(pet.note, 14, INK, false));
    }
    space(c, 16);
    c.addView(
        button(
            "编辑宠物档案",
            true,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.catDialog(pet);
              }
            }));
    section(
        "它的照护计划",
        "＋ 新建",
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.handle_petDetail_32(pet);
          }
        });
    int count = 0;
    for (Store.Plan p : this.store.plans) {
      if (p.catId.equals(pet.id)) {
        planCard(p);
        count++;
      }
    }
    if (count == 0) {
      this.body.addView(text("还没有计划，添加第一项照护吧。", 14, MUTED, false));
    }
    space(this.body, 20);
    section(
        "它的照护记录",
        "补记一笔",
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.manualRecord(pet);
          }
        });
    ArrayList<Store.Record> sorted = new ArrayList<>();
    for (Store.Record rec : this.store.records) {
      if (rec.catId.equals(pet.id)) {
        sorted.add(rec);
      }
    }
    sorted.sort(
        new Comparator() {
          @Override // java.util.Comparator
          public final int compare(Object obj, Object obj2) {
            return ((Store.Record) obj2)
                .date.compareTo((ChronoLocalDate) ((Store.Record) obj).date);
          }
        });
    Iterator<Store.Record> it = sorted.iterator();
    while (it.hasNext()) {
      recordCard(it.next());
    }
  }

  public void handle_petDetail_30() {
    this.selectedPet = null;
    render();
  }

  public void handle_petDetail_32(Store.Cat pet) {
    planDialog(null, pet);
  }

  @Override // android.app.Activity
  public void onBackPressed() {
    if (this.selectedPet != null) {
      this.selectedPet = null;
      render();
    } else {
      if (this.petPage || this.backupPage) {
        this.petPage = false;
        this.backupPage = false;
        render();
        return;
      }
      super.onBackPressed();
    }
  }

  void history() {
    title("照护记录", "照护与体重，按日记下每一次变化");
    petFilter(
        recordPetFilter,
        value -> {
          recordPetFilter = value;
          render();
        });
    String[] filters = new String[Care.RECORD_TYPES.length + 1];
    filters[0] = "全部";
    System.arraycopy(Care.RECORD_TYPES, 0, filters, 1, Care.RECORD_TYPES.length);
    chips(
        filters,
        recordTypeFilter,
        value -> {
          recordTypeFilter = value;
          render();
        });
    recordCalendar();
    if (recordDay != null)
      section(
          recordDay.format(DateTimeFormatter.ofPattern("M月d日")) + "的记录",
          "查看全部",
          () -> {
            recordDay = null;
            render();
          });
    else section("全部照护记录", null, null);
    ArrayList<Store.Record> sorted = new ArrayList<>();
    for (Store.Record record : store.records)
      if (RecordCalendar.matches(record, recordPetFilter, recordTypeFilter)
          && (recordDay == null || recordDay.equals(record.date))) sorted.add(record);
    sorted.sort((a, b) -> b.date.compareTo(a.date));
    if (sorted.isEmpty()) quietEmpty(recordDay == null ? "暂无匹配记录，可切换筛选或补记一笔。" : "这一天暂无匹配记录。");
    String month = "";
    for (Store.Record record : sorted) {
      String key = record.date.format(DateTimeFormatter.ofPattern("yyyy年M月"));
      if (!key.equals(month)) {
        space(body, 10);
        body.addView(text(key, 14, MUTED, true));
        space(body, 10);
        month = key;
      }
      recordCard(record);
    }
  }

  void recordCalendar() {
    LinearLayout calendar = card(body, WHITE);
    calendar.setTag("record-calendar");
    calendar.setPadding(dp(12), dp(12), dp(12), dp(14));
    LinearLayout heading = row();
    TextView previous = calendarAction("‹", "上个月", () -> moveRecordMonth(-1));
    heading.addView(previous);
    TextView month =
        text(recordMonth.format(DateTimeFormatter.ofPattern("yyyy年M月")), 17, INK, true);
    month.setGravity(android.view.Gravity.CENTER);
    month.setTag("calendar:month");
    weighted(heading, month);
    heading.addView(calendarAction("›", "下个月", () -> moveRecordMonth(1)));
    heading.addView(
        calendarAction(
            "今天",
            "回到今天",
            () -> {
              recordMonth = YearMonth.now();
              recordDay = LocalDate.now();
              render();
            }));
    calendar.addView(heading);
    space(calendar, 8);
    LinearLayout weekdays = row();
    for (String label : new String[] {"一", "二", "三", "四", "五", "六", "日"}) {
      TextView name = text(label, 11, MUTED, false);
      name.setGravity(android.view.Gravity.CENTER);
      weighted(weekdays, name);
    }
    calendar.addView(weekdays);
    space(calendar, 5);
    List<LocalDate> dates = RecordCalendar.cells(recordMonth);
    for (int offset = 0; offset < dates.size(); offset += 7) {
      LinearLayout week = row();
      week.setGravity(android.view.Gravity.TOP);
      for (int col = 0; col < 7; col++) {
        LocalDate date = dates.get(offset + col);
        boolean inMonth = YearMonth.from(date).equals(recordMonth);
        boolean selected = date.equals(recordDay);
        LinearLayout day = vertical();
        day.setGravity(android.view.Gravity.CENTER);
        day.setPadding(dp(1), dp(5), dp(1), dp(5));
        day.setMinimumHeight(dp(62));
        if (selected) {
          GradientDrawable outline = bg(PALE, 11);
          outline.setStroke(dp(1), GREEN);
          day.setBackground(outline);
        }
        TextView number =
            text(
                String.valueOf(date.getDayOfMonth()),
                14,
                date.equals(LocalDate.now()) ? GREEN : inMonth ? INK : MUTED,
                selected || date.equals(LocalDate.now()));
        number.setGravity(android.view.Gravity.CENTER);
        day.addView(number);
        List<Store.Record> care =
            RecordCalendar.careOn(store, date, recordPetFilter, recordTypeFilter);
        String labels = RecordCalendar.careLabel(care);
        TextView activity =
            limited(
                labels.isEmpty() ? " " : labels,
                9,
                care.isEmpty() ? MUTED : Care.color(care.get(0).type),
                true,
                1);
        activity.setGravity(android.view.Gravity.CENTER);
        activity.setTag("calendar:care:" + date);
        day.addView(activity);
        List<Store.Record> weights = RecordCalendar.weightsOn(store, date, recordPetFilter);
        String value =
            weights.isEmpty()
                ? "体重—"
                : weights.size() == 1
                    ? Care.kilograms(weights.get(0).weightKg) + "kg"
                    : "体重×" + weights.size();
        TextView weight =
            limited(
                value,
                9,
                weights.isEmpty() ? MUTED : Care.color(Care.WEIGHT),
                !weights.isEmpty(),
                1);
        weight.setGravity(android.view.Gravity.CENTER);
        weight.setTag("calendar:weight:" + date);
        day.addView(weight);
        if (!inMonth) day.setAlpha(.38f);
        day.setTag("calendar:day:" + date);
        day.setContentDescription(date + "，" + care.size() + "条照护，" + weights.size() + "条体重记录");
        day.setOnClickListener(
            v -> {
              if (date.isBefore(LocalDate.of(1900, 1, 1))
                  || date.isAfter(LocalDate.of(9999, 12, 31))) return;
              recordMonth = YearMonth.from(date);
              recordDay = date;
              render();
            });
        weighted(week, day);
      }
      calendar.addView(week);
    }
    divider(calendar);
    LocalDate selected =
        recordDay != null
            ? recordDay
            : recordMonth.equals(YearMonth.now()) ? LocalDate.now() : recordMonth.atDay(1);
    LinearLayout weightTitle = row();
    weighted(
        weightTitle,
        text("体重 · " + selected.format(DateTimeFormatter.ofPattern("M月d日")), 15, INK, true));
    TextView log = textAction("＋ 记录", () -> weightDialog(null, selected));
    log.setTag("weight:add");
    if (selected.isAfter(LocalDate.now())) {
      log.setEnabled(false);
      log.setAlpha(.4f);
    }
    weightTitle.addView(log);
    calendar.addView(weightTitle);
    List<Store.Record> measured = RecordCalendar.weightsOn(store, selected, recordPetFilter);
    if (measured.isEmpty())
      calendar.addView(
          text(
              selected.isAfter(LocalDate.now()) ? "未来日期尚不可记录体重" : "当天未记录体重 · 每只宠物每天保留一条",
              12,
              MUTED,
              false));
    for (Store.Record weight : measured) {
      Store.Cat pet = store.cat(weight.catId);
      LinearLayout line = row();
      avatar(line, pet, 28);
      View gap = new View(this);
      line.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));
      weighted(
          line,
          text(
              (pet == null ? "宠物" : pet.name) + "  " + Care.kilograms(weight.weightKg) + " kg",
              14,
              Care.color(Care.WEIGHT),
              true));
      line.addView(text("›", 22, MUTED, false));
      line.setMinimumHeight(dp(44));
      line.setTag("weight:record:" + weight.id);
      line.setOnClickListener(v -> weightDetails(weight.id));
      calendar.addView(line);
    }
  }

  TextView calendarAction(String label, String description, Runnable action) {
    TextView view = text(label, label.length() == 1 ? 25 : 12, GREEN, true);
    view.setGravity(android.view.Gravity.CENTER);
    view.setContentDescription(description);
    view.setMinWidth(dp(42));
    view.setMinHeight(dp(44));
    view.setOnClickListener(v -> action.run());
    view.setTag("calendar:action:" + description);
    return view;
  }

  void moveRecordMonth(int amount) {
    YearMonth next = recordMonth.plusMonths(amount);
    if (next.getYear() < 1900 || next.getYear() > 9999) return;
    recordMonth = next;
    recordDay = null;
    render();
  }

  void weightDialog(Store.Record existing, LocalDate initialDate) {
    if (store.cats.isEmpty()) {
      toast("先添加宠物，再记录体重");
      catDialog(null);
      return;
    }
    LinearLayout f = form();
    String[] names = new String[store.cats.size()], ids = new String[names.length];
    int selected = 0;
    for (int i = 0; i < names.length; i++) {
      Store.Cat cat = store.cats.get(i);
      names[i] = cat.name + " · " + cat.species;
      ids[i] = cat.id;
      if (cat.id.equals(existing == null ? recordPetFilter : existing.catId)) selected = i;
    }
    Spinner pet = spinner(f, "所属宠物", names, selected);
    LocalDate[] date = {existing == null ? initialDate : existing.date};
    Store.Record initial = existing == null ? store.weightOn(ids[selected], date[0]) : existing;
    EditText kg =
        field(f, "体重（kg）", initial == null ? "" : Care.kilograms(initial.weightKg), false);
    kg.setInputType(
        android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
    kg.setHint("例如 4.25");
    EditText note = field(f, "体重备注（可选）", initial == null ? "" : initial.note, false);
    Runnable prefill =
        () -> {
          if (existing != null) return;
          Store.Record found = store.weightOn(ids[pet.getSelectedItemPosition()], date[0]);
          kg.setText(found == null ? "" : Care.kilograms(found.weightKg));
          note.setText(found == null ? "" : found.note);
        };
    dateField(f, "称重日期", date, changed -> prefill.run());
    pet.setOnItemSelectedListener(
        new AdapterView.OnItemSelectedListener() {
          public void onNothingSelected(AdapterView<?> parent) {}

          public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            prefill.run();
          }
        });
    f.addView(text("同一宠物同一天再次保存会更新当天体重。最新称重同步到宠物档案，不改变照护计划。", 12, MUTED, false));
    recordEditor =
        dialog(
            existing == null ? "记录体重" : "编辑体重",
            f,
            "保存体重",
            () -> {
              double value;
              try {
                value = Double.parseDouble(kg.getText().toString().trim());
              } catch (NumberFormatException e) {
                toast("请填写有效的 kg 体重数值");
                return false;
              }
              try {
                store.recordWeight(
                    existing == null ? null : existing.id,
                    ids[pet.getSelectedItemPosition()],
                    date[0],
                    value,
                    note.getText().toString().trim());
                recordMonth = YearMonth.from(date[0]);
                recordDay = date[0];
                render();
                toast("体重已保存");
                return true;
              } catch (IllegalArgumentException | IllegalStateException e) {
                toast(e.getMessage());
                return false;
              }
            });
  }

  void weightDetails(String id) {
    store = new Store(this);
    Store.Record record = store.record(id);
    if (record == null) {
      toast("记录已不存在");
      render();
      return;
    }
    Store.Cat pet = store.cat(record.catId);
    LinearLayout f = form();
    LinearLayout heading = row();
    avatar(heading, pet, 52);
    TextView name = text(pet == null ? "宠物" : pet.name, 20, INK, true);
    name.setPadding(dp(12), 0, 0, 0);
    weighted(heading, name);
    f.addView(heading);
    space(f, 20);
    f.addView(text(Care.kilograms(record.weightKg) + " kg", 28, Care.color(Care.WEIGHT), true));
    f.addView(text(record.date.toString(), 15, MUTED, false));
    space(f, 15);
    f.addView(text(record.note.isEmpty() ? "未填写备注" : record.note, 15, INK, false));
    recordDetails =
        new AlertDialog.Builder(this)
            .setTitle("体重记录")
            .setView(wrap(f))
            .setNegativeButton("关闭", null)
            .setPositiveButton("编辑体重", (d, w) -> weightDialog(record, record.date))
            .setNeutralButton("删除记录", (d, w) -> confirmDeleteRecord(id))
            .show();
  }

  public void handle_history_35(String value) {
    this.recordPetFilter = value;
    render();
  }

  public void handle_history_36(String value) {
    this.recordTypeFilter = value;
    render();
  }

  void recordCard(final Store.Record rec) {
    Store.Cat pet = this.store.cat(rec.catId);
    LinearLayout card = card(this.body, -1);
    LinearLayout line = row();
    LinearLayout date = vertical();
    date.setGravity(17);
    date.addView(
        text(
            String.format(Locale.CHINA, "%02d", Integer.valueOf(rec.date.getDayOfMonth())),
            22,
            Care.color(rec.type),
            true));
    date.addView(
        text(
            rec.date.format(DateTimeFormatter.ofPattern("EEE", Locale.CHINA)),
            11,
            -5661036,
            false));
    line.addView(date, new LinearLayout.LayoutParams(dp(38.0f), -2));
    gap(line, 9);
    avatar(line, pet, 36);
    gap(line, 10);
    LinearLayout names = vertical();
    names.addView(limited(Care.title(rec), 16, INK, true, 2));
    String summary =
        (pet == null ? "已删除宠物" : pet.name)
            + (rec.dose.isEmpty() ? "" : " · " + rec.dose)
            + (rec.note.isEmpty() ? "" : " · " + rec.note);
    names.addView(limited(summary, 12, MUTED, false, 2));
    weighted(line, names);
    gap(line, 8);
    line.addView(categoryBadge(rec.type, false));
    card.addView(line);
    card.setTag("record:" + rec.id);
    card.setContentDescription(
        (pet == null ? "宠物" : pet.name) + " " + rec.date + " " + Care.title(rec));
    card.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_recordCard_38(rec, view);
          }
        });
  }

  public void handle_recordCard_38(Store.Record rec, View v) {
    recordDetails(rec.id);
  }

  void backupTools() {
    LinearLayout tools = card(this.body, this.PALE);
    tools.addView(text("备份与恢复", 17, this.GREEN, true));
    space(tools, 6);
    tools.addView(text("包含宠物、头像、计划、记录和提醒设置。支持旧版与 MiaoCare 参考项目的 JSON 备份。", 12, MUTED, false));
    space(tools, 12);
    LinearLayout row = row();
    weighted(
        row,
        button(
            "导入备份",
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.importBackup();
              }
            }));
    View gap = new View(this);
    row.addView(gap, new LinearLayout.LayoutParams(dp(8.0f), 1));
    weighted(
        row,
        button(
            "导出完整备份",
            true,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.exportBackup();
              }
            }));
    tools.addView(row);
  }

  void backupScreen() {
    this.body.addView(
        button(
            "‹ 返回",
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.handle_backupScreen_39();
              }
            }));
    space(this.body, 18);
    title("备份与恢复", "把珍贵的照护档案，妥善保存在自己的设备中。");
    backupTools();
    this.body.addView(
        button(
            "导出 CSV 表格",
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.export();
              }
            }));
    space(this.body, 18);
    this.body.addView(
        text(
            "完整备份使用 JSON，包含相册照片。CSV 用于查看记录，不用于恢复。导入前先预览；合并保留本机同编号数据，覆盖恢复需要再次确认。",
            14,
            MUTED,
            false));
  }

  public void handle_backupScreen_39() {
    this.backupPage = false;
    render();
  }

  void recordDetails(final String id) {
    Store.Record selected = store.record(id);
    if (selected != null && Care.WEIGHT.equals(selected.type)) {
      weightDetails(id);
      return;
    }
    this.store = new Store(this);
    Store.Record rec = this.store.record(id);
    if (rec == null) {
      toast("此记录已不存在，请刷新记录页");
      render();
      return;
    }
    Store.Cat cat = this.store.cat(rec.catId);
    LinearLayout f = form();
    LinearLayout heading = row();
    if (cat != null) {
      Avatars.Portrait avatar = new Avatars.Portrait(this, cat.avatar, cat.photo);
      heading.addView(avatar, new LinearLayout.LayoutParams(dp(56.0f), dp(56.0f)));
    }
    LinearLayout name = vertical();
    name.setPadding(dp(12.0f), 0, 0, 0);
    name.addView(text(cat == null ? "已删除宠物" : cat.name, 20, INK, true));
    name.addView(text(rec.type, 14, Care.color(rec.type), true));
    weighted(heading, name);
    f.addView(heading);
    space(f, 20);
    f.addView(text("事项", 13, MUTED, true));
    f.addView(text(Care.title(rec), 18, INK, true));
    space(f, 16);
    if (!rec.dose.isEmpty()) {
      f.addView(text("剂量 / 用量", 13, MUTED, true));
      f.addView(text(rec.dose, 16, INK, false));
      space(f, 16);
    }
    f.addView(text("实际照护日期", 13, MUTED, true));
    f.addView(text(rec.date.toString(), 18, INK, true));
    space(f, 18);
    f.addView(text("药品名称", 13, MUTED, true));
    f.addView(text(rec.medicine.isEmpty() ? "未填写" : rec.medicine, 16, INK, false));
    space(f, 18);
    f.addView(text("备注", 13, MUTED, true));
    f.addView(text(rec.note.isEmpty() ? "未填写" : rec.note, 16, INK, false));
    this.recordDetails =
        new AlertDialog.Builder(this)
            .setTitle("照护记录详情")
            .setView(wrap(f))
            .setNegativeButton("关闭", (DialogInterface.OnClickListener) null)
            .setPositiveButton(
                "编辑记录",
                new DialogInterface.OnClickListener() {
                  @Override // android.content.DialogInterface.OnClickListener
                  public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.handle_recordDetails_40(id, dialogInterface, i);
                  }
                })
            .setNeutralButton(
                "删除记录",
                new DialogInterface.OnClickListener() {
                  @Override // android.content.DialogInterface.OnClickListener
                  public final void onClick(DialogInterface dialogInterface, int i) {
                    MainActivity.this.handle_recordDetails_41(id, dialogInterface, i);
                  }
                })
            .create();
    this.recordDetails.show();
  }

  public void handle_recordDetails_40(String id, DialogInterface d, int w) {
    editRecordDialog(id);
  }

  public void handle_recordDetails_41(String id, DialogInterface d, int w) {
    confirmDeleteRecord(id);
  }

  void confirmDeleteRecord(final String id) {
    Store current = new Store(this);
    Store.Record rec = current.record(id);
    if (rec == null) {
      toast("记录已不存在");
    } else {
      Store.Cat cat = current.cat(rec.catId);
      new AlertDialog.Builder(this)
          .setTitle("删除这条照护记录？")
          .setMessage(
              (cat == null ? "宠物" : cat.name)
                  + " · "
                  + rec.type
                  + " · "
                  + rec.date
                  + "\n\n仅删除这条历史记录，不调整现有照护计划和下次提醒。删除后无法撤销。")
          .setNegativeButton("保留记录", (DialogInterface.OnClickListener) null)
          .setPositiveButton(
              "确认删除",
              new DialogInterface.OnClickListener() {
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                  MainActivity.this.handle_confirmDeleteRecord_42(id, dialogInterface, i);
                }
              })
          .show();
    }
  }

  public void handle_confirmDeleteRecord_42(String id, DialogInterface d, int w) {
    try {
      Store latest = new Store(this);
      latest.deleteRecord(id);
      this.store = latest;
      if (this.recordEditor != null) {
        this.recordEditor.dismiss();
      }
      render();
      toast("记录已删除");
    } catch (IllegalArgumentException | IllegalStateException e) {
      toast(e.getMessage());
    }
  }

  void editRecordDialog(final String id) {
    Store.Record selectedRecord = store.record(id);
    if (selectedRecord != null && Care.WEIGHT.equals(selectedRecord.type)) {
      weightDialog(selectedRecord, selectedRecord.date);
      return;
    }
    this.store = new Store(this);
    Store.Record rec = this.store.record(id);
    if (rec == null || this.store.cats.isEmpty()) {
      toast("记录或所属宠物已不存在");
      return;
    }
    LinearLayout f = form();
    String[] names = new String[this.store.cats.size()];
    final String[] catIds = new String[this.store.cats.size()];
    int selected = 0;
    for (int i = 0; i < names.length; i++) {
      Store.Cat cat = this.store.cats.get(i);
      names[i] = cat.name;
      catIds[i] = cat.id;
      if (cat.id.equals(rec.catId)) {
        selected = i;
      }
    }
    final Spinner cat2 = spinner(f, "所属宠物", names, selected);
    final String[] types = Care.TYPES;
    final Spinner type = spinner(f, "照护类别", types, Care.index(types, rec.type));
    final LocalDate[] date = {rec.date};
    dateField(f, "实际照护日期", date);
    final EditText medicine = field(f, "药品名称（可选）", rec.medicine, false);
    final EditText note = field(f, "备注（可选）", rec.note, false);
    note.setSingleLine(false);
    note.setInputType(131073);
    note.setMinLines(2);
    note.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(96.0f)));
    final EditText recordTitle = field(f, "事项名称（可选）", rec.title, false);
    final EditText recordDose = field(f, "剂量 / 用量（可选）", rec.dose, false);
    final CheckBox sync = new CheckBox(this);
    sync.setText("同时更新所选宠物此类型的照护计划");
    sync.setTextColor(this.GREEN);
    sync.setChecked(false);
    f.addView(sync);
    space(f, 8);
    f.addView(text("默认只更正历史记录。勾选同步后，下一次日期按本次填写的实际日期加上计划周期计算，保存前会再次确认。", 12, MUTED, false));
    final AlertDialog[] editor = {null};
    editor[0] =
        dialog(
            "编辑照护记录",
            f,
            "保存修改",
            new Save() {
              @Override // com.miaoshou.app.MainActivity.Save
              public final boolean run() {
                return MainActivity.this.handle_editRecordDialog_44(
                    catIds,
                    cat2,
                    types,
                    type,
                    medicine,
                    note,
                    date,
                    recordTitle,
                    recordDose,
                    id,
                    sync,
                    editor);
              }
            });
    this.recordEditor = editor[0];
  }

  public boolean handle_editRecordDialog_44(
      String[] catIds,
      Spinner cat,
      String[] types,
      Spinner type,
      EditText medicine,
      EditText note,
      LocalDate[] date,
      EditText recordTitle,
      EditText recordDose,
      final String id,
      CheckBox sync,
      final AlertDialog[] editor) {
    final String chosenCat = catIds[cat.getSelectedItemPosition()];
    final String chosenType = types[type.getSelectedItemPosition()];
    final String med = medicine.getText().toString().trim();
    final String memo = note.getText().toString().trim();
    final LocalDate chosenDate = date[0];
    if (chosenDate.isAfter(LocalDate.now()) || chosenDate.isBefore(LocalDate.of(1900, 1, 1))) {
      boolean z = false;
      toast("照护日期须在 1900 年至今天之间");
      return z;
    }
    if (med.length() > 10000 || memo.length() > 10000) {
      boolean z2 = false;
      toast("药品或备注不能超过 10000 个字");
      return z2;
    }
    final String titleValue = recordTitle.getText().toString().trim();
    final String doseValue = recordDose.getText().toString().trim();
    if (titleValue.length() <= 120 && doseValue.length() <= 1000) {
      Store fresh = new Store(this);
      if (fresh.record(id) == null) {
        toast("此记录已不存在，请关闭后刷新");
        return false;
      }
      if (!sync.isChecked()) {
        return saveRecordEdit(
            id, chosenCat, chosenType, chosenDate, med, memo, false, titleValue, doseValue);
      }
      Store.Plan plan = fresh.planForRecord(fresh.record(id), chosenCat, chosenType);
      if (plan == null) {
        toast("没有唯一对应计划，请取消同步并到计划页选择具体计划");
        return false;
      }
      LocalDate proposed = Care.nextDue(plan, chosenDate);
      new AlertDialog.Builder(this)
          .setTitle("确认同步更新下次照护日期？")
          .setMessage(
              "下次日期："
                  + plan.due
                  + " → "
                  + proposed
                  + "\n计算方式："
                  + chosenDate
                  + " + "
                  + Care.period(plan).replace("每 ", "")
                  + "。\n将取消此计划的旧提醒并按新日期重新安排。")
          .setNegativeButton("返回修改", (DialogInterface.OnClickListener) null)
          .setPositiveButton(
              "确认保存并更新计划",
              new DialogInterface.OnClickListener() {
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                  MainActivity.this.handle_editRecordDialog_43(
                      id,
                      chosenCat,
                      chosenType,
                      chosenDate,
                      med,
                      memo,
                      titleValue,
                      doseValue,
                      editor,
                      dialogInterface,
                      i);
                }
              })
          .show();
      return false;
    }
    boolean z3 = false;
    toast("事项最多 120 字，用量最多 1000 字");
    return z3;
  }

  public void handle_editRecordDialog_43(
      String id,
      String chosenCat,
      String chosenType,
      LocalDate chosenDate,
      String med,
      String memo,
      String titleValue,
      String doseValue,
      AlertDialog[] editor,
      DialogInterface d,
      int w) {
    if (saveRecordEdit(
        id, chosenCat, chosenType, chosenDate, med, memo, true, titleValue, doseValue)) {
      editor[0].dismiss();
    }
  }

  boolean saveRecordEdit(
      String id,
      String catId,
      String type,
      LocalDate date,
      String medicine,
      String note,
      boolean sync,
      String title,
      String dose) {
    try {
      Store latest = new Store(this);
      latest.editRecord(id, catId, type, date, medicine, note, sync, title, dose);
      this.store = latest;
      render();
      toast(sync ? "记录已修改，下次提醒已重新安排" : "记录已修改");
      return true;
    } catch (IllegalArgumentException | IllegalStateException e) {
      toast(e.getMessage());
      return false;
    }
  }

  boolean notificationsReady() {
    return ((NotificationManager) getSystemService(NotificationManager.class))
            .areNotificationsEnabled()
        && (Build.VERSION.SDK_INT < 33
            || checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                == PackageManager.PERMISSION_GRANTED)
        && ((NotificationManager) getSystemService(NotificationManager.class))
                .getNotificationChannel(Reminders.CHANNEL)
                .getImportance()
            != 0;
  }

  void settings() {
    title("我的", this.store.cats.size() + " 只宠物 · " + this.store.records.size() + " 条记录 · 数据只存在本机");
    section(
        "宠物档案",
        "添加",
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.handle_settings_45();
          }
        });
    for (final Store.Cat pet : this.store.cats) {
      LinearLayout card = card(this.body, -1);
      LinearLayout line = row();
      avatar(line, pet, 58);
      gap(line, 14);
      LinearLayout names = vertical();
      names.addView(text(pet.name, 18, INK, true));
      names.addView(
          limited(
              pet.species + (pet.breed.isEmpty() ? "" : " · " + pet.breed) + " · " + petAge(pet),
              13,
              -5661036,
              false,
              2));
      weighted(line, names);
      gap(line, 10);
      line.addView(text("›", 26, -5068899, false));
      card.addView(line);
      card.setTag("profile-pet:" + pet.id);
      card.setOnClickListener(
          new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
              MainActivity.this.handle_settings_46(pet, view);
            }
          });
    }
    if (this.store.cats.isEmpty()) {
      quietEmpty("添加宠物，为它建立专属照护档案。");
    }
    space(this.body, 10);
    section(
        "提醒",
        "权限设置",
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.reminderOptions();
          }
        });
    LinearLayout reminders = card(this.body, -1);
    LinearLayout enabledRow =
        preferenceRow(
            reminders,
            R.drawable.ic_bell,
            "照护提醒",
            "每天定时检查到期计划",
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.reminderOptions();
              }
            },
            false);
    Switch enabled = new Switch(this);
    enabled.setContentDescription("照护提醒开关");
    enabled.setTag("reminders-enabled");
    enabled.setChecked(this.store.enabled);
    enabled.setThumbDrawable(getDrawable(R.drawable.switch_thumb));
    enabled.setTrackDrawable(getDrawable(R.drawable.switch_track));
    enabled.setThumbTintList(null);
    enabled.setTrackTintList(
        new ColorStateList(
            new int[][] {new int[] {android.R.attr.state_checked}, new int[0]},
            new int[] {this.GREEN, -2633785}));
    enabled.setSplitTrack(false);
    enabled.setSwitchMinWidth(dp(52.0f));
    enabled.setMinHeight(dp(48.0f));
    enabled.setPadding(dp(2.0f), dp(7.0f), dp(2.0f), dp(7.0f));
    enabledRow.addView(enabled);
    enabled.setOnCheckedChangeListener(
        new CompoundButton.OnCheckedChangeListener() {
          @Override // android.widget.CompoundButton.OnCheckedChangeListener
          public final void onCheckedChanged(CompoundButton compoundButton, boolean z) {
            MainActivity.this.handle_settings_47(compoundButton, z);
          }
        });
    divider(reminders);
    preferenceRow(
        reminders,
        R.drawable.ic_nav_records,
        "提醒时间",
        String.format(
            Locale.CHINA,
            "每天 %02d:%02d 检查一次",
            Integer.valueOf(this.store.hour),
            Integer.valueOf(this.store.minute)),
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.handle_settings_49();
          }
        },
        true);
    divider(reminders);
    preferenceRow(
        reminders,
        R.drawable.ic_lead,
        "默认提前提醒",
        "提前 " + this.store.defaultLead + " 天",
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.defaultLeadDialog();
          }
        },
        true);
    space(this.body, 10);
    section("外观", null, null);
    LinearLayout appearance = card(this.body, -1);
    preferenceRow(
        appearance,
        R.drawable.ic_palette,
        "主题设置",
        this.palette.name + " · " + AppPalette.ALL.length + " 种配色",
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.themeDialog();
          }
        },
        true);
    LinearLayout appearance2 = this.body;
    space(appearance2, 10);
    section("数据", null, null);
    LinearLayout data = card(this.body, -1);
    preferenceRow(
        data,
        R.drawable.ic_backup,
        "备份与恢复",
        "导出 JSON 文件，换手机也不丢",
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.handle_settings_50();
          }
        },
        true);
    divider(data);
    preferenceRow(
        data,
        R.drawable.ic_info,
        "关于喵守",
        "版本 " + BuildConfig.VERSION_NAME,
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.handle_settings_51();
          }
        },
        true);
    space(this.body, 8);
    TextView footer = text("喵守 Miao Care · 所有数据保存在本机，不上传服务器", 11, -5661036, false);
    footer.setGravity(17);
    this.body.addView(footer);
  }

  public void handle_settings_45() {
    catDialog(null);
  }

  public void handle_settings_46(Store.Cat pet, View v) {
    this.selectedPet = pet.id;
    render();
  }

  public void handle_settings_47(CompoundButton v, boolean on) {
    this.store.enabled = on;
    if (!on) {
      for (Store.Plan p : this.store.plans) {
        Reminders.clear(this, p);
      }
    }
    refresh();
  }

  public void handle_settings_49() {
    new TimePickerDialog(
            this,
            new TimePickerDialog.OnTimeSetListener() {
              @Override // android.app.TimePickerDialog.OnTimeSetListener
              public final void onTimeSet(TimePicker timePicker, int i, int i2) {
                MainActivity.this.handle_settings_48(timePicker, i, i2);
              }
            },
            this.store.hour,
            this.store.minute,
            true)
        .show();
  }

  public void handle_settings_48(TimePicker v, int h, int m) {
    this.store.hour = h;
    this.store.minute = m;
    refresh();
  }

  public void handle_settings_50() {
    this.backupPage = true;
    render();
  }

  public void handle_settings_51() {
    new AlertDialog.Builder(this)
        .setTitle("喵守 Miao Care")
        .setMessage(
            "版本 " + BuildConfig.VERSION_NAME + "\n宠物健康档案与照护提醒\n\n所有数据保存在本机，不上传服务器。照护周期与剂量请遵循兽医建议。")
        .setPositiveButton("知道了", (DialogInterface.OnClickListener) null)
        .show();
  }

  LinearLayout preferenceRow(
      LinearLayout linearLayout,
      int iconId,
      String title,
      String detail,
      final Runnable click,
      boolean arrow) {
    LinearLayout line = row();
    ImageView icon = new ImageView(this);
    icon.setImageResource(iconId);
    icon.setColorFilter(this.GREEN);
    icon.setPadding(dp(12.0f), dp(12.0f), dp(12.0f), dp(12.0f));
    icon.setBackground(bg(this.BG, 13));
    line.addView(icon, new LinearLayout.LayoutParams(dp(44.0f), dp(44.0f)));
    gap(line, 14);
    LinearLayout names = vertical();
    names.addView(text(title, 17, INK, true));
    names.addView(text(detail, 13, -5661036, false));
    weighted(line, names);
    if (arrow) {
      gap(line, 8);
      line.addView(text("›", 26, -5068899, false));
    }
    line.setTag("setting:" + title);
    line.setMinimumHeight(dp(48.0f));
    line.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            click.run();
          }
        });
    linearLayout.addView(line);
    return line;
  }

  void themeDialog() {
    LinearLayout form = form();
    form.addView(text("选择喜欢的配色，立即应用并自动保存。", 13, MUTED, false));
    space(form, 18);
    final AlertDialog picker =
        new AlertDialog.Builder(this)
            .setTitle("主题设置")
            .setView(wrap(form))
            .setNegativeButton("关闭", (DialogInterface.OnClickListener) null)
            .create();
    for (int i = 0; i < AppPalette.ALL.length; i += 2) {
      LinearLayout line = row();
      for (int j = i; j < Math.min(i + 2, AppPalette.ALL.length); j++) {
        final AppPalette option = AppPalette.ALL[j];
        boolean selected = option.id.equals(this.store.theme);
        LinearLayout tile = vertical();
        tile.setGravity(16);
        tile.setPadding(dp(10.0f), dp(14.0f), dp(10.0f), dp(14.0f));
        GradientDrawable shape = bg(option.background, 16);
        shape.setStroke(dp(selected ? 2.0f : 1.0f), selected ? option.primary : option.border);
        tile.setBackground(shape);
        LinearLayout name = row();
        View swatch = new View(this);
        swatch.setBackground(bg(option.primary, 16));
        name.addView(swatch, new LinearLayout.LayoutParams(dp(22.0f), dp(22.0f)));
        gap(name, 7);
        weighted(name, text(option.name, 13, INK, true));
        tile.addView(name);
        space(tile, 8);
        tile.addView(
            text(selected ? "✓ 当前使用" : "轻点使用", 11, selected ? option.primary : MUTED, selected));
        tile.setTag("theme:" + option.id);
        tile.setContentDescription(option.name + (selected ? "，当前主题" : "，选择主题"));
        tile.setOnClickListener(
            new View.OnClickListener() {
              @Override // android.view.View.OnClickListener
              public final void onClick(View view) {
                MainActivity.this.handle_themeDialog_53(option, picker, view);
              }
            });
        weighted(line, tile);
        if (j == i) {
          gap(line, 10);
        }
      }
      form.addView(line);
      space(form, 10);
    }
    picker.show();
  }

  public void handle_themeDialog_53(AppPalette option, AlertDialog picker, View v) {
    this.store.theme = option.id;
    this.store.save();
    picker.dismiss();
    render();
    toast("已切换为" + option.name);
  }

  void defaultLeadDialog() {
    LinearLayout form = form();
    final EditText lead = field(form, "提前天数", "" + this.store.defaultLead, true);
    form.addView(text("应用于以后新建的计划。已有计划可在各自的编辑页面调整。", 13, MUTED, false));
    dialog(
        "默认提前提醒",
        form,
        "保存",
        new Save() {
          @Override // com.miaoshou.app.MainActivity.Save
          public final boolean run() {
            return MainActivity.this.handle_defaultLeadDialog_54(lead);
          }
        });
  }

  public boolean handle_defaultLeadDialog_54(EditText lead) throws NumberFormatException {
    try {
      int value = Integer.parseInt(lead.getText().toString().trim());
      if (value < 0 || value > 365) {
        throw new NumberFormatException();
      }
      this.store.defaultLead = value;
      refresh();
      return true;
    } catch (NumberFormatException e) {
      toast("请填写 0–365 天");
      return false;
    }
  }

  void reminderOptions() {
    boolean exact =
        Build.VERSION.SDK_INT < 31
            || ((AlarmManager) getSystemService(AlarmManager.class)).canScheduleExactAlarms();
    String[] items = new String[3];
    items[0] = "通知权限 · " + (notificationsReady() ? "已开启" : "需要开启");
    items[1] = "准时提醒 · " + (exact ? "已允许" : "尚未允许");
    items[2] = "发送测试通知";
    new AlertDialog.Builder(this)
        .setTitle("提醒设置")
        .setItems(
            items,
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.handle_reminderOptions_55(dialogInterface, i);
              }
            })
        .setNeutralButton(
            "后台提醒说明",
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.handle_reminderOptions_56(dialogInterface, i);
              }
            })
        .setNegativeButton("关闭", (DialogInterface.OnClickListener) null)
        .show();
  }

  public void handle_reminderOptions_55(DialogInterface d, int which) {
    if (which != 0) {
      if (which == 1) {
        if (Build.VERSION.SDK_INT >= 31) {
          launch(
              new Intent(
                  "android.settings.REQUEST_SCHEDULE_EXACT_ALARM",
                  Uri.parse("package:" + getPackageName())));
          return;
        } else {
          toast("当前系统已支持准时提醒");
          return;
        }
      }
      if (!notificationsReady()) {
        notificationSettings();
        return;
      } else if (this.store.plans.isEmpty()) {
        toast("请先添加一个照护计划");
        return;
      } else {
        Reminders.notify(this, this.store, this.store.plans.get(0));
        toast("已发送测试通知");
        return;
      }
    }
    notificationSettings();
  }

  public void handle_reminderOptions_56(DialogInterface d, int w) {
    new AlertDialog.Builder(this)
        .setTitle("让提醒按时送达")
        .setMessage(
            "进入各计划的提前提醒窗口后，每天检查并提醒，记录完成后推进下次日期。\n\n"
                + "请允许通知与闹钟权限，以及系统设置中的自启动、后台运行。省电模式可能延迟普通定时提醒；强行停止后需重新打开应用恢复。")
        .setPositiveButton("知道了", (DialogInterface.OnClickListener) null)
        .show();
  }

  void launch(Intent i) {
    try {
      startActivity(i);
    } catch (ActivityNotFoundException e) {
      toast("此手机没有对应设置入口，请前往系统应用设置");
    }
  }

  void notificationSettings() {
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
            != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 101);
    } else {
      launch(
          new Intent("android.settings.CHANNEL_NOTIFICATION_SETTINGS")
              .putExtra("android.provider.extra.APP_PACKAGE", getPackageName())
              .putExtra("android.provider.extra.CHANNEL_ID", Reminders.CHANNEL));
    }
  }

  @Override // android.app.Activity
  public void onRequestPermissionsResult(int request, String[] p, int[] results) {
    super.onRequestPermissionsResult(request, p, results);
    if (request == 101) {
      render();
      if (results.length > 0 && results[0] != 0) {
        launch(
            new Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                .putExtra("android.provider.extra.APP_PACKAGE", getPackageName()));
      }
    }
  }

  void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_LONG).show();
  }

  LinearLayout form() {
    LinearLayout l = vertical();
    l.setPadding(dp(24.0f), dp(8.0f), dp(24.0f), dp(16.0f));
    return l;
  }

  ScrollView wrap(LinearLayout l) {
    ScrollView s = new ScrollView(this);
    s.addView(l);
    return s;
  }

  EditText field(LinearLayout f, String label, String value, boolean number) {
    f.addView(text(label, 13, MUTED, true));
    EditText e = new EditText(this);
    e.setText(value);
    e.setTag("field:" + label);
    e.setTextSize(16.0f);
    e.setSingleLine(true);
    e.setInputType(number ? 2 : 1);
    e.setPadding(dp(12.0f), dp(10.0f), dp(12.0f), dp(10.0f));
    e.setBackground(bg(this.BG, 12));
    f.addView(e, new LinearLayout.LayoutParams(-1, dp(52.0f)));
    space(f, 14);
    return e;
  }

  static void handle_dateField_57(LocalDate date) {}

  TextView dateField(LinearLayout f, String label, LocalDate[] value) {
    return dateField(
        f,
        label,
        value,
        new Consumer() {
          @Override // java.util.function.Consumer
          public final void accept(Object obj) {
            MainActivity.handle_dateField_57((LocalDate) obj);
          }
        });
  }

  TextView dateField(
      LinearLayout f, String label, final LocalDate[] value, final Consumer<LocalDate> changed) {
    f.addView(text(label, 13, MUTED, true));
    final TextView t =
        button(
            value[0].toString(),
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.handle_dateField_59(value);
              }
            });
    t.setOnClickListener(
        new View.OnClickListener() {
          @Override // android.view.View.OnClickListener
          public final void onClick(View view) {
            MainActivity.this.handle_dateField_61(value, t, changed, view);
          }
        });
    t.setTag("date:" + label);
    f.addView(t);
    space(f, 16);
    return t;
  }

  public void handle_dateField_59(final LocalDate[] value) {
    new DatePickerDialog(
            this,
            new DatePickerDialog.OnDateSetListener() {
              @Override // android.app.DatePickerDialog.OnDateSetListener
              public final void onDateSet(DatePicker datePicker, int i, int i2, int i3) {
                MainActivity.handle_dateField_58(value, datePicker, i, i2, i3);
              }
            },
            value[0].getYear(),
            value[0].getMonthValue() - 1,
            value[0].getDayOfMonth())
        .show();
  }

  static void handle_dateField_58(LocalDate[] value, DatePicker v, int y, int m, int d) {
    value[0] = LocalDate.of(y, m + 1, d);
  }

  public void handle_dateField_61(
      final LocalDate[] value, final TextView t, final Consumer changed, View v) {
    DatePickerDialog picker =
        new DatePickerDialog(
            this,
            new DatePickerDialog.OnDateSetListener() {
              @Override // android.app.DatePickerDialog.OnDateSetListener
              public final void onDateSet(DatePicker datePicker, int i, int i2, int i3) {
                MainActivity.handle_dateField_60(value, t, changed, datePicker, i, i2, i3);
              }
            },
            value[0].getYear(),
            value[0].getMonthValue() - 1,
            value[0].getDayOfMonth());
    picker.show();
  }

  static void handle_dateField_60(
      LocalDate[] value, TextView t, Consumer changed, DatePicker view, int y, int m, int d) {
    value[0] = LocalDate.of(y, m + 1, d);
    t.setText(value[0].toString());
    changed.accept(value[0]);
  }

  Spinner spinner(LinearLayout linearLayout, String label, String[] values, int selected) {
    linearLayout.addView(text(label, 13, MUTED, true));
    Spinner s = new Spinner(this);
    ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
    a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    s.setAdapter((SpinnerAdapter) a);
    s.setSelection(selected);
    linearLayout.addView(s, new LinearLayout.LayoutParams(-1, dp(52.0f)));
    space(linearLayout, 12);
    return s;
  }

  AlertDialog dialog(String title, LinearLayout f, String action, final Save save) {
    final AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setView(wrap(f))
            .setNegativeButton("取消", (DialogInterface.OnClickListener) null)
            .setPositiveButton(action, (DialogInterface.OnClickListener) null)
            .create();
    d.show();
    d.getButton(-1)
        .setOnClickListener(
            new View.OnClickListener() {
              @Override // android.view.View.OnClickListener
              public final void onClick(View view) {
                MainActivity.handle_dialog_62(save, d, view);
              }
            });
    return d;
  }

  static void handle_dialog_62(Save save, AlertDialog d, View x) {
    if (save.run()) {
      d.dismiss();
    }
  }

  public void catDialog(final Store.Cat cat) {
    LinearLayout f = form();
    final EditorDraft draft = new EditorDraft();
    draft.catId = cat == null ? null : cat.id;
    draft.avatar = cat == null ? Avatars.DEFAULT : cat.avatar;
    draft.photo = cat == null ? "" : cat.photo;
    this.editorDraft = draft;
    LinearLayout hero = vertical();
    hero.setGravity(1);
    draft.preview = new Avatars.Portrait(this, draft.avatar, draft.photo);
    hero.addView(draft.preview, new LinearLayout.LayoutParams(dp(90.0f), dp(90.0f)));
    space(hero, 8);
    draft.avatarLabel = text("", 13, this.GREEN, true);
    hero.addView(draft.avatarLabel);
    draft.portrait();
    f.addView(hero);
    space(f, 12);
    f.addView(
        button(
            "从相册选择照片",
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.pickPhoto();
              }
            }));
    space(f, 8);
    f.addView(
        button(
            "选择卡通头像",
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.chooseCartoon(draft);
              }
            }));
    space(f, 20);
    final EditText name = field(f, "宠物名字", cat == null ? "" : cat.name, false);
    name.setHint("给它一个温柔的名字");
    draft.name = name;
    draft.species =
        spinner(f, "宠物种类", Care.SPECIES, cat == null ? 0 : Care.index(Care.SPECIES, cat.species));
    draft.species.setOnItemSelectedListener(
        new AdapterView.OnItemSelectedListener() {
          @Override // android.widget.AdapterView.OnItemSelectedListener
          public void onNothingSelected(AdapterView<?> parent) {}

          @Override // android.widget.AdapterView.OnItemSelectedListener
          public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            String kind = Care.SPECIES[position];
            if (draft.photo.isEmpty() && !Avatars.breed(draft.avatar).species.equals(kind)) {
              draft.avatar = Avatars.defaultFor(kind);
              draft.portrait();
            }
          }
        });
    draft.breed = field(f, "品种（可选）", cat == null ? "" : cat.breed, false);
    draft.breed.setHint("例如：布偶 / 金毛 / 荷兰垂耳兔");
    final LocalDate[] birth = new LocalDate[1];
    birth[0] = cat == null ? LocalDate.now().minusYears(1L) : cat.birthday;
    draft.birth = birth;
    draft.birthView = dateField(f, "生日", birth);
    draft.birthdayKnown = new CheckBox(this);
    draft.birthdayKnown.setText("填写生日并自动计算年龄");
    draft.birthdayKnown.setChecked(cat == null || cat.birthdayKnown);
    f.addView(draft.birthdayKnown);
    space(f, 8);
    f.addView(
        button(
            "按年龄估算生日",
            false,
            new Runnable() {
              @Override // java.lang.Runnable
              public final void run() {
                MainActivity.this.handle_catDialog_65(birth, draft);
              }
            }));
    space(f, 16);
    int i = cat == null ? 0 : 2;
    String[] strArr = {"未知", "母", "公"};
    if (cat != null) {
      if (cat.sex.equals("妹妹")) {
        i = 1;
      } else if (!cat.sex.equals("弟弟")) {
        i = 0;
      }
    }
    final Spinner sex = spinner(f, "性别", strArr, i);
    draft.sex = sex;
    draft.weight =
        field(
            f,
            "体重 kg（可选）",
            (cat == null || cat.weight == 0.0d) ? "" : String.valueOf(cat.weight),
            false);
    draft.weight.setInputType(8194);
    draft.weight.setHint("例如：4.5");
    draft.neutered = new CheckBox(this);
    draft.neutered.setText("已绝育");
    draft.neutered.setChecked(cat != null && cat.neutered);
    f.addView(draft.neutered);
    space(f, 12);
    draft.note = field(f, "档案备注（可选）", cat != null ? cat.note : "", false);
    if (cat != null) {
      space(f, 12);
      f.addView(
          button(
              "删除宠物档案",
              false,
              new Runnable() {
                @Override // java.lang.Runnable
                public final void run() {
                  MainActivity.this.handle_catDialog_68(cat);
                }
              }));
    }
    this.catEditor =
        dialog(
            cat == null ? "添加宠物" : "编辑宠物档案",
            f,
            "保存档案",
            new Save() {
              @Override // com.miaoshou.app.MainActivity.Save
              public final boolean run() {
                return MainActivity.this.handle_catDialog_69(name, draft, birth, cat, sex);
              }
            });
    this.catEditor.setOnDismissListener(
        new DialogInterface.OnDismissListener() {
          @Override // android.content.DialogInterface.OnDismissListener
          public final void onDismiss(DialogInterface dialogInterface) {
            MainActivity.this.handle_catDialog_70(draft, dialogInterface);
          }
        });
  }

  public void handle_catDialog_65(final LocalDate[] birth, final EditorDraft draft) {
    LinearLayout age = form();
    final EditText years = field(age, "年龄 · 岁", "0", true);
    final EditText months = field(age, "另加 · 月（0–11）", "0", true);
    dialog(
        "填写当前年龄",
        age,
        "使用这个年龄",
        new Save() {
          @Override // com.miaoshou.app.MainActivity.Save
          public final boolean run() {
            return MainActivity.this.handle_catDialog_64(years, months, birth, draft);
          }
        });
  }

  public boolean handle_catDialog_64(
      EditText years, EditText months, LocalDate[] birth, EditorDraft draft)
      throws NumberFormatException {
    try {
      int y = Integer.parseInt(years.getText().toString());
      int m = Integer.parseInt(months.getText().toString());
      if (y >= 0 && y <= 100 && m >= 0 && m <= 11) {
        birth[0] = LocalDate.now().minusYears(y).minusMonths(m);
        draft.birthView.setText(birth[0].toString());
        draft.birthdayKnown.setChecked(true);
        return true;
      }
      throw new IllegalArgumentException();
    } catch (Exception e) {
      toast("请填写 0–100 岁、0–11 个月");
      return false;
    }
  }

  public void handle_catDialog_68(final Store.Cat cat) {
    new AlertDialog.Builder(this)
        .setTitle("删除 " + cat.name + "？")
        .setMessage("将同时删除它的照护计划与记录，无法撤销。建议先导出备份。")
        .setNegativeButton("保留", (DialogInterface.OnClickListener) null)
        .setPositiveButton(
            "删除档案",
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.handle_catDialog_67(cat, dialogInterface, i);
              }
            })
        .show();
  }

  public void handle_catDialog_67(final Store.Cat cat, DialogInterface d, int w) {
    Iterator it = new ArrayList(this.store.plans).iterator();
    while (it.hasNext()) {
      Store.Plan p = (Store.Plan) it.next();
      if (p.catId.equals(cat.id)) {
        Reminders.clear(this, p);
        this.store.plans.remove(p);
      }
    }
    this.store.records.removeIf(
        new Predicate() {
          @Override // java.util.function.Predicate
          public final boolean test(Object obj) {
            return ((Store.Record) obj).catId.equals(cat.id);
          }
        });
    this.store.cats.remove(cat);
    refresh();
    this.catEditor.dismiss();
  }

  public boolean handle_catDialog_69(
      EditText name, EditorDraft draft, LocalDate[] birth, Store.Cat cat, Spinner sex)
      throws NumberFormatException {
    String n = name.getText().toString().trim();
    if (n.isEmpty() || n.length() > 30) {
      toast("名字请填写 1–30 个字");
      return false;
    }
    if (draft.birthdayKnown.isChecked()
        && (birth[0].isAfter(LocalDate.now()) || birth[0].isBefore(LocalDate.of(1900, 1, 1)))) {
      toast("请填写 1900 年至今天之间的生日");
      return false;
    }
    double weight = 0.0d;
    try {
      String input = draft.weight.getText().toString().trim();
      if (!input.isEmpty()) {
        weight = Double.parseDouble(input);
        if (!Double.isFinite(weight) || weight <= 0.0d || weight > 1000.0d) {
          throw new IllegalArgumentException();
        }
      }
      if (draft.breed.length() > 120 || draft.note.length() > 10000) {
        toast("品种最多 120 字，备注最多 10000 字");
        return false;
      }
      Store.Cat target = cat;
      if (target == null) {
        target = new Store.Cat(n, birth[0], "未设置");
        this.store.cats.add(target);
      }
      target.name = n;
      target.birthday = birth[0];
      target.sex = new String[] {"未设置", "妹妹", "弟弟"}[sex.getSelectedItemPosition()];
      target.avatar = draft.avatar;
      target.photo = draft.photo;
      target.species = Care.SPECIES[draft.species.getSelectedItemPosition()];
      target.breed = draft.breed.getText().toString().trim();
      target.weight = weight;
      target.neutered = draft.neutered.isChecked();
      target.note = draft.note.getText().toString().trim();
      target.birthdayKnown = draft.birthdayKnown.isChecked();
      refresh();
      return true;
    } catch (Exception e) {
      toast("体重请填写 0–1000 kg 之间的有效数字，或留空");
      return false;
    }
  }

  public void handle_catDialog_70(EditorDraft draft, DialogInterface d) {
    if (this.editorDraft == draft) {
      this.editorDraft = null;
    }
  }

  void planDialog(final Store.Plan plan, Store.Cat preset) {
    AlertDialog alertDialog;
    String str;
    EditText title;
    int iIndex;
    if (this.store.cats.isEmpty()) {
      toast("先添加宠物，再安排照护计划");
      catDialog(null);
      return;
    }
    LinearLayout f = form();
    String[] names = new String[this.store.cats.size()];
    final String[] ids = new String[names.length];
    int selected = 0;
    for (int i = 0; i < names.length; i++) {
      Store.Cat pet = this.store.cats.get(i);
      names[i] = pet.name + " · " + pet.species;
      ids[i] = pet.id;
      if ((plan != null && plan.catId.equals(pet.id))
          || (preset != null && preset.id.equals(pet.id))) {
        selected = i;
      }
    }
    final Spinner pet2 = spinner(f, "所属宠物", names, selected);
    final Spinner type =
        spinner(f, "照护类别", Care.TYPES, plan == null ? 0 : Care.index(Care.TYPES, plan.type));
    EditText title2 = field(f, "事项名称（可选）", plan == null ? "" : plan.title, false);
    title2.setHint("例如：狂犬疫苗 / 皮肤用药 / 年度体检");
    final LocalDate[] due = new LocalDate[1];
    due[0] = plan == null ? LocalDate.now() : plan.due;
    final boolean[] manualDue = {false};
    final boolean[] recompute = {false};
    final LocalDate[] origin = new LocalDate[1];
    origin[0] = plan == null ? null : this.store.cycleStart(plan);
    if (plan == null) {
      str = "首次到期日期由你设置，完成后按重复周期继续安排。";
      alertDialog = null;
    } else {
      alertDialog = null;
      str = "当前周期起点：" + origin[0] + "，修改周期会同步计算到期日。";
    }
    final TextView scheduleHint = text(str, 12, MUTED, false);
    final TextView dueView =
        dateField(
            f,
            "下一次到期日期",
            due,
            new Consumer() {
              @Override // java.util.function.Consumer
              public final void accept(Object obj) {
                MainActivity.this.handle_planDialog_71(manualDue, scheduleHint, (LocalDate) obj);
              }
            });
    final EditText amount =
        field(f, "重复周期", plan == null ? "1" : String.valueOf(Care.value(plan)), true);
    String[] strArr = Care.UNITS;
    if (plan == null) {
      title = title2;
      iIndex = 2;
    } else {
      title = title2;
      iIndex = Care.index(Care.UNITS, plan.unit);
    }
    final Spinner unit = spinner(f, "周期单位", strArr, iIndex);
    scheduleHint.setTag("schedule-preview");
    f.addView(scheduleHint);
    space(f, 14);
    final Runnable updateDue =
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() throws NumberFormatException {
            MainActivity.this.handle_planDialog_72(
                plan, manualDue, amount, unit, due, recompute, origin, dueView, scheduleHint);
          }
        };
    amount.addTextChangedListener(
        new TextWatcher() {
          @Override // android.text.TextWatcher
          public void beforeTextChanged(CharSequence value, int start, int count, int after) {}

          @Override // android.text.TextWatcher
          public void onTextChanged(CharSequence value, int start, int before, int count) {
            updateDue.run();
          }

          @Override // android.text.TextWatcher
          public void afterTextChanged(Editable value) {}
        });
    unit.setOnItemSelectedListener(
        new AdapterView.OnItemSelectedListener() {
          @Override // android.widget.AdapterView.OnItemSelectedListener
          public void onNothingSelected(AdapterView<?> parent) {}

          @Override // android.widget.AdapterView.OnItemSelectedListener
          public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            updateDue.run();
          }
        });
    if (plan != null) {
      dateField(
          f,
          "本周期起点（可按实际照护日期更正）",
          origin,
          new Consumer() {
            @Override // java.util.function.Consumer
            public final void accept(Object obj) {
              MainActivity.handle_planDialog_73(recompute, manualDue, updateDue, (LocalDate) obj);
            }
          });
      f.addView(
          textAction(
              "按起点重新计算到期日",
              new Runnable() {
                @Override // java.lang.Runnable
                public final void run() {
                  MainActivity.handle_planDialog_74(recompute, manualDue, updateDue);
                }
              }));
      space(f, 10);
    }
    final EditText lead =
        field(
            f, "提前几天开始提醒", String.valueOf(plan == null ? this.store.defaultLead : plan.lead), true);
    final EditText dose = field(f, "常用剂量 / 用量（可选）", plan == null ? "" : plan.dose, false);
    final EditText note = field(f, "计划备注（可选）", plan == null ? "" : plan.note, false);
    final CheckBox active = new CheckBox(this);
    active.setText("启用此计划和提醒");
    active.setChecked(plan == null || plan.active);
    f.addView(active);
    space(f, 12);
    f.addView(text("按天、周、月、年计算周期，月末会自动适配。进入提醒窗口后每天提醒，记录完成后推进下一次日期。", 12, MUTED, false));
    final AlertDialog[] editor = {alertDialog};
    if (plan != null) {
      space(f, 12);
      f.addView(
          button(
              "删除此计划",
              false,
              new Runnable() {
                @Override // java.lang.Runnable
                public final void run() {
                  MainActivity.this.handle_planDialog_76(plan, editor);
                }
              }));
    }
    final EditText title3 = title;
    editor[0] =
        dialog(
            plan == null ? "新建照护计划" : "编辑照护计划",
            f,
            "保存计划",
            new Save() {
              @Override // com.miaoshou.app.MainActivity.Save
              public final boolean run() {
                return MainActivity.this.handle_planDialog_77(
                    amount, lead, ids, pet2, type, title3, unit, dose, note, plan, recompute,
                    manualDue, origin, due, active);
              }
            });
  }

  public void handle_planDialog_71(boolean[] manualDue, TextView scheduleHint, LocalDate date) {
    manualDue[0] = true;
    scheduleHint.setText(getString(R.string.schedule_manual_date, new Object[] {date}));
  }

  public void handle_planDialog_72(
      Store.Plan plan,
      boolean[] manualDue,
      EditText amount,
      Spinner unit,
      LocalDate[] due,
      boolean[] recompute,
      LocalDate[] origin,
      TextView dueView,
      TextView scheduleHint)
      throws NumberFormatException {
    LocalDate localDateAdd;
    if (plan == null || manualDue[0]) {
      return;
    }
    try {
      int value = Integer.parseInt(amount.getText().toString().trim());
      String period = Care.UNITS[unit.getSelectedItemPosition()];
      if (!recompute[0] && value == Care.value(plan) && period.equals(plan.unit)) {
        localDateAdd = plan.due;
      } else {
        localDateAdd = Care.add(origin[0], value, period);
      }
      due[0] = localDateAdd;
      dueView.setText(due[0].toString());
      scheduleHint.setText(
          getString(R.string.schedule_recalculated_date, new Object[] {origin[0], due[0]}));
    } catch (IllegalArgumentException | DateTimeException e) {
      scheduleHint.setText(R.string.schedule_invalid_period);
    }
  }

  static void handle_planDialog_73(
      boolean[] recompute, boolean[] manualDue, Runnable updateDue, LocalDate date) {
    recompute[0] = true;
    manualDue[0] = false;
    updateDue.run();
  }

  static void handle_planDialog_74(boolean[] recompute, boolean[] manualDue, Runnable updateDue) {
    recompute[0] = true;
    manualDue[0] = false;
    updateDue.run();
  }

  public void handle_planDialog_76(final Store.Plan plan, final AlertDialog[] editor) {
    new AlertDialog.Builder(this)
        .setTitle("删除照护计划？")
        .setMessage("停止此计划的提醒，保留历史记录。")
        .setNegativeButton("保留", (DialogInterface.OnClickListener) null)
        .setPositiveButton(
            "删除",
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.handle_planDialog_75(plan, editor, dialogInterface, i);
              }
            })
        .show();
  }

  public void handle_planDialog_75(
      Store.Plan plan, AlertDialog[] editor, DialogInterface d, int w) {
    Reminders.clear(this, plan);
    this.store.plans.remove(plan);
    for (Store.Record r : this.store.records) {
      if (r.planId.equals(plan.id)) {
        r.planId = "";
      }
    }
    refresh();
    editor[0].dismiss();
  }

  public boolean handle_planDialog_77(
      EditText amount,
      EditText lead,
      String[] ids,
      Spinner pet,
      Spinner type,
      EditText title,
      Spinner unit,
      EditText dose,
      EditText note,
      Store.Plan plan,
      boolean[] recompute,
      boolean[] manualDue,
      LocalDate[] origin,
      LocalDate[] due,
      CheckBox active)
      throws NumberFormatException {
    int value, advance;
    try {
      value = Integer.parseInt(amount.getText().toString().trim());
      advance = Integer.parseInt(lead.getText().toString().trim());
      if (value < 1 || value > 3650 || advance < 0 || advance > 365)
        throw new IllegalArgumentException();
    } catch (Exception e) {
      toast("周期填写 1–3650，提前提醒填写 0–365 天");
      return false;
    }
    String catId = ids[pet.getSelectedItemPosition()],
        category = Care.TYPES[type.getSelectedItemPosition()],
        name = title.getText().toString().trim(),
        period = Care.UNITS[unit.getSelectedItemPosition()],
        quantity = dose.getText().toString().trim(),
        memo = note.getText().toString().trim();
    if (name.length() > 120 || quantity.length() > 1000 || memo.length() > 10000) {
      toast("事项最多 120 字，用量 1000 字，备注 10000 字");
      return false;
    }
    for (Store.Plan other : store.plans)
      if (other != plan
          && other.catId.equals(catId)
          && other.type.equals(category)
          && Care.title(other).equals(name.isEmpty() ? category : name)) {
        toast("已有同名同类计划，请更改事项名称或编辑原计划");
        return false;
      }
    boolean periodChanged =
        plan != null && (Care.value(plan) != value || !plan.unit.equals(period));
    LocalDate next;
    try {
      next =
          (periodChanged || recompute[0]) && !manualDue[0]
              ? Care.add(origin[0], value, period)
              : due[0];
      if (next.isBefore(LocalDate.of(1900, 1, 1)) || next.isAfter(LocalDate.of(9999, 12, 31)))
        throw new IllegalArgumentException();
    } catch (IllegalArgumentException | DateTimeException e) {
      toast("计算后的到期日期须在 1900–9999 年之间，请调整周期或日期");
      return false;
    }
    Store.Plan target = plan;
    if (target == null) {
      target = new Store.Plan(catId, category, next, value, advance);
      store.plans.add(target);
    } else if (!target.catId.equals(catId)
        || !target.type.equals(category)
        || !target.due.equals(next)
        || Care.value(target) != value
        || !target.unit.equals(period)
        || target.lead != advance
        || target.active != active.isChecked()) {
      Reminders.clear(this, target);
      target.lastSent = 0;
      target.snooze = 0;
    }
    if (plan == null || manualDue[0]) target.cycleStart = Care.subtract(next, value, period);
    else if (periodChanged || recompute[0]) target.cycleStart = origin[0];
    target.catId = catId;
    target.type = category;
    target.title = name;
    target.days = value;
    target.interval = value;
    target.unit = period;
    target.due = next;
    target.lead = advance;
    target.dose = quantity;
    target.note = memo;
    target.active = active.isChecked();
    refresh();
    toast("计划已保存，下次到期：" + target.due);
    return true;
  }

  void chooseCompletion() {
    if (this.store.plans.isEmpty()) {
      manualRecord(null);
      return;
    }
    String[] items = new String[this.store.plans.size()];
    for (int i = 0; i < items.length; i++) {
      Store.Plan p = this.store.plans.get(i);
      Store.Cat pet = this.store.cat(p.catId);
      items[i] = (pet == null ? "宠物" : pet.name) + " · " + Care.title(p);
    }
    new AlertDialog.Builder(this)
        .setTitle("选择要完成的计划")
        .setItems(
            items,
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i2) {
                MainActivity.this.handle_chooseCompletion_78(dialogInterface, i2);
              }
            })
        .setNegativeButton("取消", (DialogInterface.OnClickListener) null)
        .show();
  }

  public void handle_chooseCompletion_78(DialogInterface d, int w) {
    completeDialog(this.store.plans.get(w));
  }

  void completeDialog(final Store.Plan p) {
    Store.Cat pet = this.store.cat(p.catId);
    if (pet == null) {
      return;
    }
    LinearLayout f = form();
    f.addView(text(pet.name + " · " + Care.title(p), 17, this.GREEN, true));
    space(f, 16);
    final LocalDate[] date = {LocalDate.now()};
    dateField(f, "实际完成日期", date);
    final EditText med = field(f, "药品 / 产品名称（可选）", "", false);
    final EditText dose = field(f, "本次剂量 / 用量（可选）", p.dose, false);
    final EditText note = field(f, "本次备注（可选）", "", false);
    f.addView(text("下次日期按实际完成日期 + " + Care.period(p).replace("每 ", "") + " 计算。", 13, MUTED, false));
    dialog(
        "记录一次照护",
        f,
        "确认已完成",
        new Save() {
          @Override // com.miaoshou.app.MainActivity.Save
          public final boolean run() {
            return MainActivity.this.handle_completeDialog_79(date, med, dose, note, p);
          }
        });
  }

  public boolean handle_completeDialog_79(
      LocalDate[] date, EditText med, EditText dose, EditText note, Store.Plan p) {
    if (date[0].isAfter(LocalDate.now())) {
      toast("实际完成日期不能晚于今天");
      return false;
    }
    String medicine = med.getText().toString().trim();
    String quantity = dose.getText().toString().trim();
    String memo = note.getText().toString().trim();
    if (medicine.length() <= 10000 && quantity.length() <= 1000 && memo.length() <= 10000) {
      this.store.complete(p, date[0], medicine, memo, quantity);
      render();
      toast("已记录，下次照护：" + p.due);
      return true;
    }
    toast("药品或备注最多 10000 字，用量最多 1000 字");
    return false;
  }

  public void manualRecord(Store.Cat preset) {
    if (store.cats.isEmpty()) {
      toast("请先添加宠物，再补记照护记录");
      catDialog(null);
      return;
    }
    LocalDate initial =
        tab == 2 && recordDay != null && !recordDay.isAfter(LocalDate.now())
            ? recordDay
            : LocalDate.now();
    if (tab == 2 && Care.WEIGHT.equals(recordTypeFilter)) {
      weightDialog(null, initial);
      return;
    }
    LinearLayout f = form();
    String[] names = new String[store.cats.size()], ids = new String[names.length];
    int selected = 0;
    for (int i = 0; i < names.length; i++) {
      Store.Cat pet = store.cats.get(i);
      names[i] = pet.name + " · " + pet.species;
      ids[i] = pet.id;
      if (pet.id.equals(preset == null ? recordPetFilter : preset.id)) selected = i;
    }
    Spinner pet = spinner(f, "所属宠物", names, selected);
    Spinner type =
        spinner(
            f,
            "照护类别",
            Care.TYPES,
            Care.type(recordTypeFilter) ? Care.index(Care.TYPES, recordTypeFilter) : 0);
    EditText title = field(f, "事项名称（可选）", "", false);
    LocalDate[] date = {initial};
    dateField(f, "实际完成日期", date);
    EditText medicine = field(f, "药品 / 产品（可选）", "", false),
        dose = field(f, "剂量 / 用量（可选）", "", false),
        note = field(f, "照护备注（可选）", "", false);
    f.addView(text("补记只添加历史记录，不推进现有计划。要推进计划，请在对应计划中选择“记录完成”。", 12, MUTED, false));
    dialog(
        "手动补记照护",
        f,
        "保存记录",
        () -> handle_manualRecord_80(date, title, medicine, dose, note, ids, pet, type));
  }

  public boolean handle_manualRecord_80(
      LocalDate[] date,
      EditText title,
      EditText medicine,
      EditText dose,
      EditText note,
      String[] ids,
      Spinner pet,
      Spinner type) {
    if (date[0].isAfter(LocalDate.now()) || date[0].isBefore(LocalDate.of(1900, 1, 1))) {
      toast("完成日期须在 1900 年至今天之间");
      return false;
    }
    String name = title.getText().toString().trim();
    String med = medicine.getText().toString().trim();
    String quantity = dose.getText().toString().trim();
    String memo = note.getText().toString().trim();
    if (name.length() > 120
        || med.length() > 10000
        || quantity.length() > 1000
        || memo.length() > 10000) {
      toast("事项、用量或备注过长，请精简后保存");
      return false;
    }
    Store.Record record =
        new Store.Record(
            ids[pet.getSelectedItemPosition()],
            Care.TYPES[type.getSelectedItemPosition()],
            date[0],
            med,
            memo);
    record.title = name;
    record.dose = quantity;
    this.store.records.add(0, record);
    if (tab == 2) {
      recordDay = date[0];
      recordMonth = YearMonth.from(date[0]);
    }
    refresh();
    toast("照护记录已添加");
    return true;
  }

  <T> void background(String title, Callable<T> work, Consumer<T> done) {
    background(title, work, done, () -> {});
  }

  <T> void background(String title, Callable<T> work, Consumer<T> done, Runnable finish) {
    ProgressDialog progress = ProgressDialog.show(this, "", title, true, false);
    fileDialogs.add(progress);
    fileWork.execute(
        () -> {
          try {
            T value = work.call();
            runOnUiThread(
                () -> {
                  if (isFinishing() || isDestroyed()) return;
                  progress.dismiss();
                  fileDialogs.remove(progress);
                  finish.run();
                  done.accept(value);
                });
          } catch (Exception e) {
            runOnUiThread(
                () -> {
                  if (isFinishing() || isDestroyed()) return;
                  progress.dismiss();
                  fileDialogs.remove(progress);
                  finish.run();
                  new AlertDialog.Builder(this)
                      .setTitle("操作未完成")
                      .setMessage(e.getMessage() == null ? "无法读取或保存文件，请重试。" : e.getMessage())
                      .setPositiveButton("知道了", null)
                      .show();
                });
          }
        });
  }

  void pickPhoto() {
    if (Build.VERSION.SDK_INT >= 33) {
      try {
        startActivityForResult(
            new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES)
                .setType("image/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            PHOTO);
        return;
      } catch (ActivityNotFoundException unavailable) {
      }
    }
    try {
      startActivityForResult(
          new Intent(Intent.ACTION_PICK)
              .setDataAndType(
                  android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
              .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
          PHOTO);
    } catch (ActivityNotFoundException noGallery) {
      try {
        startActivityForResult(
            new Intent(Intent.ACTION_GET_CONTENT)
                .setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            PHOTO);
      } catch (ActivityNotFoundException noProvider) {
        toast("此设备没有可用的相册应用");
      }
    }
  }

  void loadPhoto() {
    final String uri = this.pendingPhotoUri;
    this.photoLoading = true;
    final EditorDraft draft = this.editorDraft;
    background(
        "正在处理头像照片…",
        new Callable() {
          @Override // java.util.concurrent.Callable
          public final Object call() throws Exception {
            return MainActivity.this.handle_loadPhoto_85(uri);
          }
        },
        new Consumer() {
          @Override // java.util.function.Consumer
          public final void accept(Object obj) {
            MainActivity.this.handle_loadPhoto_86(draft, (String) obj);
          }
        },
        new Runnable() {
          @Override // java.lang.Runnable
          public final void run() {
            MainActivity.this.handle_loadPhoto_87(uri);
          }
        });
  }

  public String handle_loadPhoto_85(String uri) throws Exception {
    return Avatars.readPhoto(this, Uri.parse(uri));
  }

  public void handle_loadPhoto_86(EditorDraft draft, String photo) {
    if (this.editorDraft == draft) {
      draft.photo = photo;
      draft.portrait();
    }
  }

  public void handle_loadPhoto_87(String uri) {
    this.pendingPhotoUri = null;
    this.photoLoading = false;
    try {
      getContentResolver()
          .releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION);
    } catch (SecurityException e) {
    }
  }

  public void chooseCartoon(final EditorDraft draft) {
    boolean z;
    LinearLayout list = form();
    boolean z2 = false;
    list.addView(text("常见品种与花色 · 点击选择", 13, MUTED, false));
    space(list, 12);
    final AlertDialog chooser =
        new AlertDialog.Builder(this)
            .setTitle("给它选个专属头像")
            .setView(wrap(list))
            .setNegativeButton("取消", (DialogInterface.OnClickListener) null)
            .create();
    String species = Care.SPECIES[draft.species.getSelectedItemPosition()];
    ArrayList<Avatars.Breed> choices = new ArrayList<>();
    for (Avatars.Breed b : Avatars.BREEDS) {
      if (b.species.equals(species)) {
        choices.add(b);
      }
    }
    for (int start = 0; start < choices.size(); start += 3) {
      LinearLayout r = row();
      r.setGravity(48);
      int offset = 0;
      while (offset < 3) {
        int index = start + offset;
        if (index >= choices.size()) {
          weighted(r, new View(this));
          z = z2;
        } else {
          final Avatars.Breed breed = choices.get(index);
          LinearLayout item = vertical();
          item.setGravity(1);
          item.setPadding(dp(3.0f), dp(8.0f), dp(3.0f), dp(8.0f));
          if (draft.photo.isEmpty() && breed.id.equals(draft.avatar)) {
            item.setBackground(bg(this.PALE, 16));
          }
          item.addView(
              new Avatars.Portrait(this, breed.id, ""),
              new LinearLayout.LayoutParams(dp(70.0f), dp(70.0f)));
          space(item, 5);
          z = false;
          TextView label = text(breed.name, 11, INK, false);
          label.setGravity(17);
          item.addView(label);
          item.setContentDescription(breed.name + "卡通头像");
          item.setOnClickListener(
              new View.OnClickListener() {
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                  MainActivity.handle_chooseCartoon_88(draft, breed, chooser, view);
                }
              });
          weighted(r, item);
        }
        offset++;
        z2 = z;
      }
      list.addView(r);
    }
    chooser.show();
  }

  static void handle_chooseCartoon_88(
      EditorDraft draft, Avatars.Breed breed, AlertDialog chooser, View v) {
    draft.avatar = breed.id;
    draft.photo = "";
    draft.portrait();
    chooser.dismiss();
  }

  void exportBackup() {
    Intent i =
        new Intent("android.intent.action.CREATE_DOCUMENT")
            .addCategory("android.intent.category.OPENABLE")
            .setType("application/json")
            .putExtra("android.intent.extra.TITLE", "喵守完整备份-" + LocalDate.now() + ".json");
    try {
      startActivityForResult(i, EXPORT_BACKUP);
    } catch (ActivityNotFoundException e) {
      toast("此手机未提供文件保存入口");
    }
  }

  void importBackup() {
    Intent i =
        new Intent("android.intent.action.OPEN_DOCUMENT")
            .addCategory("android.intent.category.OPENABLE")
            .setType("*/*");
    try {
      startActivityForResult(i, IMPORT_BACKUP);
    } catch (ActivityNotFoundException e) {
      toast("此手机未提供文件选择入口");
    }
  }

  void previewBackup(final Store incoming) {
    String summary =
        "文件包含 "
            + incoming.cats.size()
            + " 只宠物、"
            + incoming.plans.size()
            + " 个照护计划、"
            + incoming.records.size()
            + " 条记录。\n\n"
            + "合并导入：保留本机设置；相同编号的数据保留本机版本，重复计划和记录不再添加。同名但编号不同的宠物作为新档案。\n\n"
            + "覆盖恢复：替换本机全部数据和提醒设置。CSV 表格仅供查看，导入请选择 JSON 完整备份。";
    new AlertDialog.Builder(this)
        .setTitle("备份预览")
        .setMessage(summary)
        .setNegativeButton("取消", (DialogInterface.OnClickListener) null)
        .setPositiveButton(
            "合并导入",
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.handle_previewBackup_89(incoming, dialogInterface, i);
              }
            })
        .setNeutralButton(
            "覆盖恢复…",
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.handle_previewBackup_91(incoming, dialogInterface, i);
              }
            })
        .show();
  }

  public void handle_previewBackup_89(Store incoming, DialogInterface d, int w) {
    applyBackup(incoming, false);
  }

  public void handle_previewBackup_91(final Store incoming, DialogInterface d, int w) {
    new AlertDialog.Builder(this)
        .setTitle("确认覆盖本机全部数据？")
        .setMessage(
            "将用此备份替换当前的 "
                + this.store.cats.size()
                + " 只宠物、"
                + this.store.plans.size()
                + " 个计划、"
                + this.store.records.size()
                + " 条记录，以及提醒设置。建议先导出当前备份。此操作无法撤销。")
        .setNegativeButton("取消", (DialogInterface.OnClickListener) null)
        .setPositiveButton(
            "确认覆盖恢复",
            new DialogInterface.OnClickListener() {
              @Override // android.content.DialogInterface.OnClickListener
              public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.handle_previewBackup_90(incoming, dialogInterface, i);
              }
            })
        .show();
  }

  public void handle_previewBackup_90(Store incoming, DialogInterface dialog, int which) {
    applyBackup(incoming, true);
  }

  void applyBackup(final Store incoming, final boolean replace) {
    background(
        "正在恢复数据和提醒…",
        new Callable() {
          @Override // java.util.concurrent.Callable
          public final Object call() throws Exception {
            return MainActivity.this.handle_applyBackup_92(incoming, replace);
          }
        },
        new Consumer() {
          @Override // java.util.function.Consumer
          public final void accept(Object obj) {
            MainActivity.this.handle_applyBackup_93((Store) obj);
          }
        });
  }

  public Store handle_applyBackup_92(Store incoming, boolean replace) throws Exception {
    return Backup.apply(this, incoming, replace);
  }

  public void handle_applyBackup_93(Store result) {
    this.store = result;
    render();
    toast(
        "导入完成：" + this.store.cats.size() + " 只宠物，" + this.store.records.size() + " 条照护记录；提醒已重新安排");
  }

  void export() {
    if (this.store.records.isEmpty()) {
      toast("暂无可导出的记录");
      return;
    }
    Intent i =
        new Intent("android.intent.action.CREATE_DOCUMENT")
            .addCategory("android.intent.category.OPENABLE")
            .setType("text/csv")
            .putExtra("android.intent.extra.TITLE", "喵守照护记录-" + LocalDate.now() + ".csv");
    try {
      startActivityForResult(i, 402);
    } catch (ActivityNotFoundException e) {
      toast("此手机未提供文件保存入口");
    }
  }

  String csv(String s) {
    String escaped = s.replace("\"", "\"\"");
    if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
      escaped = "'" + escaped;
    }
    return "\"" + escaped + "\"";
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (result != RESULT_OK || data == null || data.getData() == null) return;
    Uri uri = data.getData();
    if (request == PHOTO) {
      try {
        getContentResolver()
            .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
      } catch (SecurityException ignored) {
      }
      pendingPhotoUri = uri.toString();
      return;
    }
    if (request == EXPORT_BACKUP) {
      background(
          "正在导出完整备份…",
          () -> {
            byte[] bytes = Backup.export(new Store(this));
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
              if (out == null) throw new IOException("无法打开保存位置");
              out.write(bytes);
            }
            return bytes.length;
          },
          n -> toast("完整备份已导出，包含头像与所有记录"));
      return;
    }
    if (request == IMPORT_BACKUP) {
      background(
          "正在检查备份文件…",
          () -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
              if (in == null) throw new IOException("无法打开备份文件");
              return Backup.parse(this, in);
            }
          },
          this::previewBackup);
      return;
    }
    if (request == 402) {
      Store current = new Store(this);
      StringBuilder csvData = new StringBuilder("\ufeff宠物,照护类别,事项,实际日期,药品,用量,备注,体重(kg)\r\n");
      for (Store.Record record : current.records) {
        Store.Cat pet = current.cat(record.catId);
        csvData
            .append(csv(pet == null ? "已删除宠物" : pet.name))
            .append(',')
            .append(csv(record.type))
            .append(',')
            .append(csv(Care.title(record)))
            .append(',')
            .append(csv(record.date.toString()))
            .append(',')
            .append(csv(record.medicine))
            .append(',')
            .append(csv(record.dose))
            .append(',')
            .append(csv(record.note))
            .append(',')
            .append(csv(Care.WEIGHT.equals(record.type) ? Care.kilograms(record.weightKg) : ""))
            .append("\r\n");
      }
      try (OutputStream out = getContentResolver().openOutputStream(uri)) {
        if (out == null) throw new IOException();
        out.write(csvData.toString().getBytes(StandardCharsets.UTF_8));
        toast("记录已导出");
      } catch (Exception e) {
        toast("导出失败，请检查文件位置和存储空间");
      }
    }
  }
}
