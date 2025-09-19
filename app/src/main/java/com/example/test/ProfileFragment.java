package com.example.test;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/**
 * 用户资料碎片
 * 展示用户信息（头像、姓名）及功能选项列表，支持监听用户信息变更并刷新UI
 */
public class ProfileFragment extends Fragment implements SharedPreferences.OnSharedPreferenceChangeListener {

    // 显示用户名的文本控件
    private TextView tvName;
    // 显示用户头像的图片控件
    private ImageView imgAvatar;
    // 功能选项列表控件
    private ListView listOptions;
    // 用于存储和读取用户偏好设置的对象
    private SharedPreferences sp;

    // 功能列表选项文字
    private String[] items = {"身份申请", "信息修改"};
    // 功能列表选项对应的图标资源ID
    private int[] icons = {R.drawable.ic_identity_apply, R.drawable.ic_info_edit};

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // 加载碎片布局
        View view = inflater.inflate(R.layout.fragment_user, container, false);

        // 初始化控件引用
        imgAvatar = view.findViewById(R.id.img_avatar);
        tvName = view.findViewById(R.id.tv_name);
        listOptions = view.findViewById(R.id.list_options);

        // 初始化SharedPreferences并注册数据变更监听器
        Context ctx = getContext();
        if (ctx != null) {
            sp = ctx.getSharedPreferences("user_prefs", Context.MODE_PRIVATE);
            sp.registerOnSharedPreferenceChangeListener(this);
        }

        // 加载并显示用户信息
        loadUserInfo();

        // 为列表设置自定义适配器（显示图标和文字）
        listOptions.setAdapter(new OptionsAdapter());

        // 设置列表项点击事件
        listOptions.setOnItemClickListener((parent, view1, position, id) -> {
            // 检查碎片是否已附加到活动，避免空指针
            if (!isAdded()) return;
            Context context = requireContext();

            switch (position) {
                case 0: // 身份申请选项
                    // 获取用户当前角色
                    String role = sp.getString("role", "");
                    // 仅教师可进入身份申请页面
                    if (!"教师".equals(role != null ? role.trim() : "")) {
                        Toast.makeText(context, "只有教师才能申请组长身份", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    startActivity(new Intent(context, ApplyGroupLeaderActivity.class));
                    break;
                case 1: // 信息修改选项
                    startActivity(new Intent(context, EditInfoActivity.class));
                    break;
            }
        });

        return view;
    }

    /**
     * 从SharedPreferences读取用户信息并更新UI
     * 包括：用户名和头像（优先显示本地图片，无则显示默认头像）
     */
    private void loadUserInfo() {
        // 校验上下文和SharedPreferences是否有效
        if (sp == null || !isAdded()) return;

        // 读取并显示用户名
        String name = sp.getString("name", "姓名");
        tvName.setText(name);

        // 读取并显示头像
        String avatarPath = sp.getString("avatar_path", "");
        if (avatarPath != null && !avatarPath.isEmpty()) {
            // 从本地路径加载头像
            imgAvatar.setImageBitmap(BitmapFactory.decodeFile(avatarPath));
        } else {
            // 显示默认头像
            imgAvatar.setImageResource(R.drawable.anime_avatar);
        }
    }

    /**
     * 监听SharedPreferences数据变化的回调方法
     * 当用户名或头像路径变更时，重新加载用户信息
     * @param sharedPreferences 发生变化的SharedPreferences对象
     * @param key 发生变化的数据键名
     */
    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        // 仅关注用户名和头像路径的变化
        if ("name".equals(key) || "avatar_path".equals(key)) {
            loadUserInfo();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 销毁视图时取消注册监听器，避免内存泄漏
        if (sp != null) {
            sp.unregisterOnSharedPreferenceChangeListener(this);
        }
    }

    /**
     * 自定义列表适配器
     * 用于在ListView中展示带图标的功能选项
     */
    private class OptionsAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            // 返回列表项数量
            return items.length;
        }

        @Override
        public Object getItem(int position) {
            // 返回指定位置的列表项数据
            return items[position];
        }

        @Override
        public long getItemId(int position) {
            // 返回指定位置的列表项ID（直接使用position）
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder holder;
            // 复用视图，优化性能
            if (convertView == null) {
                // 加载列表项布局
                convertView = LayoutInflater.from(requireContext())
                        .inflate(R.layout.item_profile_option, parent, false);
                // 初始化ViewHolder并绑定控件
                holder = new ViewHolder();
                holder.icon = convertView.findViewById(R.id.item_icon);
                holder.title = convertView.findViewById(R.id.item_title);
                convertView.setTag(holder);
            } else {
                // 复用已存在的ViewHolder
                holder = (ViewHolder) convertView.getTag();
            }

            // 设置列表项数据（图标和文字）
            holder.icon.setImageResource(icons[position]);
            holder.title.setText(items[position]);
            return convertView;
        }

        /**
         * 视图持有者
         * 用于缓存列表项中的控件引用，避免重复 findViewById
         */
        class ViewHolder {
            ImageView icon; // 选项图标
            TextView title; // 选项文字
        }
    }
}