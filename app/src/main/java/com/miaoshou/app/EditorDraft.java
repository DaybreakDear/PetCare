package com.miaoshou.app;

import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import java.time.LocalDate;

final class EditorDraft {
  String avatar;
  TextView avatarLabel;
  LocalDate[] birth;
  TextView birthView;
  CheckBox birthdayKnown;
  EditText breed;
  String catId;
  EditText name;
  CheckBox neutered;
  EditText note;
  String photo;
  Avatars.Portrait preview;
  Spinner sex;
  Spinner species;
  EditText weight;

  EditorDraft() {}

  Bundle snapshot() {
    Bundle b = new Bundle();
    b.putString("catId", this.catId);
    b.putString("name", this.name.getText().toString());
    b.putString("birth", this.birth[0].toString());
    b.putInt("sex", this.sex.getSelectedItemPosition());
    b.putInt("species", this.species.getSelectedItemPosition());
    b.putString("breed", this.breed.getText().toString());
    b.putString("weight", this.weight.getText().toString());
    b.putString("petNote", this.note.getText().toString());
    b.putBoolean("neutered", this.neutered.isChecked());
    b.putBoolean("birthdayKnown", this.birthdayKnown.isChecked());
    b.putString("avatar", this.avatar);
    b.putString("photo", this.photo);
    return b;
  }

  void portrait() {
    this.preview.setPortrait(this.avatar, this.photo);
    this.avatarLabel.setText(
        this.photo.isEmpty() ? Avatars.breed(this.avatar).name + " · 卡通头像" : "来自相册 · 照片头像");
  }
}
