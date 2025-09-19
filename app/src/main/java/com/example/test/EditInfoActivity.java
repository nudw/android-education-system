package com.example.test;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 用户信息编辑页面
 * 功能：允许用户修改个人信息（手机号、姓名、邮箱），并提供修改密码入口
 */
public class EditInfoActivity extends AppCompatActivity {

    // 输入控件：手机号、姓名、邮箱
    private EditText etPhone, etName, etEmail;
    // 按钮：提交修改、修改密码
    private Button btnSubmit, btnChangePassword;
    // 返回按钮（图片控件）
    private ImageView btnBack;

    // OkHttp客户端实例，用于网络请求
    private OkHttpClient client = new OkHttpClient();

    // 后端服务基础地址（需替换为实际部署的服务器地址）
    private static final String BASE_URL = "http://your-server-address:8080";

    // 用户相关信息（从本地存储获取）
    private String userId;    // 用户ID（唯一标识）
    private String userRole;  // 用户角色（如普通用户、管理员等）
    private String oldName;   // 原姓名（用于对比或备份）

    /**
     * 页面创建时调用的方法
     * 负责初始化布局、绑定控件、设置事件监听
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 设置当前页面使用的布局文件
        setContentView(R.layout.activity_edit_info);

        // 绑定布局中的控件到Java对象
        etPhone = findViewById(R.id.et_phone);
        etName = findViewById(R.id.et_name);
        etEmail = findViewById(R.id.et_email);
        btnSubmit = findViewById(R.id.btn_submit);
        btnChangePassword = findViewById(R.id.btn_change_password);
        btnBack = findViewById(R.id.back_button_bg);

        // 从SharedPreferences（本地存储）读取已登录用户的信息
        // "user_prefs"是存储文件名，MODE_PRIVATE表示私有模式（仅本应用可访问）
        userId = getSharedPreferences("user_prefs", MODE_PRIVATE).getString("user_id", "");
        userRole = getSharedPreferences("user_prefs", MODE_PRIVATE).getString("role", "");
        oldName = getSharedPreferences("user_prefs", MODE_PRIVATE).getString("name", "");

        // 设置返回按钮点击事件：关闭当前页面，返回上一级
        btnBack.setOnClickListener(v -> finish());

        // 设置提交按钮点击事件：触发信息提交逻辑
        btnSubmit.setOnClickListener(v -> submitInfo());

        // 设置修改密码按钮点击事件：跳转到密码重置页面
        btnChangePassword.setOnClickListener(v -> {
            startActivity(new Intent(EditInfoActivity.this, ResetPasswordActivity.class));
        });
    }

    /**
     * 提交用户信息修改请求
     * 流程：获取输入内容 → 验证合法性 → 构造请求参数 → 发送网络请求 → 处理响应
     */
    private void submitInfo() {
        // 获取输入框中的内容（去除首尾空格）
        String phone = etPhone.getText().toString().trim();
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();

        // 数据验证：若验证失败则直接返回
        if (!validate(phone, name, email)) return;

        try {
            // 构造JSON格式的请求体（与后端接口字段对应）
            JSONObject json = new JSONObject();
            json.put("userId", userId);   // 用户ID（用于后端定位用户）
            json.put("role", userRole);   // 用户角色（可能用于权限控制）
            json.put("phone", phone);     // 新手机号
            json.put("name", name);       // 新姓名
            json.put("email", email);     // 新邮箱

            // 创建请求体：指定数据类型为JSON，内容为上面构造的JSON字符串
            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    json.toString()
            );

            // 构建POST请求：指定接口地址、请求体
            Request request = new Request.Builder()
                    .url(BASE_URL + "/api/user/updateUserInfo") // 完整接口地址
                    .post(body)
                    .build();

            // 发送异步网络请求（避免阻塞主线程）
            client.newCall(request).enqueue(new Callback() {
                /**
                 * 网络请求失败时调用（如网络异常、服务器未响应等）
                 */
                @Override
                public void onFailure(Call call, IOException e) {
                    // 切换到主线程显示提示（UI操作必须在主线程执行）
                    runOnUiThread(() ->
                            Toast.makeText(EditInfoActivity.this, "请求失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }

                /**
                 * 网络请求成功时调用（收到服务器响应）
                 */
                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    // 获取响应内容（若响应体不为空则转为字符串）
                    String respStr = response.body() != null ? response.body().string() : "";
                    try {
                        // 解析响应JSON
                        JSONObject respJson = new JSONObject(respStr);
                        boolean success = respJson.optBoolean("success", false); // 提取"success"字段，默认值为false
                        String message = respJson.optString("message", success ? "更新成功" : "更新失败"); // 提取提示信息

                        // 切换到主线程处理UI逻辑
                        runOnUiThread(() -> {
                            // 显示后端返回的提示信息
                            Toast.makeText(EditInfoActivity.this, message, Toast.LENGTH_SHORT).show();
                            // 若更新成功，同步更新本地存储的用户信息
                            if (success) {
                                getSharedPreferences("user_prefs", MODE_PRIVATE)
                                        .edit()
                                        .putString("name", name) // 更新姓名
                                        .apply(); // 提交修改
                                finish(); // 关闭当前页面，返回上一级
                            }
                        });
                    } catch (Exception e) {
                        // 解析响应失败（如JSON格式错误）
                        runOnUiThread(() ->
                                Toast.makeText(EditInfoActivity.this, "解析响应失败", Toast.LENGTH_SHORT).show());
                    }
                }
            });

        } catch (Exception e) {
            // 构造请求参数失败（如JSON生成异常）
            Toast.makeText(this, "构造请求失败", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 数据合法性校验
     * @param phone 手机号
     * @param name 姓名
     * @param email 邮箱
     * @return 校验通过返回true，否则返回false
     */
    private boolean validate(String phone, String name, String email) {
        // 校验手机号：非空且符合11位数字格式（中国大陆手机号规则）
        if (TextUtils.isEmpty(phone) || !phone.matches("^1\\d{10}$")) {
            etPhone.setError("请输入正确的手机号"); // 在输入框显示错误提示
            return false;
        }
        // 校验姓名：非空
        if (TextUtils.isEmpty(name)) {
            etName.setError("姓名不能为空");
            return false;
        }
        // 校验邮箱：非空且符合邮箱格式
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("邮箱格式不正确");
            return false;
        }
        return true; // 所有校验通过
    }
}