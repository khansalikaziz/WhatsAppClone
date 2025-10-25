package com.railbit.whatsappclone.fragments;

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
import com.railbit.whatsappclone.R;
import com.railbit.whatsappclone.adapters.CallHistoryAdapter;
import com.railbit.whatsappclone.api.ApiClient;
import com.railbit.whatsappclone.api.ApiService;
import com.railbit.whatsappclone.models.Call;
import com.railbit.whatsappclone.utils.SharedPrefsManager;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Callback;
import retrofit2.Response;

public class CallsFragment extends Fragment {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private CallHistoryAdapter callHistoryAdapter;
    private List<Call> callList;
    private ApiService apiService;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_calls, container, false);

        initViews(view);
        setupRecyclerView();
        loadCallHistory();

        return view;
    }

    private void initViews(View view) {
        recyclerView = view.findViewById(R.id.recyclerView);
        progressBar = view.findViewById(R.id.progressBar);

        apiService = ApiClient.getApiService(requireContext());
        callList = new ArrayList<>();
    }

    private void setupRecyclerView() {
        callHistoryAdapter = new CallHistoryAdapter(requireContext(), callList);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(callHistoryAdapter);
    }

    private void loadCallHistory() {
        progressBar.setVisibility(View.VISIBLE);

        Long userId = SharedPrefsManager.getInstance(requireContext()).getUserId();

        apiService.getCallHistory(userId).enqueue(new Callback<List<Call>>() {
            @Override
            public void onResponse(retrofit2.Call<List<Call>> call, Response<List<Call>> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    callList.clear();
                    callList.addAll(response.body());
                    callHistoryAdapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onFailure(retrofit2.Call<List<Call>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(), "Failed to load call history", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCallHistory();
    }
}

