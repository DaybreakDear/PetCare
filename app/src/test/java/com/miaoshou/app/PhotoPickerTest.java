package com.miaoshou.app;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.*;
import android.provider.MediaStore;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class PhotoPickerTest {
  @Test
  public void olderAndroidOpensGalleryInsteadOfDocumentFolder() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.pickPhoto();
      Intent intent = shadowOf(a).getNextStartedActivityForResult().intent;
      assertEquals(Intent.ACTION_PICK, intent.getAction());
      assertEquals(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, intent.getData());
      assertEquals("image/*", intent.getType());
      assertNotEquals(Intent.ACTION_OPEN_DOCUMENT, intent.getAction());
      assertTrue((intent.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
    }
  }

  @Test
  @Config(sdk = 35)
  public void modernAndroidOpensSystemPhotoPicker() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      controller.get().pickPhoto();
      Intent intent = shadowOf(controller.get()).getNextStartedActivityForResult().intent;
      assertEquals(MediaStore.ACTION_PICK_IMAGES, intent.getAction());
      assertEquals("image/*", intent.getType());
    }
  }

  @Test
  @Config(sdk = 35)
  public void missingModernPickerTriesGalleryBeforeAnyFileFallback() {
    List<Intent> attempted = new ArrayList<>();
    MainActivity a =
        new MainActivity() {
          @Override
          public void startActivityForResult(Intent intent, int request) {
            attempted.add(intent);
            if (MediaStore.ACTION_PICK_IMAGES.equals(intent.getAction()))
              throw new ActivityNotFoundException();
          }
        };
    try {
      a.pickPhoto();
      assertEquals(2, attempted.size());
      assertEquals(Intent.ACTION_PICK, attempted.get(1).getAction());
    } finally {
      a.fileWork.shutdown();
    }
  }

  @Test
  public void deviceWithoutGalleryCanStillSelectAnImage() {
    List<Intent> attempted = new ArrayList<>();
    MainActivity a =
        new MainActivity() {
          @Override
          public void startActivityForResult(Intent intent, int request) {
            attempted.add(intent);
            if (Intent.ACTION_PICK.equals(intent.getAction()))
              throw new ActivityNotFoundException();
          }
        };
    try {
      a.pickPhoto();
      assertEquals(2, attempted.size());
      assertEquals(Intent.ACTION_GET_CONTENT, attempted.get(1).getAction());
    } finally {
      a.fileWork.shutdown();
    }
  }

  @Test
  public void cancelingPhotoSelectionDoesNotReplaceDraftOrSavedAvatar() {
    android.content.Context c = RuntimeEnvironment.getApplication();
    Store s = TestData.sample(c);
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity a = controller.get();
      a.catDialog(a.store.cats.get(0));
      String original = a.editorDraft.avatar;
      a.onActivityResult(MainActivity.PHOTO, Activity.RESULT_CANCELED, null);
      assertEquals(original, a.editorDraft.avatar);
      assertEquals("", a.editorDraft.photo);
      assertNull(a.pendingPhotoUri);
      assertEquals(s.cats.get(0).avatar, new Store(c).cats.get(0).avatar);
    }
  }
}
