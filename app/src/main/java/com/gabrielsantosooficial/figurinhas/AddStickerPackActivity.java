/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the BSD-style license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.gabrielsantosooficial.figurinhas;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import androidx.annotation.NonNull;

public abstract class AddStickerPackActivity extends BaseActivity {
    private static final int ADD_PACK = 200;
    private static final String TAG = "AddStickerPackActivity";

    protected void addStickerPackToWhatsApp(String identifier, String stickerPackName) {
        PackStore.migratePersonalPacks(this);
        try {
            //if neither WhatsApp Consumer or WhatsApp Business is installed, then tell user to install the apps.
            if (!WhitelistCheck.isWhatsAppConsumerAppInstalled(getPackageManager()) && !WhitelistCheck.isWhatsAppSmbAppInstalled(getPackageManager())) {
                Sheets.banner(this, getString(R.string.add_pack_fail_prompt_update_whatsapp));
                return;
            }
            final boolean stickerPackWhitelistedInWhatsAppConsumer = WhitelistCheck.isStickerPackWhitelistedInWhatsAppConsumer(this, identifier);
            final boolean stickerPackWhitelistedInWhatsAppSmb = WhitelistCheck.isStickerPackWhitelistedInWhatsAppSmb(this, identifier);
            if (!stickerPackWhitelistedInWhatsAppConsumer && !stickerPackWhitelistedInWhatsAppSmb) {
                //ask users which app to add the pack to.
                launchIntentToAddPackToChooser(identifier, stickerPackName);
            } else if (!stickerPackWhitelistedInWhatsAppConsumer) {
                launchIntentToAddPackToSpecificPackage(identifier, stickerPackName, WhitelistCheck.CONSUMER_WHATSAPP_PACKAGE_NAME);
            } else if (!stickerPackWhitelistedInWhatsAppSmb) {
                launchIntentToAddPackToSpecificPackage(identifier, stickerPackName, WhitelistCheck.SMB_WHATSAPP_PACKAGE_NAME);
            } else {
                // BUG v6: pacote ja presente no WhatsApp caia num aviso e o
                // conteudo novo (figurinha criada) nunca era reimportado.
                // Agora relanca a intent: o WhatsApp atualiza o pacote.
                launchIntentToAddPackToSpecificPackage(identifier, stickerPackName, WhitelistCheck.CONSUMER_WHATSAPP_PACKAGE_NAME);
            }
        } catch (Exception e) {
            Log.e(TAG, "error adding sticker pack to WhatsApp", e);
            Sheets.banner(this, getString(R.string.add_pack_fail_prompt_update_whatsapp));
        }

    }

    private void launchIntentToAddPackToSpecificPackage(String identifier, String stickerPackName, String whatsappPackageName) {
        Intent intent = createIntentToAddStickerPack(identifier, stickerPackName);
        intent.setPackage(whatsappPackageName);
        try {
            startActivityForResult(intent, ADD_PACK);
        } catch (ActivityNotFoundException e) {
            Sheets.banner(this, getString(R.string.add_pack_fail_prompt_update_whatsapp));
        }
    }

    //Handle cases either of WhatsApp are set as default app to handle this intent. We still want users to see both options.
    private void launchIntentToAddPackToChooser(String identifier, String stickerPackName) {
        Intent intent = createIntentToAddStickerPack(identifier, stickerPackName);
        try {
            startActivityForResult(Intent.createChooser(intent, getString(R.string.add_to_whatsapp)), ADD_PACK);
        } catch (ActivityNotFoundException e) {
            Sheets.banner(this, getString(R.string.add_pack_fail_prompt_update_whatsapp));
        }
    }

    @NonNull
    private Intent createIntentToAddStickerPack(String identifier, String stickerPackName) {
        Intent intent = new Intent();
        intent.setAction("com.whatsapp.intent.action.ENABLE_STICKER_PACK");
        intent.putExtra(StickerPackDetailsActivity.EXTRA_STICKER_PACK_ID, identifier);
        intent.putExtra(StickerPackDetailsActivity.EXTRA_STICKER_PACK_AUTHORITY, BuildConfig.CONTENT_PROVIDER_AUTHORITY);
        intent.putExtra(StickerPackDetailsActivity.EXTRA_STICKER_PACK_NAME, stickerPackName);
        return intent;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == ADD_PACK) {
            if (resultCode == Activity.RESULT_CANCELED) {
                if (data != null) {
                    final String validationError = data.getStringExtra("validation_error");
                    if (validationError != null) {
                        Log.e(TAG, "Validation failed:" + validationError);
                        // Saneia e mostra em cartão próprio, em pt-BR.
                        PackStore.sanitizePersonalPacks(this);
                        Sheets.message(this, "O WhatsApp recusou o pacote",
                                explainValidationError(validationError)
                                        + "\n\nJá conferi e limpei os sons do "
                                        + "pacote. Toque em Adicionar ao "
                                        + "WhatsApp de novo.");
                    }
                } else {
                    Sheets.message(this, "Pacote não adicionado",
                            "O WhatsApp não confirmou a importação. Confira "
                                    + "se ele está atualizado e toque em "
                                    + "Adicionar ao WhatsApp de novo.",
                            "Abrir na Play Store",
                            this::launchWhatsAppPlayStorePage);
                }
            }
        }
    }

    /** Traduz o validation_error do WhatsApp para pt-BR compreensível. */
    private static String explainValidationError(String error) {
        String e = error == null ? "" : error.toLowerCase(java.util.Locale.US);
        if (e.contains("sound")) {
            return "Motivo: um som de figurinha do pacote foi rejeitado "
                    + "pelo WhatsApp (\"" + error + "\").";
        }
        if (e.contains("tray") || e.contains("icon")) {
            return "Motivo: o ícone do pacote foi rejeitado (\"" + error + "\").";
        }
        if (e.contains("animated") || e.contains("frame")) {
            return "Motivo: uma animação do pacote foi rejeitada (\"" + error + "\").";
        }
        return "Motivo informado pelo WhatsApp: \"" + error + "\".";
    }

    private void launchWhatsAppPlayStorePage() {
        if (this != null) {
            final PackageManager packageManager = this.getPackageManager();
            final boolean whatsAppInstalled = WhitelistCheck.isPackageInstalled(WhitelistCheck.CONSUMER_WHATSAPP_PACKAGE_NAME, packageManager);
            final boolean smbAppInstalled = WhitelistCheck.isPackageInstalled(WhitelistCheck.SMB_WHATSAPP_PACKAGE_NAME, packageManager);
            final String playPackageLinkPrefix = "http://play.google.com/store/apps/details?id=";
            if (whatsAppInstalled && smbAppInstalled) {
                launchPlayStoreWithUri("https://play.google.com/store/apps/developer?id=WhatsApp+LLC");
            } else if (whatsAppInstalled) {
                launchPlayStoreWithUri(playPackageLinkPrefix + WhitelistCheck.CONSUMER_WHATSAPP_PACKAGE_NAME);
            } else if (smbAppInstalled) {
                launchPlayStoreWithUri(playPackageLinkPrefix + WhitelistCheck.SMB_WHATSAPP_PACKAGE_NAME);
            }
        }
    }

    private void launchPlayStoreWithUri(String uriString) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setData(Uri.parse(uriString));
        intent.setPackage("com.android.vending");
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Sheets.banner(this, getString(R.string.cannot_find_play_store));
        }
    }
}
