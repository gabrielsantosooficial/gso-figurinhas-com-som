package com.gabrielsantosooficial.figurinhas;

import android.app.Application;
import android.util.Log;

import com.facebook.drawee.backends.pipeline.Fresco;

/**
 * Inicialização resiliente: falhas de push ou miniaturas não podem impedir
 * que a interface principal seja aberta.
 */
public class StickerApplication extends Application {
    private static final String TAG = "GSOApplication";

    @Override
    public void onCreate() {
        super.onCreate();

        try {
            OneSignalManager.initialize(this);
        } catch (Throwable error) {
            Log.e(TAG, "OneSignal indisponível; continuando sem push nesta sessão", error);
        }

        try {
            Fresco.initialize(this);
        } catch (Throwable error) {
            Log.e(TAG, "Fresco indisponível; continuando sem miniaturas animadas", error);
        }
    }
}
