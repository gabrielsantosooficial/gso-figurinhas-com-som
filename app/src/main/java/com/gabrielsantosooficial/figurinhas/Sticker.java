/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the BSD-style license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.gabrielsantosooficial.figurinhas;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;

import androidx.annotation.Nullable;

import java.util.List;

class Sticker implements Parcelable {
    final String imageFileName;
    final List<String> emojis;
    final String accessibilityText;
    /**
     * Optional. File name of the sticker's sound (an .opus or .m4a file in the same assets folder as the sticker image),
     * or null if the sticker has no sound.
     */
    @Nullable
    final String soundFileName;
    long size;
    /** Só no WhatsApp: continua no pacote/provider, some das listas do app. */
    boolean hiddenInApp;

    Sticker(String imageFileName, List<String> emojis, String accessibilityText) {
        this(imageFileName, emojis, accessibilityText, null);
    }

    Sticker(String imageFileName, List<String> emojis, String accessibilityText, @Nullable String soundFileName) {
        this.imageFileName = imageFileName;
        this.emojis = emojis;
        this.accessibilityText = accessibilityText;
        this.soundFileName = TextUtils.isEmpty(soundFileName) ? null : soundFileName;
    }

    boolean hasSound() {
        return soundFileName != null;
    }

    private Sticker(Parcel in) {
        imageFileName = in.readString();
        emojis = in.createStringArrayList();
        accessibilityText = in.readString();
        soundFileName = in.readString();
        size = in.readLong();
        hiddenInApp = in.readByte() != 0;
    }

    public static final Creator<Sticker> CREATOR = new Creator<Sticker>() {
        @Override
        public Sticker createFromParcel(Parcel in) {
            return new Sticker(in);
        }

        @Override
        public Sticker[] newArray(int size) {
            return new Sticker[size];
        }
    };

    public void setSize(long size) {
        this.size = size;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(imageFileName);
        dest.writeStringList(emojis);
        dest.writeString(accessibilityText);
        dest.writeString(soundFileName);
        dest.writeLong(size);
        dest.writeByte((byte) (hiddenInApp ? 1 : 0));
    }
}
