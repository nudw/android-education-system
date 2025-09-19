package com.example.test;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/**
 * 管理员首页Fragment
 * 功能：作为管理员登录后的首页界面，展示管理员身份信息并提供功能入口
 * 关联布局：fragment_admin_home.xml
 */
public class AdminHomeFragment extends Fragment {

    // 头像ImageView控件
    private ImageView imgAvatar;
    // 角色显示TextView（固定显示"管理员"）
    private TextView tvRole;
    // 管理员姓名显示TextView
    private TextView tvName;
    // 身份管理功能入口按钮
    private Button btnIdentityManage;

    /**
     * Fragment生命周期方法：创建视图
     * 加载布局文件并初始化界面组件
     * @param inflater 布局加载器，用于加载Fragment布局
     * @param container 父容器，Fragment将被添加到该容器中
     * @param savedInstanceState 保存的实例状态，用于恢复数据
     * @return 加载完成的Fragment视图
     */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // 加载管理员首页布局
        View view = inflater.inflate(R.layout.fragment_admin_home, container, false);
        // 初始化界面控件
        initViews(view);
        // 读取并显示用户信息
        setUserInfo();
        // 设置控件点击事件
        setClickListeners();
        return view;
    }

    /**
     * 初始化布局控件
     * 从布局中获取各个UI组件的引用，便于后续操作
     * @param view 当前Fragment的根视图
     */
    private void initViews(View view) {
        imgAvatar = view.findViewById(R.id.img_avatar); // 头像控件
        tvRole = view.findViewById(R.id.tv_role);       // 角色显示控件
        tvName = view.findViewById(R.id.tv_name);       // 姓名显示控件
        btnIdentityManage = view.findViewById(R.id.btn_identity_manage); // 身份管理按钮
    }

    /**
     * 读取用户信息并显示到界面
     * 从SharedPreferences（本地存储）中获取管理员姓名，设置默认头像和角色
     */
    private void setUserInfo() {
        // 获取SharedPreferences实例，用于读取本地存储的用户信息
        SharedPreferences prefs = requireActivity()
                .getSharedPreferences("user_prefs", requireContext().MODE_PRIVATE);

        // 从本地存储读取管理员姓名，默认值为"管理员"
        String name = prefs.getString("name", "管理员");

        // 设置角色为"管理员"（固定值）
        tvRole.setText("管理员");
        // 显示管理员姓名
        tvName.setText(name);
        // 设置默认头像（使用本地资源图片）
        imgAvatar.setImageResource(R.drawable.anime_avatar);
    }

    /**
     * 设置控件点击事件
     * 为功能按钮绑定点击逻辑，实现页面跳转等交互
     */
    private void setClickListeners() {
        // 身份管理按钮点击事件：跳转到身份认证管理页面
        btnIdentityManage.setOnClickListener(v -> {
            // 创建跳转意图，目标页面为IdentityManageActivity
            Intent intent = new Intent(getActivity(), IdentityManageActivity.class);
            // 启动目标页面
            startActivity(intent);
        });
    }
}