package com.railbit.whatsappclone.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.railbit.whatsappclone.R;
import com.railbit.whatsappclone.activities.ChatActivity;
import com.railbit.whatsappclone.activities.ContactsActivity;
import com.railbit.whatsappclone.adapters.ChatsAdapter;
import com.railbit.whatsappclone.api.ApiClient;
import com.railbit.whatsappclone.api.ApiService;
import com.railbit.whatsappclone.models.Chat;
import com.railbit.whatsappclone.utils.SharedPrefsManager;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatsFragment extends Fragment implements ChatsAdapter.OnChatClickListener {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private FloatingActionButton fabNewChat;
    private ChatsAdapter chatsAdapter;
    private List<Chat> chatList;
    private ApiService apiService;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_chats, container, false);

        initViews(view);
        setupRecyclerView();
        setupListeners();
        loadChats();

        return view;
    }

    private void initViews(View view) {
        recyclerView = view.findViewById(R.id.recyclerView);
        progressBar = view.findViewById(R.id.progressBar);
        fabNewChat = view.findViewById(R.id.fabNewChat);

        apiService = ApiClient.getApiService(requireContext());
        chatList = new ArrayList<>();
    }

    private void setupRecyclerView() {
        chatsAdapter = new ChatsAdapter(requireContext(), chatList, this);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(chatsAdapter);
    }

    private void setupListeners() {
        fabNewChat.setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), ContactsActivity.class));
        });
    }

    private void loadChats() {
        progressBar.setVisibility(View.VISIBLE);

        Long userId = SharedPrefsManager.getInstance(requireContext()).getUserId();

        apiService.getUserChats(userId).enqueue(new Callback<List<Chat>>() {
            @Override
            public void onResponse(Call<List<Chat>> call, Response<List<Chat>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    chatList.clear();
                    chatList.addAll(response.body());
                    chatsAdapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onFailure(Call<List<Chat>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(), "Failed to load chats", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onChatClick(Chat chat) {
        Intent intent = new Intent(requireContext(), ChatActivity.class);
        intent.putExtra("chatId", chat.getId());
        intent.putExtra("userId", chat.getUserId());
        intent.putExtra("userName", chat.getUserName());
        intent.putExtra("userProfile", chat.getUserProfilePicture());
        intent.putExtra("isOnline", chat.isOnline());
        intent.putExtra("lastSeen", chat.getLastSeen());
        startActivity(intent);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadChats();
    }
}

