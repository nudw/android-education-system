package com.example.test;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

/**
 * 主界面Activity：统一管理三种用户身份（管理员/教师/组长）的首页逻辑
 * 核心功能：
 * 1. 实现沉浸式全屏显示（适配不同Android版本）
 * 2. 底部导航栏切换（首页/个人中心）
 * 3. Fragment状态的保存与恢复（应对Activity重建场景）
 */
public class HomeActivity extends AppCompatActivity {

    // 底部导航图标数组：存储首页和个人中心的图标控件
    private ImageView[] icons;
    // 底部导航文字数组：存储首页和个人中心的文字控件
    private TextView[] texts;
    // 底部导航项：首页Tab容器
    private LinearLayout tabHome;
    // 底部导航项：个人中心Tab容器
    private LinearLayout tabProfile;

    // 首页Fragment：根据用户角色显示不同内容（管理员/教师/组长/默认）
    private Fragment homeFragment;
    // 个人中心Fragment：所有角色共用的个人信息页面
    private Fragment profileFragment;

    // 当前用户身份标识（从登录页传递或本地缓存获取）
    private String role;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 加载布局文件
        setContentView(R.layout.activity_home);

        // 获取用户角色信息：优先从启动当前Activity的Intent中获取
        Intent intent = getIntent();
        if (intent != null && intent.hasExtra("role")) {
            role = intent.getStringExtra("role");
        }
        // 若Intent中无角色信息，则从本地SharedPreferences缓存中获取
        if (TextUtils.isEmpty(role)) {
            role = getSharedPreferences("user_prefs", MODE_PRIVATE)
                    .getString("role", "");
        }

        // 初始化底部导航栏的UI控件
        initViews();

        // 根据 savedInstanceState 判断是否是首次创建（null为首次）
        if (savedInstanceState == null) {
            // 首次进入：初始化并预加载所有Fragment（提高切换流畅度）
            initAndPreloadFragments();
        } else {
            // 非首次进入（如屏幕旋转导致Activity重建）：恢复之前保存的Fragment状态
            restoreFragments(savedInstanceState);
        }

        // 默认选中首页Tab
        setTabSelected(0);

