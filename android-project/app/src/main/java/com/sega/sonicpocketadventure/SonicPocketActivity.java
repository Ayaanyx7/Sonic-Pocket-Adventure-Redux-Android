package com.sega.sonicpocketadventure;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.CRC32;

public class SonicPocketActivity extends Activity {

    private static final String PREFS_NAME = "rom_verify";
    private static final String PREF_KEY_VERIFIED = "rom_verified";
    private static final int PICK_ROM_REQUEST = 1001;

    static final String ROM_NAME = "Sonic The Hedgehog - Pocket Adventure (World) (En,Ja).ngc";
    private static final int EXPECTED_SIZE = 2097152;
    private static final long EXPECTED_CRC32 = 0x8bd22145L;

    private TextView statusText;
    private boolean askedAllFiles = false;
    private boolean readyToLaunch = false;
    private boolean leftForSettings = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        if (prefs.getBoolean(PREF_KEY_VERIFIED, false) && romFile().exists()) {
            launchGame();
            return;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);

        ImageView bgImage = new ImageView(this);
        bgImage.setImageResource(R.drawable.romgate_bg);
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(bgImage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        scrim.setBackgroundColor(Color.parseColor("#66000000"));
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(64, 44, 64, 44);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#E60F172A"));
        cardBg.setCornerRadius(28f);
        cardBg.setStroke(3, Color.parseColor("#3B82F6"));
        card.setBackground(cardBg);

        statusText = new TextView(this);
        statusText.setText("Select your Sonic Pocket Adventure ROM to continue.");
        statusText.setTextColor(Color.WHITE);
        statusText.setGravity(Gravity.CENTER);
        statusText.setTextSize(17);
        statusText.setPadding(0, 0, 0, 28);
        card.addView(statusText);

        Button pickButton = new Button(this);
        pickButton.setText("Select ROM");
        pickButton.setTextColor(Color.WHITE);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.parseColor("#2563EB"));
        btnBg.setCornerRadius(20f);
        pickButton.setBackground(btnBg);
        pickButton.setPadding(64, 22, 64, 22);
        pickButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openRomPicker();
            }
        });
        card.addView(pickButton);

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        cardParams.setMargins(48, 48, 48, 64);
        root.addView(card, cardParams);

        setContentView(root);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (askedAllFiles) {
            leftForSettings = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (readyToLaunch && leftForSettings) {
            startGameNow();
        }
    }

    private File romFile() {
        return new File(getFilesDir(), ROM_NAME);
    }

    private void openRomPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_ROM_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_ROM_REQUEST || resultCode != RESULT_OK || data == null) {
            return;
        }

        Uri uri = data.getData();
        if (uri == null) {
            return;
        }

        byte[] romBytes = readAllBytes(uri);
        if (romBytes == null) {
            statusText.setText("Couldn't read that file. Try again.");
            return;
        }

        if (isValidRom(romBytes)) {
            if (!saveRom(romBytes)) {
                statusText.setText("Failed to save ROM to storage. Try again.");
                return;
            }
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            prefs.edit().putBoolean(PREF_KEY_VERIFIED, true).apply();
            launchGame();
        } else {
            statusText.setText("That file doesn't match a known Sonic Pocket Adventure ROM. Try a different file.");
            Toast.makeText(this, "ROM verification failed", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isValidRom(byte[] romBytes) {
        if (romBytes.length != EXPECTED_SIZE) {
            return false;
        }
        CRC32 crc = new CRC32();
        crc.update(romBytes);
        return crc.getValue() == EXPECTED_CRC32;
    }

    private boolean saveRom(byte[] romBytes) {
        File dest = romFile();
        File tmp = new File(getFilesDir(), ROM_NAME + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(romBytes);
        } catch (IOException e) {
            tmp.delete();
            return false;
        }
        if (dest.exists()) {
            dest.delete();
        }
        return tmp.renameTo(dest);
    }

    private byte[] readAllBytes(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return null;

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            in.close();
            return out.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private void launchGame() {
        readyToLaunch = true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            if (!askedAllFiles) {
                askedAllFiles = true;
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:" + getPackageName())));
                } catch (Exception e) {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                }
                return;
            }
        }
        startGameNow();
    }

    private void startGameNow() {
        Intent intent = new Intent(this, com.sega.sonicpocketadventure.GameActivity.class);
        startActivity(intent);
        finish();
    }
}
