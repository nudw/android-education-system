package com.example.test;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/**
 * 教师首页Fragment
 * 显示教师特有的功能界面
 * 包括用户信息展示、分数统计和分数分析功能入口
 */
public class TeacherHomeFragment extends Fragment {

    private TextView tvName;
    private Button btnScoreStatistics;
    private Button btnScoreAnalysis;

    // 绑定主线程 Looper 的 Handler
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_teacher_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initViews(view);
        checkUserPermission(MainActivity.ROLE_TEACHER);
        setClickListeners();
    }

    /**
     * 验证用户权限
     */
    private void checkUserPermission(String requiredRole) {
        if (!isAdded()) return;

        SharedPreferences prefs = requireActivity()
                .getSharedPreferences("user_prefs", requireContext().MODE_PRIVATE);

        String currentRole = prefs.getString("role", "");
        String userName = prefs.getString("name", "未知用户");

        tvName.setText(userName);

        if (!requiredRole.equals(currentRole)) {
            Toast.makeText(requireContext(), "权限不足，请以教师身份登录", Toast.LENGTH_SHORT).show();

            handler.postDelayed(() -> {
                if (!isAdded()) return; // 生命周期安全
                Intent intent = new Intent(requireActivity(), MainActivity.class);
                startActivity(intent);
                requireActivity().finish();
            }, 1500);
        }
    }

    /**
     * 初始化界面组件
     */
    private void initViews(View view) {
        tvName = view.findViewById(R.id.tv_name);
        btnScoreStatistics = view.findViewById(R.id.btn_score_statistics);
        btnScoreAnalysis = view.findViewById(R.id.btn_score_analysis);
    }

    /**
     * 设置点击事件
     */
    private void setClickListeners() {
        if (!isAdded()) return;

        btnScoreStatistics.setOnClickListener(v -> {
            Toast.makeText(requireContext(), "进入分数统计页面", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(requireActivity(), ScoreStatisticsActivity.class));
        });

        btnScoreAnalysis.setOnClickListener(v -> {
            Toast.makeText(requireContext(), "进入分数分析页面", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(requireActivity(), ScoreAnalysisActivity.class));
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 移除所有未执行的 Handler 回调，防止引用 Fragment 导致内存泄漏
        handler.removeCallbacksAndMessages(null);
    }
}
