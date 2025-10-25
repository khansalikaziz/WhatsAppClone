package com.railbit.whatsappclone.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.github.dhaval2404.imagepicker.ImagePicker;
import com.railbit.whatsappclone.R;
import com.railbit.whatsappclone.adapters.MessagesAdapter;
import com.railbit.whatsappclone.api.ApiClient;
import com.railbit.whatsappclone.api.ApiService;
import com.railbit.whatsappclone.api.WebSocketClient;
import com.railbit.whatsappclone.models.Message;
import com.railbit.whatsappclone.utils.Constants;
import com.railbit.whatsappclone.utils.DateTimeUtils;
import com.railbit.whatsappclone.utils.FileUtils;
import com.railbit.whatsappclone.utils.PermissionUtils;
import com.railbit.whatsappclone.utils.SharedPrefsManager;
import de.hdodenhof.circleimageview.CircleImageView;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatActivity extends AppCompatActivity implements WebSocketClient.MessageListener {

    private Toolbar toolbar;
    private CircleImageView ivProfile;
    private TextView tvName, tvStatus;
    private RecyclerView recyclerView;
    private EditText etMessage;
    private ImageView ivAttach, ivSend;
    private ProgressBar progressBar;

    private MessagesAdapter messagesAdapter;
    private List<Message> messageList;
    private ApiService apiService;

    private Long chatId;
    private Long receiverId;
    private String receiverName;
    private String receiverProfile;
    private boolean isOnline;
    private String lastSeen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        getIntentData();
        initViews();
        setupToolbar();
        setupRecyclerView();
        setupListeners();
        loadMessages();
        subscribeToChat();
    }

    private void getIntentData() {
        chatId = getIntent().getLongExtra("chatId", -1);
        receiverId = getIntent().getLongExtra("userId", -1);
        receiverName = getIntent().getStringExtra("userName");
        receiverProfile = getIntent().getStringExtra("userProfile");
        isOnline = getIntent().getBooleanExtra("isOnline", false);
        lastSeen = getIntent().getStringExtra("lastSeen");
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        ivProfile = findViewById(R.id.ivProfile);
        tvName = findViewById(R.id.tvName);
        tvStatus = findViewById(R.id.tvStatus);
        recyclerView = findViewById(R.id.recyclerView);
        etMessage = findViewById(R.id.etMessage);
        ivAttach = findViewById(R.id.ivAttach);
        ivSend = findViewById(R.id.ivSend);
        progressBar = findViewById(R.id.progressBar);

        apiService = ApiClient.getApiService(this);
        messageList = new ArrayList<>();
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        tvName.setText(receiverName);
        tvStatus.setText(DateTimeUtils.getLastSeenText(lastSeen, isOnline));

        if (receiverProfile != null && !receiverProfile.isEmpty()) {
            Glide.with(this)
                    .load(receiverProfile)
                    .placeholder(R.drawable.ic_default_profile)
                    .into(ivProfile);
        }
    }

    private void setupRecyclerView() {
        messagesAdapter = new MessagesAdapter(this, messageList);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        recyclerView.setLayoutManager(layoutManager);
        recyclerView.setAdapter(messagesAdapter);
    }

    private void setupListeners() {
        ivSend.setOnClickListener(v -> sendTextMessage());

        ivAttach.setOnClickListener(v -> showAttachmentOptions());

        ivProfile.setOnClickListener(v -> {
            // Open user profile
            Intent intent = new Intent(this, ProfileActivity.class);
            intent.putExtra("userId", receiverId);
            startActivity(intent);
        });
    }

    private void loadMessages() {
        if (chatId == -1) {
            createChat();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);

        apiService.getChatMessages(chatId).enqueue(new Callback<List<Message>>() {
            @Override
            public void onResponse(Call<List<Message>> call, Response<List<Message>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    messageList.clear();
                    messageList.addAll(response.body());
                    messagesAdapter.notifyDataSetChanged();
                    recyclerView.scrollToPosition(messageList.size() - 1);
                }
            }

            @Override
            public void onFailure(Call<List<Message>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(ChatActivity.this, "Failed to load messages", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void createChat() {
        Long currentUserId = SharedPrefsManager.getInstance(this).getUserId();

        apiService.createOrGetChat(currentUserId, receiverId).enqueue(new Callback<Chat>() {
            @Override
            public void onResponse(Call<Chat> call, Response<Chat> response) {
                if (response.isSuccessful() && response.body() != null) {
                    chatId = response.body().getId();
                    loadMessages();
                }
            }

            @Override
            public void onFailure(Call<Chat> call, Throwable t) {
                Toast.makeText(ChatActivity.this, "Failed to create chat", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void subscribeToChat() {
        if (chatId != -1) {
            WebSocketClient.getInstance().subscribeToChat(chatId, this);
        }
    }

    private void sendTextMessage() {
        String messageText = etMessage.getText().toString().trim();

        if (messageText.isEmpty()) {
            return;
        }

        Message message = new Message();
        message.setSenderId(SharedPrefsManager.getInstance(this).getUserId());
        message.setChatId(chatId);
        message.setContent(messageText);
        message.setMessageType(Message.MessageType.TEXT);
        message.setStatus(Message.MessageStatus.SENT);

        // Send via WebSocket
        WebSocketClient.getInstance().sendMessage(message);

        // Add to UI
        messageList.add(message);
        messagesAdapter.notifyItemInserted(messageList.size() - 1);
        recyclerView.scrollToPosition(messageList.size() - 1);

        etMessage.setText("");
    }

    private void showAttachmentOptions() {
        String[] options = {"Camera", "Gallery", "Document", "Audio", "Video"};

        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        builder.setTitle("Choose Attachment")
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            openCamera();
                            break;
                        case 1:
                            openGallery();
                            break;
                        case 2:
                            openDocumentPicker();
                            break;
                        case 3:
                            openAudioPicker();
                            break;
                        case 4:
                            openVideoPicker();
                            break;
                    }
                });
        builder.show();
    }

    private void openCamera() {
        if (!PermissionUtils.checkCameraPermission(this)) {
            PermissionUtils.requestCameraPermission(this);
            return;
        }

        ImagePicker.with(this)
                .cameraOnly()
                .compress(1024)
                .maxResultSize(1080, 1080)
                .start(Constants.REQUEST_CAMERA);
    }

    private void openGallery() {
        if (!PermissionUtils.checkStoragePermission(this)) {
            PermissionUtils.requestStoragePermission(this);
            return;
        }

        ImagePicker.with(this)
                .galleryOnly()
                .compress(1024)
                .maxResultSize(1080, 1080)
                .start(Constants.REQUEST_GALLERY);
    }

    private void openDocumentPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        startActivityForResult(intent, Constants.REQUEST_DOCUMENT);
    }

    private void openAudioPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        startActivityForResult(intent, Constants.REQUEST_AUDIO);
    }

    private void openVideoPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        startActivityForResult(intent, Constants.REQUEST_VIDEO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri fileUri = data.getData();

            switch (requestCode) {
                case Constants.REQUEST_CAMERA:
                case Constants.REQUEST_GALLERY:
                    uploadMedia(fileUri, "images", Message.MessageType.IMAGE);
                    break;
                case Constants.REQUEST_DOCUMENT:
                    uploadMedia(fileUri, "documents", Message.MessageType.DOCUMENT);
                    break;
                case Constants.REQUEST_AUDIO:
                    uploadMedia(fileUri, "audio", Message.MessageType.AUDIO);
                    break;
                case Constants.REQUEST_VIDEO:
                    uploadMedia(fileUri, "videos", Message.MessageType.VIDEO);
                    break;
            }
        }
    }

    private void uploadMedia(Uri fileUri, String type, Message.MessageType messageType) {
        progressBar.setVisibility(View.VISIBLE);

        File file = FileUtils.getFileFromUri(this, fileUri);
        if (file == null) {
            Toast.makeText(this, "Failed to get file", Toast.LENGTH_SHORT).show();
            return;
        }

        RequestBody requestFile = RequestBody.create(MediaType.parse("*/*"), file);
        MultipartBody.Part body = MultipartBody.Part.createFormData("file", file.getName(), requestFile);

        apiService.uploadMedia(body, type).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    String mediaUrl = response.body().get("url");
                    sendMediaMessage(mediaUrl, messageType, file.getName(), file.length());
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(ChatActivity.this, "Upload failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendMediaMessage(String mediaUrl, Message.MessageType messageType,
                                  String fileName, long fileSize) {
        Message message = new Message();
        message.setSenderId(SharedPrefsManager.getInstance(this).getUserId());
        message.setChatId(chatId);
        message.setMessageType(messageType);
        message.setMediaUrl(mediaUrl);
        message.setFileName(fileName);
        message.setMediaSize(fileSize);
        message.setStatus(Message.MessageStatus.SENT);

        WebSocketClient.getInstance().sendMessage(message);

        messageList.add(message);
        messagesAdapter.notifyItemInserted(messageList.size() - 1);
        recyclerView.scrollToPosition(messageList.size() - 1);
    }

    @Override
    public void onMessageReceived(Message message) {
        runOnUiThread(() -> {
            messageList.add(message);
            messagesAdapter.notifyItemInserted(messageList.size() - 1);
            recyclerView.scrollToPosition(messageList.size() - 1);
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_chat, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == android.R.id.home) {
            onBackPressed();
            return true;
        } else if (id == R.id.action_voice_call) {
            startCall(Constants.CALL_AUDIO);
            return true;
        } else if (id == R.id.action_video_call) {
            startCall(Constants.CALL_VIDEO);
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void startCall(String callType) {
        Intent intent = new Intent(this, CallActivity.class);
        intent.putExtra("callType", callType);
        intent.putExtra("receiverId", receiverId);
        intent.putExtra("receiverName", receiverName);
        intent.putExtra("receiverProfile", receiverProfile);
        intent.putExtra("isOutgoing", true);
        startActivity(intent);
    }
}