        // 绑定底部导航点击事件：点击首页Tab切换到首页
        tabHome.setOnClickListener(v -> setTabSelected(0));
        // 绑定底部导航点击事件：点击个人中心Tab切换到个人中心
        tabProfile.setOnClickListener(v -> setTabSelected(1));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 确保Activity在前台时保持沉浸式状态（避免从后台返回时状态栏重新显示）
        enterImmersiveMode();
    }

    /**
     * 进入沉浸式全屏模式：隐藏状态栏和导航栏，仅在滑动时短暂显示
     * 适配Android 11及以上（API 30+）和低版本系统的不同实现方式
     */
    private void enterImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11及以上：使用WindowInsetsController控制系统栏
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                // 隐藏状态栏和导航栏
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                // 设置系统栏行为：滑动时短暂显示，之后自动隐藏
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                );
            }
        } else {
            // Android 10及以下：使用SYSTEM_UI_FLAG标志控制
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION  // 布局延伸至导航栏区域
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN         // 布局延伸至状态栏区域
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION           // 隐藏导航栏
                    | View.SYSTEM_UI_FLAG_FULLSCREEN                // 隐藏状态栏
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;         // 沉浸式粘性模式（点击屏幕不会永久显示系统栏）

            // 应用标志到当前窗口的DecorView
            getWindow().getDecorView().setSystemUiVisibility(flags);

            // 监听系统栏显示状态变化：若系统栏被显示，则重新隐藏
            getWindow().getDecorView().setOnSystemUiVisibilityChangeListener(visibility -> {
                if ((visibility & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
                    getWindow().getDecorView().setSystemUiVisibility(flags);
                }
            });
        }
    }

    /**
     * 初始化底部导航栏的UI控件：将图标和文字控件绑定到数组中
     * 便于后续统一管理选中/未选中状态
     */
    private void initViews() {
        icons = new ImageView[]{
                findViewById(R.id.icon_home),      // 首页图标
                findViewById(R.id.icon_profile)    // 个人中心图标
        };
        texts = new TextView[]{
                findViewById(R.id.text_home),      // 首页文字
                findViewById(R.id.text_profile)    // 个人中心文字
        };
        tabHome = findViewById(R.id.tab_home);        // 首页Tab容器
        tabProfile = findViewById(R.id.tab_profile);  // 个人中心Tab容器
    }

    /**
     * 初始化并预加载所有Fragment：
     * 1. 根据用户角色创建对应的首页Fragment
     * 2. 创建个人中心Fragment
     * 3. 将所有Fragment添加到容器中并默认隐藏（仅在选中时显示）
     */
    private void initAndPreloadFragments() {
        // 防止角色为null导致空指针（默认设为空字符串）
        if (role == null) role = "";

        // 根据用户角色初始化对应的首页Fragment
        switch (role) {
            case MainActivity.ROLE_ADMIN:
                homeFragment = new AdminHomeFragment();      // 管理员首页
                break;
            case MainActivity.ROLE_TEACHER:
                homeFragment = new TeacherHomeFragment();    // 教师首页
                break;
            case MainActivity.ROLE_GROUP_LEADER:
                homeFragment = new LeaderHomeFragment();     // 组长首页
                break;
            default:
                // 未识别角色时加载默认首页，并提示用户
                homeFragment = new DefaultHomeFragment();
                Toast.makeText(this, "未识别的角色，加载默认首页", Toast.LENGTH_SHORT).show();
                break;
        }
        // 初始化个人中心Fragment（所有角色共用）
        profileFragment = new ProfileFragment();

        // 开启Fragment事务管理
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        // 添加首页Fragment到容器并默认隐藏
        transaction.add(R.id.fragment_container, homeFragment).hide(homeFragment);
        // 添加个人中心Fragment到容器并默认隐藏
        transaction.add(R.id.fragment_container, profileFragment).hide(profileFragment);
        // 提交事务
        transaction.commit();
    }

    /**
     * 切换底部导航选中状态：
     * 1. 保持沉浸式模式
     * 2. 隐藏所有已显示的Fragment
     * 3. 重置底部导航的选中状态
     * 4. 显示选中Tab对应的Fragment并更新UI状态
     * @param index 选中的Tab索引（0：首页；1：个人中心）
     */
    private void setTabSelected(int index) {
        // 切换时确保保持沉浸式状态
        enterImmersiveMode();

        // 开启Fragment事务
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        // 先隐藏所有Fragment（避免多个Fragment同时显示）
        hideAllFragments(transaction);
        // 重置底部导航的选中状态（清除之前的选中效果）
        resetTabStatus();

        // 根据索引处理不同Tab的选中逻辑
        if (index == 0) {
            // 选中首页：更新图标和文字为选中状态
            icons[0].setSelected(true);
            texts[0].setSelected(true);
            // 显示首页Fragment（若已初始化）
            if (homeFragment != null) {
                transaction.show(homeFragment);
            } else {
                // 异常处理：首页Fragment未加载时提示
                Toast.makeText(this, "首页未加载", Toast.LENGTH_SHORT).show();
            }
        } else if (index == 1) {
            // 选中个人中心：更新图标和文字为选中状态
            icons[1].setSelected(true);
            texts[1].setSelected(true);
            // 显示个人中心Fragment（若已初始化）
            if (profileFragment != null) {
                transaction.show(profileFragment);
            }
        }

        // 提交事务（允许状态丢失，避免在Activity状态保存后提交导致崩溃）
        transaction.commitAllowingStateLoss();
    }

    /**
     * 隐藏所有已添加的Fragment：在切换Tab时调用，确保界面整洁
     * @param transaction Fragment事务对象（避免重复创建）
     */
    private void hideAllFragments(FragmentTransaction transaction) {
        if (homeFragment != null) transaction.hide(homeFragment);
        if (profileFragment != null) transaction.hide(profileFragment);
    }

    /**
     * 重置底部导航的选中状态：将所有图标和文字设置为未选中
     */
    private void resetTabStatus() {
        for (ImageView icon : icons) icon.setSelected(false);
        for (TextView text : texts) text.setSelected(false);
    }

    /**
     * 保存Fragment状态：在Activity即将被销毁时调用（如屏幕旋转）
     * 将当前Fragment实例存入Bundle，便于后续恢复
     * @param outState 存储状态的Bundle对象
     */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        // 保存首页Fragment实例
        if (homeFragment != null) {
            getSupportFragmentManager().putFragment(outState, "homeFragment", homeFragment);
        }
        // 保存个人中心Fragment实例
        if (profileFragment != null) {
            getSupportFragmentManager().putFragment(outState, "profileFragment", profileFragment);
        }
    }

    /**
     * 恢复Fragment状态：在Activity重建时调用（如屏幕旋转后）
     * 从Bundle中取出之前保存的Fragment实例，避免重复创建
     * @param savedInstanceState 存储了之前状态的Bundle对象
     */
    private void restoreFragments(Bundle savedInstanceState) {
        homeFragment = getSupportFragmentManager().getFragment(savedInstanceState, "homeFragment");
        profileFragment = getSupportFragmentManager().getFragment(savedInstanceState, "profileFragment");
    }
}