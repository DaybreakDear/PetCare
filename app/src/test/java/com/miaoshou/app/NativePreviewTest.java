package com.miaoshou.app;

import static org.junit.Assert.*;

import android.graphics.*;
import android.net.Uri;
import android.view.View;
import android.widget.ScrollView;
import java.io.*;
import java.time.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NativePreviewTest {
  @Test
  public void albumPhotoIsCopiedAndIncludedInPortableBackup() throws Exception {
    android.content.Context c = RuntimeEnvironment.getApplication();
    Store s = TestData.sample(c);
    Bitmap bitmap = Bitmap.createBitmap(700, 1000, Bitmap.Config.ARGB_8888);
    bitmap.eraseColor(0xffE9A56C);
    File original = new File(c.getCacheDir(), "avatar.png");
    try (FileOutputStream out = new FileOutputStream(original)) {
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
    }
    bitmap.recycle();
    String photo = Avatars.readPhoto(c, Uri.fromFile(original));
    Avatars.validatePhoto(photo);
    s.cats.get(0).photo = photo;
    s.save();
    assertTrue(original.delete());
    Store restored = Backup.parse(c, Backup.export(s));
    assertEquals(photo, restored.cats.get(0).photo);
    byte[] bytes = android.util.Base64.decode(photo, android.util.Base64.NO_WRAP);
    Bitmap decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    assertEquals(384, decoded.getWidth());
    assertEquals(384, decoded.getHeight());
    decoded.recycle();
  }

  @Test
  public void allFortyTwoOriginalAvatarsStillRender() {
    assertEquals(42, Avatars.BREEDS.length);
    Set<String> ids = new HashSet<>();
    for (Avatars.Breed breed : Avatars.BREEDS) {
      assertTrue(ids.add(breed.id));
      Avatars.Portrait v = new Avatars.Portrait(RuntimeEnvironment.getApplication(), breed.id, "");
      v.layout(0, 0, 64, 64);
      Bitmap image = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
      v.draw(new Canvas(image));
      image.recycle();
    }
  }

  @Test
  public void generateCalendarAndDailyWeightScreensFromRunningViews() throws Exception {
    TimeZone previous = TimeZone.getDefault();
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
    android.content.Context c = RuntimeEnvironment.getApplication();
    Store s = TestData.sample(c);
    String cat = s.cats.get(0).id, dog = s.cats.get(1).id;
    s.recordWeight(null, cat, LocalDate.now(), 4.2, "饭前称重");
    s.recordWeight(null, cat, LocalDate.now().minusDays(1), 4.18, "");
    s.recordWeight(null, dog, LocalDate.now().minusDays(2), 8.6, "");
    File directory = new File("build/outputs/previews");
    assertTrue(directory.isDirectory() || directory.mkdirs());
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.tab = 2;
      a.render();
      save(a, new File(directory, "records-calendar.png"), 440, 1120);
      ScrollView scroll = a.root.findViewWithTag("content-scroll");
      scroll.scrollTo(0, a.dp(500));
      save(a, new File(directory, "records-history.png"), 440, 1120);
      a.recordDay = LocalDate.now().minusDays(4);
      a.render();
      save(a, new File(directory, "records-day.png"), 440, 1120);
      a.store.theme = "blue";
      a.store.save();
      a.recordDay = null;
      a.render();
      save(a, new File(directory, "calendar-blue.png"), 440, 1120);
      a.tab = 0;
      a.render();
      save(a, new File(directory, "home.png"), 440, 1120);
      a.tab = 1;
      a.render();
      save(a, new File(directory, "plans.png"), 440, 1120);
      a.tab = 3;
      a.render();
      save(a, new File(directory, "profile.png"), 440, 1120);
      ScrollView profileScroll = a.root.findViewWithTag("content-scroll");
      profileScroll.scrollTo(0, a.dp(240));
      save(a, new File(directory, "profile-lower.png"), 440, 1120);
      a.tab = 2;
      a.render();
      save(a, new File(directory, "records-small.png"), 360, 800);
    } finally {
      TimeZone.setDefault(previous);
    }
  }

  void save(MainActivity a, File file, int width, int height) throws Exception {
    a.root.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
    a.root.layout(0, 0, width, height);
    Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    a.root.draw(new Canvas(image));
    try (FileOutputStream out = new FileOutputStream(file)) {
      assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, out));
    }
    image.recycle();
  }
}
