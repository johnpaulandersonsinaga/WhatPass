package io.github.johnpaulandersonsinaga.whatpass;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.hardware.fingerprint.FingerprintManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class MainActivity extends Activity {

    private static final int REQ_FILE_CHOOSER = 1001;
    private static final String KEY_ALIAS = "whatpass_private_key_biometric_v1";
    private static final String PREFS = "biometric_private_key";
    private static final String PREF_CT = "ciphertext";
    private static final String PREF_IV = "iv";

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private CancellationSignal biometricCancellation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        webView = new WebView(this);
        setContentView(webView);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setLoadWithOverviewMode(false);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setTextZoom(100);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String scheme = url.getScheme();
                if ("file".equals(scheme) || "about".equals(scheme)
                        || "data".equals(scheme) || "blob".equals(scheme)) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));
                } catch (Exception ignored) {
                }
                return true;
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                Intent intent = params.createIntent();
                try {
                    startActivityForResult(intent, REQ_FILE_CHOOSER);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        webView.loadUrl("file:///android_asset/index.html");
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    new OnBackInvokedCallback() {
                        @Override
                        public void onBackInvoked() {
                            handleBack();
                        }
                    });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE_CHOOSER && filePathCallback != null) {
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        handleBack();
    }

    private void handleBack() {
        if (biometricCancellation != null) {
            stopScan();
            biometricError("Cancelled");
            return;
        }
        if (webView == null) {
            finish();
            return;
        }
        webView.evaluateJavascript(
                "window.__wpBack ? window.__wpBack() : false",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if (!"true".equals(value)) {
                            if (webView.canGoBack()) {
                                webView.goBack();
                            } else {
                                finish();
                            }
                        }
                    }
                });
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private boolean biometricSupported() {
        try {
            FingerprintManager f = getSystemService(FingerprintManager.class);
            return f != null && f.isHardwareDetected() && f.hasEnrolledFingerprints();
        } catch (Exception e) {
            return false;
        }
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            return (SecretKey) ks.getKey(KEY_ALIAS, null);
        }
        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true);
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        } else {
            builder.setUserAuthenticationValidityDurationSeconds(-1);
        }
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(builder.build());
        return generator.generateKey();
    }

    private void deleteVault() {
        prefs().edit().clear().apply();
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS);
        } catch (Exception ignored) {
        }
    }

    private void jsCallback(final String script) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (webView != null) webView.evaluateJavascript(script, null);
            }
        });
    }

    private void biometricError(String message) {
        jsCallback("window.__wpBiometricError && window.__wpBiometricError("
                + JSONObject.quote(message) + ")");
    }

    
    private void showPromptAfterKeyboardHidden(final Runnable action) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    InputMethodManager imm = (InputMethodManager)
                            getSystemService(Context.INPUT_METHOD_SERVICE);
                    View decor = getWindow().getDecorView();
                    if (imm != null && decor != null) {
                        imm.hideSoftInputFromWindow(decor.getWindowToken(), 0);
                    }
                    if (webView != null) webView.clearFocus();
                } catch (Exception ignored) {
                }
                getWindow().getDecorView().postDelayed(action, 450);
            }
        });
    }

    private String authErrorMessage(int errorCode, CharSequence errString) {
        String hint = "";
        if (errorCode == 5 ) {
            hint = ". The prompt was cancelled by the system before it appeared; close any floating video (PiP), then try again";
        } else if (errorCode == 10 
                || errorCode == 13 ) {
            hint = ". The prompt was closed before the fingerprint was read";
        } else if (errorCode == 7 
                || errorCode == 9 ) {
            hint = ". The sensor is temporarily locked after too many attempts";
        } else if (errorCode == 11 ) {
            hint = ". No fingerprint enrolled in phone Settings";
        }
        return "Fingerprint failed (code " + errorCode + ": " + errString + ")" + hint;
    }

    private void stopScan() {
        if (biometricCancellation != null) {
            biometricCancellation.cancel();
            biometricCancellation = null;
        }
    }

    @Override
    protected void onStop() {
        stopScan();
        super.onStop();
    }

    
    private void scan(final String secret) {
        showPromptAfterKeyboardHidden(new Runnable() {
            @Override
            public void run() {
                scanNow(secret);
            }
        });
    }

    private void scanNow(final String secret) {
        stopScan();
        if (!biometricSupported()) {
            biometricError("Fingerprint unavailable. Enroll a fingerprint in phone Settings");
            return;
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            final String ctB64 = prefs().getString(PREF_CT, null);
            String ivB64 = prefs().getString(PREF_IV, null);
            if (secret != null) {
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            } else {
                if (ctB64 == null || ivB64 == null) {
                    biometricError("Private key is not saved with fingerprint yet");
                    return;
                }
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(),
                        new GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP)));
            }
            final CancellationSignal signal = new CancellationSignal();
            biometricCancellation = signal;
            FingerprintManager fm = getSystemService(FingerprintManager.class);
            fm.authenticate(
                    new FingerprintManager.CryptoObject(cipher),
                    signal, 0,
                    new FingerprintManager.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(
                                FingerprintManager.AuthenticationResult result) {
                            if (signal != biometricCancellation) return;
                            biometricCancellation = null;
                            try {
                                Cipher done = result.getCryptoObject().getCipher();
                                if (secret != null) {
                                    byte[] plain = secret.getBytes(StandardCharsets.UTF_8);
                                    try {
                                        byte[] ct = done.doFinal(plain);
                                        prefs().edit()
                                                .putString(PREF_CT, Base64.encodeToString(ct, Base64.NO_WRAP))
                                                .putString(PREF_IV, Base64.encodeToString(done.getIV(), Base64.NO_WRAP))
                                                .apply();
                                    } finally {
                                        Arrays.fill(plain, (byte) 0);
                                    }
                                    stopScan();
                                    jsCallback("window.__wpBiometricEnrolled && window.__wpBiometricEnrolled()");
                                } else {
                                    byte[] plain = done.doFinal(
                                            Base64.decode(ctB64, Base64.NO_WRAP));
                                    String key = new String(plain, StandardCharsets.UTF_8);
                                    Arrays.fill(plain, (byte) 0);
                                    stopScan();
                                    jsCallback("window.__wpBiometricKey && window.__wpBiometricKey("
                                            + JSONObject.quote(key) + ")");
                                }
                            } catch (Exception e) {
                                stopScan();
                                biometricError("Failed to process private key: " + e.getMessage());
                            }
                        }

                        @Override
                        public void onAuthenticationError(int errorCode, CharSequence errString) {
                            if (signal != biometricCancellation) return;
                            biometricCancellation = null;
                            stopScan();
                            biometricError(authErrorMessage(errorCode, errString));
                        }

                    }, null);
        } catch (KeyPermanentlyInvalidatedException e) {
            deleteVault();
            biometricError("Fingerprints on this phone changed. Type your private key and save it again");
        } catch (Exception e) {
            stopScan();
            biometricError("Failed to set up fingerprint: " + e.getMessage());
        }
    }

    private void enrollPrivateKey(final String privateKey) {
        scan(privateKey);
    }

    private void unlockPrivateKey() {
        scan(null);
    }

    public class Bridge {

        @JavascriptInterface
        public void copyText(String text) {
            ClipboardManager cm =
                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("WhatPass", text == null ? "" : text));
            }
        }

        @JavascriptInterface
        public boolean isBiometricAvailable() {
            return biometricSupported();
        }

        @JavascriptInterface
        public boolean isBiometricEnrolled() {
            return prefs().contains(PREF_CT) && prefs().contains(PREF_IV);
        }

        @JavascriptInterface
        public void enrollBiometricPrivateKey(String privateKey) {
            if (privateKey == null || privateKey.isEmpty()) {
                biometricError("Private key is empty");
                return;
            }
            enrollPrivateKey(privateKey);
        }

        @JavascriptInterface
        public void requestBiometricPrivateKey() {
            unlockPrivateKey();
        }

        @JavascriptInterface
        public void clearBiometricPrivateKey() {
            deleteVault();
            jsCallback("window.__wpBiometricCleared && window.__wpBiometricCleared()");
        }

        @JavascriptInterface
        public void saveFile(final String name, final String mime, final String base64) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    String safeName = (name == null || name.trim().isEmpty())
                            ? "backup.whatpass"
                            : name.replaceAll("[\\\\/:*?\"<>|]", "_");
                    try {
                        byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                        String where;
                        if (Build.VERSION.SDK_INT >= 29) {
                            ContentValues values = new ContentValues();
                            values.put(MediaStore.Downloads.DISPLAY_NAME, safeName);
                            values.put(MediaStore.Downloads.MIME_TYPE,
                                    mime == null ? "application/octet-stream" : mime);
                            values.put(MediaStore.Downloads.RELATIVE_PATH,
                                    Environment.DIRECTORY_DOWNLOADS);
                            Uri uri = getContentResolver().insert(
                                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                            if (uri == null) throw new IllegalStateException("insert failed");
                            OutputStream out = getContentResolver().openOutputStream(uri);
                            if (out == null) throw new IllegalStateException("open failed");
                            out.write(bytes);
                            out.close();
                            where = "Download/" + safeName;
                        } else {
                            File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                            if (dir != null && !dir.exists()) dir.mkdirs();
                            File file = new File(dir, safeName);
                            FileOutputStream out = new FileOutputStream(file);
                            out.write(bytes);
                            out.close();
                            where = file.getAbsolutePath();
                        }
                        toast("Saved: " + where);
                    } catch (Exception e) {
                        toast("Failed to save file: " + e.getMessage());
                    }
                }
            }).start();
        }

        private void toast(final String msg) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}
