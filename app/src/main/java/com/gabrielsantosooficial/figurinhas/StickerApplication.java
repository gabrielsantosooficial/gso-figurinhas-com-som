/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the BSD-style license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.gabrielsantosooficial.figurinhas;

import android.app.Application;

import com.facebook.drawee.backends.pipeline.Fresco;

// onesignal:managed v1
import com.onesignal.OneSignal;

public class StickerApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // onesignal:managed v1
        OneSignalManager.initialize(this);
        try {
            Fresco.initialize(this);
        } catch (Throwable ignored) {
            // Sem Fresco o app ainda abre; miniaturas animadas degradam.
        }
    }
}
