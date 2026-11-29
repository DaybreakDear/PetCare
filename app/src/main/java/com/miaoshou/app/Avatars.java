package com.miaoshou.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.util.Base64;
import android.util.LruCache;
import android.view.View;
import androidx.exifinterface.media.ExifInterface;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class Avatars {
  public static final int MAX_PHOTO_BYTES = 196608;
  static final LruCache<String, Bitmap> photos = new LruCache<>(8);
  public static final String DEFAULT = "british-blue";
  public static final Breed[] BREEDS = {
    new Breed(DEFAULT, "英短蓝猫", "#8297AD", "#567086", 0, 0),
    new Breed("british-bicolor", "英短蓝白", "#879BAB", "#576C82", 1, 0),
    new Breed("golden", "金渐层", "#DEC08A", "#9A7848", 8, 0),
    new Breed("silver", "银渐层", "#D9DEDC", "#758183", 8, 0),
    new Breed("american-tabby", "美短银虎斑", "#BEC6CC", "#58616A", 2, 0),
    new Breed("american-bicolor", "美短起司", "#AAB6BF", "#54636D", 1, 0),
    new Breed("ragdoll", "布偶猫", "#EEE5D8", "#8B756D", 3, 1),
    new Breed("siamese", "暹罗猫", "#E7D7B8", "#6A544D", 3, 2),
    new Breed("persian", "波斯猫", "#F0E4D2", "#BC9F83", 0, 3),
    new Breed("exotic", "加菲猫", "#DBA778", "#8E6549", 1, 3),
    new Breed("maine", "缅因猫", "#AC9681", "#68584B", 2, 1),
    new Breed("norwegian", "挪威森林猫", "#C0B39A", "#776B56", 1, 1),
    new Breed("russian-blue", "俄罗斯蓝猫", "#8A9FA8", "#536B77", 0, 2),
    new Breed("bengal", "孟加拉豹猫", "#D7AC6D", "#876034", 7, 2),
    new Breed("abyssinian", "阿比西尼亚猫", "#C38E62", "#795139", 10, 2),
    new Breed("devon", "德文卷毛猫", "#B5A596", "#7D6D64", 10, 4),
    new Breed("cornish", "柯尼斯卷毛猫", "#DFCBAD", "#9D8469", 10, 4),
    new Breed("sphynx", "斯芬克斯猫", "#D7B0A4", "#A87973", 9, 4),
    new Breed("birman", "伯曼猫", "#EAE0CB", "#8F7A65", 3, 1),
    new Breed("burmese", "缅甸猫", "#A58A76", "#6C5145", 0, 0),
    new Breed("munchkin", "曼基康猫", "#D3B38A", "#998062", 1, 0),
    new Breed("angora", "土耳其安哥拉猫", "#F4EFE4", "#CAC6BC", 0, 1),
    new Breed("scottish", "苏格兰折耳猫", "#B3ABA0", "#7B756C", 2, 5),
    new Breed("japanese-bobtail", "日本短尾猫", "#F1EADF", "#A78866", 4, 2),
    new Breed("orange", "橘猫", "#E9B366", "#C28540", 2, 0),
    new Breed("tabby", "狸花猫", "#AB9C82", "#655B4B", 2, 2),
    new Breed("calico", "三花猫", "#F2E7D5", "#D29C64", 4, 0),
    new Breed("tuxedo", "奶牛猫", "#454D52", "#252C32", 5, 0),
    new Breed("black", "玄猫", "#495058", "#252E37", 0, 2),
    new Breed("white", "白猫", "#F3F0E6", "#C6C2B5", 0, 0),
    new Breed("tortoiseshell", "玳瑁猫", "#62564E", "#CE9B62", 6, 0),
    new Breed("snowshoe", "雪鞋猫", "#E6D8C1", "#7A655C", 3, 0),
    new Breed("dog-shiba", "柴犬", "#D7A568", "#9F713F", 1, 10, "狗"),
    new Breed("dog-corgi", "柯基", "#D1A173", "#9F774D", 1, 11, "狗"),
    new Breed("dog-husky", "哈士奇", "#8C9BA9", "#536574", 1, 12, "狗"),
    new Breed("dog-poodle", "泰迪", "#A77C60", "#76513F", 0, 13, "狗"),
    new Breed("dog-golden", "金毛", "#D8B57D", "#AD874D", 0, 14, "狗"),
    new Breed("dog-labrador", "拉布拉多", "#E4CE9F", "#BEA371", 0, 14, "狗"),
    new Breed("rabbit", "兔子", "#F0E7DA", "#D7B5B0", 0, 20, "兔子"),
    new Breed("hamster", "仓鼠", "#DDBD8B", "#B7986C", 1, 21, "仓鼠"),
    new Breed("bird", "小鸟", "#91C2B6", "#4F9284", 0, 22, "鸟"),
    new Breed("other-paw", "爪印", "#C9B2DB", "#A389BC", 0, 23, "其他")
  };

  public static class Breed {
    final int fur;
    final String id;
    final int markings;
    final String name;
    final int pattern;
    final int shape;
    final String species;

    Breed(String id, String name, String fur, String markings, int pattern, int shape) {
      this(id, name, fur, markings, pattern, shape, "猫");
    }

    Breed(
        String id,
        String name,
        String fur,
        String markings,
        int pattern,
        int shape,
        String species) {
      this.species = species;
      this.id = id;
      this.name = name;
      this.fur = Color.parseColor(fur);
      this.markings = Color.parseColor(markings);
      this.pattern = pattern;
      this.shape = shape;
    }
  }

  public static Breed breed(String id) {
    for (Breed b : BREEDS) {
      if (b.id.equals(id)) {
        return b;
      }
    }
    return BREEDS[0];
  }

  public static String defaultFor(String species) {
    for (Breed b : BREEDS) {
      if (b.species.equals(species)) {
        return b.id;
      }
    }
    return "other-paw";
  }

  public static boolean valid(String id) {
    for (Breed b : BREEDS) {
      if (b.id.equals(id)) {
        return true;
      }
    }
    return false;
  }

  public static String readPhoto(Context c, Uri uri) throws IOException {
    InputStream in = c.getContentResolver().openInputStream(uri);
    try {
      byte[] bytes = readLimited(in, 26214400);
      if (in != null) {
        in.close();
      }
      BitmapFactory.Options options = new BitmapFactory.Options();
      options.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
      if (options.outWidth <= 0
          || options.outHeight <= 0
          || options.outWidth * options.outHeight > 100000000) {
        throw new IOException("无法读取此照片，请选择 JPEG、PNG 或 WebP 照片");
      }
      options.inJustDecodeBounds = false;
      options.inSampleSize = 1;
      while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 1024) {
        options.inSampleSize *= 2;
      }
      Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
      if (bitmap == null) {
        throw new IOException("照片格式不受支持");
      }
      int orientation = 1;
      try {
        orientation =
            new ExifInterface(new ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
      } catch (IOException e) {
      }
      Matrix m = new Matrix();
      switch (orientation) {
        case 2:
          m.setScale(-1.0f, 1.0f);
          break;
        case 3:
          m.setRotate(180.0f);
          break;
        case 4:
          m.setScale(1.0f, -1.0f);
          break;
        case 5:
          m.setRotate(90.0f);
          m.postScale(-1.0f, 1.0f);
          break;
        case 6:
          m.setRotate(90.0f);
          break;
        case 7:
          m.setRotate(-90.0f);
          m.postScale(-1.0f, 1.0f);
          break;
        case 8:
          m.setRotate(-90.0f);
          break;
      }
      Bitmap oriented =
          Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), m, true);
      int side = Math.min(oriented.getWidth(), oriented.getHeight());
      Bitmap square =
          Bitmap.createBitmap(
              oriented,
              (oriented.getWidth() - side) / 2,
              (oriented.getHeight() - side) / 2,
              side,
              side);
      Bitmap scaled = Bitmap.createScaledBitmap(square, 384, 384, true);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      if (!scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)) {
        throw new IOException("照片处理失败");
      }
      byte[] jpeg = out.toByteArray();
      if (jpeg.length > 196608) {
        throw new IOException("照片过大，请换一张照片");
      }
      return Base64.encodeToString(jpeg, 2);
    } catch (Throwable th) {
      if (in == null) {
        throw th;
      }
      try {
        in.close();
        throw th;
      } catch (Throwable th2) {
        th.addSuppressed(th2);
        throw th;
      }
    }
  }

  public static byte[] readLimited(InputStream in, int max) throws IOException {
    if (in == null) {
      throw new IOException("无法打开文件");
    }
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buffer = new byte[8192];
    while (true) {
      int n = in.read(buffer);
      if (n != -1) {
        if (out.size() + n > max) {
          throw new IOException("文件过大，请选择更小的文件");
        }
        out.write(buffer, 0, n);
      } else {
        return out.toByteArray();
      }
    }
  }

  public static void validatePhoto(String photo) throws IOException {
    if (photo.isEmpty()) {
      return;
    }
    if (photo.length() > 262152) {
      throw new IOException("头像照片过大");
    }
    try {
      byte[] raw = Base64.decode(photo, 2);
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
      if (raw.length > 196608
          || o.outWidth < 1
          || o.outHeight < 1
          || o.outWidth > 512
          || o.outHeight > 512) {
        throw new IOException("头像照片已损坏或尺寸过大");
      }
      Bitmap decoded = BitmapFactory.decodeByteArray(raw, 0, raw.length);
      if (decoded == null) {
        throw new IOException("头像照片已损坏");
      }
      decoded.recycle();
    } catch (IllegalArgumentException e) {
      throw new IOException("头像照片已损坏");
    }
  }

  public static class Portrait extends View {
    private static final float[] EAR_LEFT = {14.0f, 36.0f, 17.0f, 14.0f, 37.0f, 33.0f};
    private static final float[] EAR_RIGHT = {86.0f, 36.0f, 83.0f, 14.0f, 63.0f, 33.0f};
    private static final float[] WRINKLE = {39.0f, 45.0f, 50.0f, 43.0f, 61.0f, 45.0f};
    private static final float[] NOSE = {45.0f, 67.0f, 55.0f, 67.0f, 50.0f, 72.0f};
    private static final float[] MOUTH = {50.0f, 72.0f, 50.0f, 76.0f, 46.0f, 78.0f};
    String avatar;
    final Path clipPath;
    Bitmap image;
    final Paint paint;
    String photo;
    final RectF photoBounds;
    final Path shape;

    public Portrait(Context c) {
      this(c, Avatars.DEFAULT, "");
    }

    public Portrait(Context c, String avatar, String photo) {
      super(c);
      this.paint = new Paint(3);
      this.clipPath = new Path();
      this.shape = new Path();
      this.photoBounds = new RectF(0.0f, 0.0f, 100.0f, 100.0f);
      this.clipPath.addCircle(50.0f, 50.0f, 50.0f, Path.Direction.CW);
      setPortrait(avatar, photo);
    }

    public void setPortrait(String avatar, String photo) {
      this.avatar = avatar;
      this.photo = photo;
      this.image = null;
      if (!photo.isEmpty()) {
        this.image = Avatars.photos.get(photo);
        if (this.image == null) {
          try {
            byte[] raw = Base64.decode(photo, 2);
            this.image = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            if (this.image != null) {
              Avatars.photos.put(photo, this.image);
            }
          } catch (IllegalArgumentException e) {
          }
        }
      }
      setContentDescription(photo.isEmpty() ? Avatars.breed(avatar).name + "卡通头像" : "宠物照片头像");
      invalidate();
    }

    void color(int c) {
      this.paint.setColor(c);
      this.paint.setStyle(Paint.Style.FILL);
    }

    void oval(Canvas c, int color, float l, float t, float r, float b) {
      color(color);
      c.drawOval(l, t, r, b, this.paint);
    }

    void path(Canvas c, int color, float... xy) {
      Path p = this.shape;
      p.reset();
      p.moveTo(xy[0], xy[1]);
      for (int i = 2; i < xy.length; i += 2) {
        p.lineTo(xy[i], xy[i + 1]);
      }
      p.close();
      color(color);
      c.drawPath(p, this.paint);
    }

    void line(Canvas c, int color, float width, float... xy) {
      color(color);
      this.paint.setStyle(Paint.Style.STROKE);
      this.paint.setStrokeWidth(width);
      this.paint.setStrokeCap(Paint.Cap.ROUND);
      Path p = this.shape;
      p.reset();
      p.moveTo(xy[0], xy[1]);
      for (int i = 2; i < xy.length; i += 2) {
        p.lineTo(xy[i], xy[i + 1]);
      }
      c.drawPath(p, this.paint);
      this.paint.setStyle(Paint.Style.FILL);
    }

    void drawAnimal(Canvas c, Breed b) {
      if (b.species.equals("其他")) {
        oval(c, b.fur, 29.0f, 49.0f, 71.0f, 82.0f);
        oval(c, b.fur, 14.0f, 30.0f, 31.0f, 51.0f);
        oval(c, b.fur, 33.0f, 17.0f, 49.0f, 40.0f);
        oval(c, b.fur, 53.0f, 17.0f, 69.0f, 40.0f);
        oval(c, b.fur, 72.0f, 30.0f, 88.0f, 51.0f);
        return;
      }
      if (b.species.equals("鸟")) {
        oval(c, b.fur, 21.0f, 23.0f, 79.0f, 87.0f);
        path(c, b.markings, 48.0f, 27.0f, 42.0f, 10.0f, 54.0f, 23.0f, 64.0f, 15.0f, 60.0f, 31.0f);
        oval(c, b.markings, 11.0f, 48.0f, 34.0f, 79.0f);
        oval(c, b.markings, 66.0f, 48.0f, 89.0f, 79.0f);
        oval(c, -2583, 32.0f, 57.0f, 68.0f, 85.0f);
        oval(c, -13286082, 32.0f, 42.0f, 39.0f, 50.0f);
        oval(c, -13286082, 61.0f, 42.0f, 68.0f, 50.0f);
        path(c, -1526177, 42.0f, 54.0f, 58.0f, 54.0f, 50.0f, 66.0f);
        return;
      }
      if (b.species.equals("兔子")) {
        oval(c, b.fur, 22.0f, 4.0f, 43.0f, 63.0f);
        oval(c, b.fur, 57.0f, 4.0f, 78.0f, 63.0f);
        oval(c, -1984587, 28.0f, 13.0f, 37.0f, 47.0f);
        oval(c, -1984587, 63.0f, 13.0f, 72.0f, 47.0f);
      } else if (b.species.equals("仓鼠")) {
        oval(c, b.markings, 12.0f, 16.0f, 38.0f, 45.0f);
        oval(c, b.markings, 62.0f, 16.0f, 88.0f, 45.0f);
        oval(c, -1456708, 18.0f, 22.0f, 32.0f, 37.0f);
        oval(c, -1456708, 68.0f, 22.0f, 82.0f, 37.0f);
      } else if (b.shape == 10 || b.shape == 11 || b.shape == 12) {
        path(c, b.fur, 14.0f, 55.0f, 17.0f, 10.0f, 43.0f, 38.0f);
        path(c, b.fur, 86.0f, 55.0f, 83.0f, 10.0f, 57.0f, 38.0f);
        path(c, -2839904, 23.0f, 38.0f, 22.0f, 23.0f, 34.0f, 37.0f);
        path(c, -2839904, 77.0f, 38.0f, 78.0f, 23.0f, 66.0f, 37.0f);
      } else {
        oval(c, b.markings, 8.0f, 28.0f, 34.0f, 84.0f);
        oval(c, b.markings, 66.0f, 28.0f, 92.0f, 84.0f);
      }
      oval(c, b.fur, 17.0f, 29.0f, 83.0f, 89.0f);
      if (b.species.equals("狗") && b.pattern == 1) {
        path(
            c, -2583, 50.0f, 35.0f, 32.0f, 60.0f, 27.0f, 76.0f, 50.0f, 88.0f, 73.0f, 76.0f, 68.0f,
            60.0f);
      }
      if (b.species.equals("仓鼠")) {
        oval(c, -2583, 22.0f, 57.0f, 78.0f, 87.0f);
      }
      if (b.shape == 13) {
        oval(c, b.fur, 12.0f, 25.0f, 43.0f, 53.0f);
        oval(c, b.fur, 28.0f, 17.0f, 60.0f, 49.0f);
        oval(c, b.fur, 53.0f, 20.0f, 82.0f, 52.0f);
      }
      oval(c, -13286082, 31.0f, 50.0f, 39.0f, 60.0f);
      oval(c, -13286082, 61.0f, 50.0f, 69.0f, 60.0f);
      oval(c, -1, 32.0f, 51.0f, 35.0f, 54.0f);
      oval(c, -1, 62.0f, 51.0f, 65.0f, 54.0f);
      oval(c, -2583, 33.0f, 63.0f, 67.0f, 83.0f);
      oval(c, b.species.equals("狗") ? -13286082 : -4354933, 44.0f, 64.0f, 56.0f, 72.0f);
      line(c, -13286082, 1.2f, 50.0f, 71.0f, 50.0f, 77.0f, 45.0f, 80.0f);
      line(c, -13286082, 1.2f, 50.0f, 77.0f, 55.0f, 80.0f);
      if (b.species.equals("狗")) {
        oval(c, -2252132, 47.0f, 79.0f, 54.0f, 88.0f);
      } else {
        line(c, -13286082, 1.0f, 32.0f, 71.0f, 19.0f, 68.0f);
        line(c, -13286082, 1.0f, 68.0f, 71.0f, 81.0f, 68.0f);
      }
    }

    @Override // android.view.View
    protected void onDraw(Canvas c) {
      int i;
      int i2;
      int i3;
      int i4;
      Portrait portrait;
      Canvas canvas;
      Portrait portrait2;
      Canvas canvas2;
      int i5;
      Portrait portrait3 = this;
      Canvas canvas3 = c;
      super.onDraw(c);
      canvas3.save();
      canvas3.scale(portrait3.getWidth() / 100.0f, portrait3.getHeight() / 100.0f);
      canvas3.clipPath(portrait3.clipPath);
      portrait3.color(-1642781);
      canvas3.drawRect(0.0f, 0.0f, 100.0f, 100.0f, portrait3.paint);
      if (portrait3.image != null) {
        canvas3.drawBitmap(portrait3.image, (Rect) null, portrait3.photoBounds, portrait3.paint);
        canvas3.restore();
        return;
      }
      Breed b = Avatars.breed(portrait3.avatar);
      if (!b.species.equals("猫")) {
        portrait3.drawAnimal(canvas3, b);
        canvas3.restore();
        return;
      }
      boolean fluffy = b.shape == 1;
      boolean large = b.shape == 4;
      if (b.shape == 5) {
        i2 = 4;
        i4 = 6;
        i = 5;
        i3 = 2;
        portrait3.oval(canvas3, b.fur, 12.0f, 28.0f, 43.0f, 57.0f);
        portrait3 = this;
        canvas3 = c;
        portrait3.oval(canvas3, b.fur, 57.0f, 28.0f, 88.0f, 57.0f);
        portrait3.path(canvas3, b.markings, 15.0f, 32.0f, 27.0f, 40.0f, 22.0f, 49.0f);
        portrait3.path(canvas3, b.markings, 85.0f, 32.0f, 73.0f, 40.0f, 78.0f, 49.0f);
      } else {
        i = 5;
        i2 = 4;
        i3 = 2;
        i4 = 6;
        portrait3.path(
            canvas3, b.fur, 13.0f, 49.0f, large ? 8.0f : 17.0f, large ? 5.0f : 14.0f, 43.0f, 35.0f);
        portrait3.path(
            canvas3,
            b.fur,
            87.0f,
            49.0f,
            large ? 92.0f : 83.0f,
            large ? 5.0f : 14.0f,
            57.0f,
            35.0f);
        portrait3.path(
            canvas3,
            -2513503,
            20.0f,
            42.0f,
            large ? 17.0f : 22.0f,
            large ? 14.0f : 24.0f,
            35.0f,
            36.0f);
        portrait3.path(
            canvas3,
            -2513503,
            80.0f,
            42.0f,
            large ? 83.0f : 78.0f,
            large ? 14.0f : 24.0f,
            65.0f,
            36.0f);
      }
      portrait3.oval(canvas3, b.fur, 12.0f, 28.0f, 88.0f, 89.0f);
      if (fluffy) {
        portrait3.path(
            canvas3, b.fur, 15.0f, 46.0f, 6.0f, 55.0f, 14.0f, 61.0f, 5.0f, 67.0f, 18.0f, 71.0f,
            16.0f, 80.0f, 31.0f, 81.0f);
        portrait3.path(
            canvas3, b.fur, 85.0f, 46.0f, 94.0f, 55.0f, 86.0f, 61.0f, 95.0f, 67.0f, 82.0f, 71.0f,
            84.0f, 80.0f, 69.0f, 81.0f);
      }
      if (b.pattern == 1 || b.pattern == i) {
        portrait3.path(
            canvas3, -396828, 50.0f, 38.0f, 34.0f, 65.0f, 29.0f, 81.0f, 50.0f, 89.0f, 71.0f, 81.0f,
            66.0f, 65.0f);
        portrait3.oval(canvas3, -396828, 23.0f, 64.0f, 77.0f, 87.0f);
      }
      if (b.pattern != 3) {
        portrait = this;
        canvas = c;
      } else {
        portrait = this;
        canvas = c;
        portrait.oval(canvas, b.markings, 19.0f, 41.0f, 81.0f, 81.0f);
        if (!b.id.equals("siamese")) {
          portrait.path(
              canvas, -396828, 50.0f, 38.0f, 38.0f, 64.0f, 32.0f, 79.0f, 50.0f, 87.0f, 68.0f, 79.0f,
              62.0f, 64.0f);
        }
        float[] fArr = EAR_LEFT;
        portrait.path(canvas, b.markings, fArr);
        float[] fArr2 = EAR_RIGHT;
        portrait.path(canvas, b.markings, fArr2);
      }
      if (b.pattern == i2) {
        portrait.oval(canvas, b.markings, 15.0f, 30.0f, 49.0f, 60.0f);
        oval(c, -10658215, 58.0f, 35.0f, 84.0f, 57.0f);
      }
      if (b.pattern != i4) {
        portrait2 = this;
        canvas2 = c;
      } else {
        portrait2 = this;
        canvas2 = c;
        portrait2.oval(canvas2, b.markings, 15.0f, 33.0f, 44.0f, 57.0f);
        portrait2.oval(canvas2, b.markings, 61.0f, 60.0f, 83.0f, 80.0f);
        portrait2.path(canvas2, b.markings, 50.0f, 32.0f, 56.0f, 31.0f, 54.0f, 48.0f, 46.0f, 52.0f);
      }
      if (b.pattern == i3 || b.pattern == 8) {
        portrait2.line(
            canvas2,
            b.markings,
            3.0f,
            39.0f,
            33.0f,
            44.0f,
            43.0f,
            50.0f,
            36.0f,
            56.0f,
            43.0f,
            61.0f,
            33.0f);
        if (b.pattern == 2) {
          portrait2.line(canvas2, b.markings, 3.0f, 18.0f, 51.0f, 27.0f, 54.0f);
          portrait2.line(canvas2, b.markings, 3.0f, 17.0f, 61.0f, 25.0f, 62.0f);
          portrait2.line(canvas2, b.markings, 3.0f, 82.0f, 51.0f, 73.0f, 54.0f);
          portrait2.line(canvas2, b.markings, 3.0f, 83.0f, 61.0f, 75.0f, 62.0f);
        }
      }
      if (b.pattern == 7) {
        int x = 24;
        while (x < 80) {
          portrait2.oval(canvas2, b.markings, x, ((x % 3) * i) + 36, x + 6, ((x % 3) * i) + 42);
          x += 14;
          portrait2 = this;
          canvas2 = c;
        }
        portrait2 = this;
        canvas2 = c;
        portrait2.oval(canvas2, b.markings, 18.0f, 60.0f, 25.0f, 67.0f);
        portrait2.oval(canvas2, b.markings, 75.0f, 60.0f, 82.0f, 67.0f);
      }
      if (b.pattern == 9) {
        portrait2.line(
            canvas2,
            b.markings,
            1.3f,
            36.0f,
            40.0f,
            43.0f,
            38.0f,
            50.0f,
            40.0f,
            57.0f,
            38.0f,
            64.0f,
            40.0f);
        float[] fArr3 = WRINKLE;
        portrait2.line(canvas2, b.markings, 1.0f, fArr3);
      }
      if (b.pattern == 10) {
        portrait2.line(canvas2, b.markings, 2.0f, 42.0f, 35.0f, 45.0f, 42.0f);
        portrait2.line(canvas2, b.markings, 2.0f, 50.0f, 33.0f, 50.0f, 40.0f);
        portrait2.line(canvas2, b.markings, 2.0f, 58.0f, 35.0f, 55.0f, 42.0f);
      }
      if (b.pattern == 3) {
        i5 = -7224628;
      } else {
        i5 = (b.id.equals("black") || b.id.equals("russian-blue")) ? -4928380 : -2769806;
      }
      int eyes = i5;
      portrait2.oval(canvas2, -13286082, 27.0f, 51.0f, 42.0f, 64.0f);
      oval(c, -13286082, 58.0f, 51.0f, 73.0f, 64.0f);
      oval(c, eyes, 29.0f, 52.0f, 40.0f, 63.0f);
      oval(c, eyes, 60.0f, 52.0f, 71.0f, 63.0f);
      oval(c, -13286082, 33.0f, 52.0f, 36.0f, 63.0f);
      oval(c, -13286082, 64.0f, 52.0f, 67.0f, 63.0f);
      oval(c, -1, 30.0f, 53.0f, 33.0f, 56.0f);
      oval(c, -1, 61.0f, 53.0f, 64.0f, 56.0f);
      oval(c, -396828, 35.0f, 65.0f, 52.0f, 78.0f);
      oval(c, -396828, 48.0f, 65.0f, 65.0f, 78.0f);
      float[] fArr4 = NOSE;
      path(c, -4291199, fArr4);
      float[] fArr5 = MOUTH;
      line(c, -13286082, 1.2f, fArr5);
      line(c, -13286082, 1.2f, 50.0f, 76.0f, 54.0f, 78.0f);
      line(c, -13286082, 1.0f, 34.0f, 71.0f, 18.0f, 68.0f);
      line(c, -13286082, 1.0f, 34.0f, 76.0f, 17.0f, 78.0f);
      line(c, -13286082, 1.0f, 66.0f, 71.0f, 82.0f, 68.0f);
      line(c, -13286082, 1.0f, 66.0f, 76.0f, 83.0f, 78.0f);
      c.restore();
    }
  }
}
