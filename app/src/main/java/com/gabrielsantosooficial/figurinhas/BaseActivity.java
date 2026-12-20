/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the BSD-style license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.gabrielsantosooficial.figurinhas;

import androidx.appcompat.app.AppCompatActivity;

/** Base das telas. Mensagens sempre em cartão próprio (Sheets). */
public abstract class BaseActivity extends AppCompatActivity {
    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    protected void showMessage(String title, String message) {
        Sheets.message(this, title, message);
    }
}
