package com.example.test;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import okhttp3.*;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;

public class MainActivity extends AppCompatActivity {

    // ✅ 方法一：把常量定义成 public static final
    public static final String ROLE_ADMIN = "admin";
    public static final String ROLE_TEACHER = "teacher";
    public static final String ROLE_GROUP_LEADER = "leader";

    private EditText etAccount, etPassword;
    private Button btnLogin, btnRegister, bforgetfulness;
    private ImageView ivBack, ivPasswordToggle;

    private final OkHttpClient client = new OkHttpClient();
    private static final String BASE_URL = "https://mock.apipost.net/mock/4f910cf9d878000/api/login?apipost_id=3b35d4aa30706f";
    private boolean isPasswordVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        initViews();
        setClickListeners();
    }

    private void initViews() {
        etAccount = findViewById(R.id.et_account);
        etPassword = findViewById(R.id.et_password);
        btnLogin = findViewById(R.id.btn_login);
        btnRegister = findViewById(R.id.btn_register);
        bforgetfulness = findViewById(R.id.btn_forget_password);
        ivBack = findViewById(R.id.iv_back);
        ivPasswordToggle = findViewById(R.id.iv_password_toggle);
    }

    private void setClickListeners() {
        btnLogin.setOnClickListener(v -> {
            String account = etAccount.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (account.isEmpty()) {
                Toast.makeText(this, "请输入账号", Toast.LENGTH_SHORT).show();
                return;
            }
            if (password.isEmpty()) {
                Toast.makeText(this, "请输入密码", Toast.LENGTH_SHORT).show();
                return;
            }
            sendLoginRequest(account, password);
        });

        btnRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));

        bforgetfulness.setOnClickListener(v ->
                startActivity(new Intent(this, ResetPasswordActivity.class)));

        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }

        ivPasswordToggle.setOnClickListener(v -> togglePasswordVisibility());
    }

    private void togglePasswordVisibility() {
        if (isPasswordVisible) {
            etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            ivPasswordToggle.setImageResource(R.drawable.ic_eye_off);
        } else {
            etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            ivPasswordToggle.setImageResource(R.drawable.ic_eye_on);
        }
        isPasswordVisible = !isPasswordVisible;
        etPassword.setSelection(etPassword.getText().length());
    }

    private void sendLoginRequest(String account, String password) {
        btnLogin.setEnabled(false);
        btnLogin.setText("登录中...");

        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("account", account)
                .addFormDataPart("password", password)
                .build();

        Request request = new Request.Builder()
                .url(BASE_URL)
                .post(requestBody)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> {
                    resetLoginButton();
                    Toast.makeText(MainActivity.this, "网络连接失败", Toast.LENGTH_SHORT).show();
                });
            }

            @Override public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String responseBody = response.body().string();
                runOnUiThread(() -> {
                    resetLoginButton();
                    handleLoginResponse(response.code(), responseBody);
                });
            }
        });
    }

    private void resetLoginButton() {
        btnLogin.setEnabled(true);
        btnLogin.setText("登录");
    }

    private void handleLoginResponse(int statusCode, String responseBody) {
        try {
            JSONObject jsonResponse = new JSONObject(responseBody);
            if (statusCode == 200 && jsonResponse.optBoolean("succeed", false)) {

                String tea_job = jsonResponse.optString("user_role", "");
                String tea_name = jsonResponse.optString("name", "未知姓名");
                String tra_id = jsonResponse.optString("user_id", ""); // 教师或用户唯一ID

                // 保存到 SharedPreferences
                getSharedPreferences("user_prefs", MODE_PRIVATE)
                        .edit()
                        .putString("role", tea_job)
                        .putString("name", tea_name)
                        .putString("user_id", tra_id)
                        .apply();

                // 跳转到 HomeActivity
                Intent intent = new Intent(this, HomeActivity.class);
                intent.putExtra("role", tea_job);
                startActivity(intent);

                overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
                finish();

            } else {
                Toast.makeText(this, "账号或密码错误", Toast.LENGTH_SHORT).show();
            }
        } catch (JSONException e) {
            Toast.makeText(this, "服务器响应异常", Toast.LENGTH_SHORT).show();
        }
    }
}
