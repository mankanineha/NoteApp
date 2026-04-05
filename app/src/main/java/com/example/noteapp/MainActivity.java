package com.example.noteapp;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    // ─── UI References ─────────────────────────────────────────────────────────
    private TextInputEditText etTitle, etDescription;
    private Spinner spinnerPriority;
    private ImageView ivPreview;
    private ExtendedFloatingActionButton fabViewGallery;

    // ─── Camera & Gallery ──────────────────────────────────────────────────────
    private Uri photoUri;
    private String currentPhotoPath = "";
    private ActivityResultLauncher<Intent> cameraLauncher;
    private ActivityResultLauncher<String> galleryLauncher;

    // ─── Database ──────────────────────────────────────────────────────────────
    private DatabaseHelper dbHelper;

    // ─── Sensor (Accelerometer) ────────────────────────────────────────────────
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private static final float SHAKE_THRESHOLD = 12.0f; // m/s²
    private long lastShakeTime = 0;
    private static final int SHAKE_COOLDOWN_MS = 1500;

    // ─── Permissions ───────────────────────────────────────────────────────────
    private static final int REQUEST_CAMERA_PERMISSION = 101;
    private static final int REQUEST_NOTIFICATION_PERMISSION = 102;

    // ─── WorkManager tag ───────────────────────────────────────────────────────
    private static final String WORK_TAG = "notes_reminder_33";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Force dark theme programmatically
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        initDatabase();
        initSpinner();
        initCameraLauncher();
        initGalleryLauncher();
        initSensor();
        initWorkManager();
        requestNotificationPermission();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Initialization
    // ─────────────────────────────────────────────────────────────────────────

    private void initViews() {
        etTitle = findViewById(R.id.etTitle);
        etDescription = findViewById(R.id.etDescription);
        spinnerPriority = findViewById(R.id.spinnerPriority);
        ivPreview = findViewById(R.id.ivPreview);
        fabViewGallery = findViewById(R.id.fabViewGallery);

        // Capture button
        findViewById(R.id.btnCapture).setOnClickListener(v -> requestCameraAndCapture());

        // Select button
        findViewById(R.id.btnSelect).setOnClickListener(v -> galleryLauncher.launch("image/*"));

        // Save button
        findViewById(R.id.btnSave).setOnClickListener(v -> saveNote());

        // FAB → Gallery
        fabViewGallery.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, GalleryActivity.class);
            startActivity(intent);
        });
    }

    private void initDatabase() {
        dbHelper = new DatabaseHelper(this);
    }

    private void initSpinner() {
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this,
                R.array.priority_options,
                android.R.layout.simple_spinner_item
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPriority.setAdapter(adapter);
    }

    private void initCameraLauncher() {
        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                new ActivityResultCallback<ActivityResult>() {
                    @Override
                    public void onActivityResult(ActivityResult result) {
                        if (result.getResultCode() == RESULT_OK) {
                            // Image saved to currentPhotoPath by FileProvider
                            if (!currentPhotoPath.isEmpty()) {
                                File imgFile = new File(currentPhotoPath);
                                if (imgFile.exists()) {
                                    Bitmap bitmap = decodeSampledBitmap(currentPhotoPath, 400, 300);
                                    ivPreview.setImageBitmap(bitmap);
                                }
                            }
                        }
                    }
                }
        );
    }

    private void initGalleryLauncher() {
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        try {
                            File imageFile = createImageFile();
                            copyUriToFile(uri, imageFile);
                            Bitmap bitmap = decodeSampledBitmap(currentPhotoPath, 400, 300);
                            ivPreview.setImageBitmap(bitmap);
                        } catch (IOException e) {
                            Toast.makeText(this, "Error selecting image", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
        );
    }

    private void copyUriToFile(Uri uri, File dest) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[1024];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
    }

    private void initSensor() {
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
    }

    private void initWorkManager() {
        // NOTE: Android enforces a minimum of 15 minutes for PeriodicWork.
        // We'll set it to 15 minutes for your testing.
        PeriodicWorkRequest workRequest = new PeriodicWorkRequest.Builder(
                NoteWorker.class,
                15,
                TimeUnit.MINUTES
        ).addTag(WORK_TAG).build();

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                WORK_TAG,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
        );

        // EXTRA: Immediate One-Time Trigger for testing
        // This ensures you see the notification almost immediately after launching.
        androidx.work.OneTimeWorkRequest testRequest = 
                new androidx.work.OneTimeWorkRequest.Builder(NoteWorker.class)
                .addTag("test_trigger")
                .build();
        WorkManager.getInstance(this).enqueue(testRequest);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Camera
    // ─────────────────────────────────────────────────────────────────────────

    private void requestCameraAndCapture() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.CAMERA},
                    REQUEST_CAMERA_PERMISSION);
        } else {
            launchCamera();
        }
    }

    private void launchCamera() {
        try {
            File imageFile = createImageFile();
            photoUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    imageFile
            );
            Intent cameraIntent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            cameraIntent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, photoUri);
            cameraLauncher.launch(cameraIntent);
        } catch (IOException e) {
            Toast.makeText(this, "Error creating image file", Toast.LENGTH_SHORT).show();
        }
    }

    private File createImageFile() throws IOException {
        // Store in app's internal files/images/ directory — persists after reboot
        File imagesDir = new File(getFilesDir(), "images");
        if (!imagesDir.exists()) {
            imagesDir.mkdirs();
        }
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String fileName = "NOTE_" + timeStamp + ".jpg";
        File imageFile = new File(imagesDir, fileName);
        currentPhotoPath = imageFile.getAbsolutePath();
        return imageFile;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Save Note
    // ─────────────────────────────────────────────────────────────────────────

    private void saveNote() {
        String title = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
        String description = etDescription.getText() != null ? etDescription.getText().toString().trim() : "";
        String priority = spinnerPriority.getSelectedItem() != null
                ? spinnerPriority.getSelectedItem().toString()
                : "Low";

        if (title.isEmpty()) {
            etTitle.setError("Title is required");
            etTitle.requestFocus();
            return;
        }

        long result = dbHelper.insertNote(title, description, currentPhotoPath, priority);

        if (result != -1) {
            Toast.makeText(this, getString(R.string.toast_saved), Toast.LENGTH_SHORT).show();
            clearForm();
        } else {
            Toast.makeText(this, "Failed to save note", Toast.LENGTH_SHORT).show();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Form Management
    // ─────────────────────────────────────────────────────────────────────────

    private void clearForm() {
        etTitle.setText("");
        etDescription.setText("");
        spinnerPriority.setSelection(0);
        ivPreview.setImageResource(R.drawable.ic_image_placeholder);
        currentPhotoPath = "";
        photoUri = null;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Accelerometer — Shake Detection
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];

            // Calculate net acceleration excluding gravity
            double netAcceleration = Math.sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH;

            if (netAcceleration > SHAKE_THRESHOLD) {
                long now = System.currentTimeMillis();
                if (now - lastShakeTime > SHAKE_COOLDOWN_MS) {
                    lastShakeTime = now;
                    onShakeDetected();
                }
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not needed
    }

    private void onShakeDetected() {
        Toast.makeText(this, getString(R.string.toast_shake), Toast.LENGTH_SHORT).show();
        clearForm();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Permission Handling
    // ─────────────────────────────────────────────────────────────────────────

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this,
                    android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        REQUEST_NOTIFICATION_PERMISSION);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchCamera();
            } else {
                Toast.makeText(this, "Camera permission is required to capture images", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Image Utility — Memory-efficient downsampling
    // ─────────────────────────────────────────────────────────────────────────

    private Bitmap decodeSampledBitmap(String filePath, int reqWidth, int reqHeight) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(filePath, options);

        options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(filePath, options);
    }

    private int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;
        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }
}