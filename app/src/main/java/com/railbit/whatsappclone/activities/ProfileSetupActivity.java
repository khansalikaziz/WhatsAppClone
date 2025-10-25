package com.railbit.whatsappclone.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.github.dhaval2404.imagepicker.ImagePicker;
import com.railbit.whatsappclone.R;
import com.railbit.whatsappclone.api.ApiClient;
import com.railbit.whatsappclone.api.ApiService;
import com.railbit.whatsappclone.models.User;
import com.railbit.whatsappclone.utils.PermissionUtils;
import com.railbit.whatsappclone.utils.SharedPrefsManager;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileSetupActivity extends AppCompatActivity {

    private ImageView ivProfile;
    private EditText etName, etEmail;
    private Button btnComplete;
    private ProgressBar progressBar;
    private String phoneNumber;
    private String profilePictureBase64 = "";
    private Uri profileImageUri;
    private ApiService apiService;

    private ActivityResultLauncher<Intent> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile_setup);

        phoneNumber = getIntent().getStringExtra("phoneNumber");

        initViews();
        setupImagePickerLauncher();
        setupListeners();
    }

    private void initViews() {
        ivProfile = findViewById(R.id.ivProfile);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        btnComplete = findViewById(R.id.btnComplete);
        progressBar = findViewById(R.id.progressBar);

        apiService = ApiClient.getApiService(this);
    }

    private void setupImagePickerLauncher() {
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        profileImageUri = result.getData().getData();
                        if (profileImageUri != null) {
                            Glide.with(this)
                                    .load(profileImageUri)
                                    .circleCrop()
                                    .into(ivProfile);

                            // Convert to Base64
                            convertImageToBase64(profileImageUri);
                        }
                    }
                }
        );
    }

    private void setupListeners() {
        ivProfile.setOnClickListener(v -> selectProfileImage());
        btnComplete.setOnClickListener(v -> completeProfile());
    }

    private void selectProfileImage() {
        if (!PermissionUtils.checkCameraPermission(this) ||
                !PermissionUtils.checkStoragePermission(this)) {
            PermissionUtils.requestCameraPermission(this);
            PermissionUtils.requestStoragePermission(this);
            return;
        }

        ImagePicker.with(this)
                .crop()
                .compress(1024)
                .maxResultSize(1080, 1080)
                .createIntent(intent -> {
                    imagePickerLauncher.launch(intent);
                    return null;
                });
    }

    private void convertImageToBase64(Uri imageUri) {
        try {
            Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), imageUri);
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            profilePictureBase64 = Base64.encodeToString(byteArray, Base64.DEFAULT);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void completeProfile() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();

        if (name.isEmpty()) {
            etName.setError("Name is required");
            etName.requestFocus();
            return;
        }

        showLoading();

        // First, upload profile picture if selected
        if (profileImageUri != null) {
            uploadProfilePicture(name, email);
        } else {
            registerUser(name, email, "");
        }
    }

    private void uploadProfilePicture(String name, String email) {
        try {
            File file = new File(profileImageUri.getPath());
            RequestBody requestFile = RequestBody.create(MediaType.parse("image/*"), file);
            MultipartBody.Part body = MultipartBody.Part.createFormData("file", file.getName(), requestFile);

            // We'll upload after getting user ID, so store for now
            registerUser(name, email, profilePictureBase64);
        } catch (Exception e) {
            e.printStackTrace();
            registerUser(name, email, "");
        }
    }

    private void registerUser(String name, String email, String profilePicture) {
        Map<String, String> request = new HashMap<>();
        request.put("phoneNumber", phoneNumber);
        request.put("name", name);
        request.put("email", email);
        request.put("profilePicture", profilePicture);

        apiService.register(request).enqueue(new Callback<ApiService.AuthResponse>() {
            @Override
            public void onResponse(Call<ApiService.AuthResponse> call, Response<ApiService.AuthResponse> response) {
                hideLoading();
                if (response.isSuccessful() && response.body() != null) {
                    ApiService.AuthResponse authResponse = response.body();
                    User user = authResponse.getUser();

                    // Save user data
                    SharedPrefsManager prefsManager = SharedPrefsManager.getInstance(ProfileSetupActivity.this);
                    prefsManager.saveToken(authResponse.getToken());
                    prefsManager.saveUserData(
                            user.getId(),
                            user.getName(),
                            user.getPhoneNumber(),
                            user.getEmail(),
                            user.getProfilePicture()
                    );

                    Toast.makeText(ProfileSetupActivity.this, "Profile created successfully", Toast.LENGTH_SHORT).show();

                    // Go to main activity
                    Intent intent = new Intent(ProfileSetupActivity.this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                } else {
                    Toast.makeText(ProfileSetupActivity.this, "Failed to create profile", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiService.AuthResponse> call, Throwable t) {
                hideLoading();
                Toast.makeText(ProfileSetupActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showLoading() {
        progressBar.setVisibility(View.VISIBLE);
        btnComplete.setEnabled(false);
    }

    private void hideLoading() {
        progressBar.setVisibility(View.GONE);
        btnComplete.setEnabled(true);
    }
}
