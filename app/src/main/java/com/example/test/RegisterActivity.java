package com.example.test;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 注册界面活动类
 * 处理用户注册流程，包括输入验证、发送验证码、提交注册信息等功能
 */
public class RegisterActivity extends AppCompatActivity {

    // 界面控件
    private ImageView ivBack; // 返回按钮（返回上一界面）
    private EditText etAccount; // 账号输入框（此处用于输入邮箱）
    private EditText etPassword; // 密码输入框
    private EditText etConfirmPassword; // 确认密码输入框
    private EditText etVerificationCode; // 验证码输入框
    private ImageView ivPasswordToggle; // 密码可见性切换按钮
    private ImageView ivConfirmPasswordToggle; // 确认密码可见性切换按钮
    private Button btnSendCode; // 发送验证码按钮
    private Button btnRegister; // 注册按钮
    private CheckBox cbAgreement; // 用户协议勾选框
    private TextView tvGoLogin; // 跳转登录界面的文本

    private OkHttpClient client; // 网络请求客户端实例
    private static final String BASE_API = "https://mock.apipost.net/mock/4f910cf9d878000"; // 后端API基础路径

    // 密码可见性状态标识
    private boolean isPasswordVisible = false; // 密码是否可见（默认不可见）
    private boolean isConfirmPasswordVisible = false; // 确认密码是否可见（默认不可见）
    private CountDownTimer countDownTimer; // 验证码倒计时器（控制按钮重发时间）
    private boolean isCodeSent = false; // 验证码是否已发送（用于注册时校验）

    /**
     * 活动创建时调用的方法
     * 初始化界面布局、HTTP客户端、视图控件和事件监听器
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.register_activity); // 设置布局文件

        initHttpClient(); // 初始化网络请求客户端
        initViews(); // 初始化界面控件
        initListeners(); // 初始化控件事件监听器
    }

    /**
     * 初始化OkHttpClient
     * 配置网络连接、读取、写入的超时时间（均为15秒）
     */
    private void initHttpClient() {
        client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS) // 连接超时时间
                .readTimeout(15, TimeUnit.SECONDS) // 读取数据超时时间
                .writeTimeout(15, TimeUnit.SECONDS) // 写入数据超时时间
                .build();
    }

    /**
     * 初始化界面控件
     * 将代码中的控件变量与XML布局中的控件进行绑定
     */
    private void initViews() {
        ivBack = findViewById(R.id.iv_back);
        etAccount = findViewById(R.id.et_account);
        etPassword = findViewById(R.id.et_password);
        etConfirmPassword = findViewById(R.id.et_confirm_password);
        etVerificationCode = findViewById(R.id.et_verification_code);
        ivPasswordToggle = findViewById(R.id.iv_password_toggle);
        ivConfirmPasswordToggle = findViewById(R.id.iv_confirm_password_toggle);
        btnSendCode = findViewById(R.id.btn_send_code);
        btnRegister = findViewById(R.id.btn_register);
        cbAgreement = findViewById(R.id.cb_agreement);
        tvGoLogin = findViewById(R.id.tv_go_login);
    }

    /**
     * 初始化控件的点击事件监听器
     * 为各按钮、图片等设置点击后的处理逻辑
     */
    private void initListeners() {
        // 返回按钮点击：结束当前活动（返回上一页）
        ivBack.setOnClickListener(v -> finish());
        // 密码可见性切换按钮点击：调用切换密码可见性方法
        ivPasswordToggle.setOnClickListener(v -> togglePasswordVisibility());
        // 确认密码可见性切换按钮点击：调用切换确认密码可见性方法
        ivConfirmPasswordToggle.setOnClickListener(v -> toggleConfirmPasswordVisibility());
        // 发送验证码按钮点击：调用发送验证码方法
        btnSendCode.setOnClickListener(v -> sendVerificationCode());
        // 注册按钮点击：调用执行注册方法
        btnRegister.setOnClickListener(v -> performRegister());
        // 跳转登录文本点击：打开登录界面并结束当前注册界面
        tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(RegisterActivity.this, MainActivity.class));
            finish();
        });
    }

    /**
     * 切换密码输入框的可见性
     * 点击切换按钮时，切换密码的显示/隐藏状态，并更换对应图标
     */
    private void togglePasswordVisibility() {
        if (isPasswordVisible) {
            // 若当前可见，则切换为隐藏状态（密码类型输入框）
            etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            ivPasswordToggle.setImageResource(R.drawable.ic_eye_off); // 显示"闭眼"图标
        } else {
            // 若当前隐藏，则切换为可见状态（普通文本输入框）
            etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            ivPasswordToggle.setImageResource(R.drawable.ic_eye_on); // 显示"睁眼"图标
        }
        isPasswordVisible = !isPasswordVisible; // 反转状态标识
        // 将光标定位到输入框末尾（避免切换时光标位置异常）
        etPassword.setSelection(etPassword.getText().length());
    }

    /**
     * 切换确认密码输入框的可见性
     * 逻辑与密码可见性切换一致，作用于确认密码输入框
     */
    private void toggleConfirmPasswordVisibility() {
        if (isConfirmPasswordVisible) {
            etConfirmPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            ivConfirmPasswordToggle.setImageResource(R.drawable.ic_eye_off);
        } else {
            etConfirmPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            ivConfirmPasswordToggle.setImageResource(R.drawable.ic_eye_on);
        }
        isConfirmPasswordVisible = !isConfirmPasswordVisible;
        etConfirmPassword.setSelection(etConfirmPassword.getText().length());
    }

    /**
     * 发送验证码到用户邮箱
     * 1. 校验邮箱格式合法性
     * 2. 发起网络请求发送验证码
     * 3. 处理请求结果（成功/失败）
     */
    private void sendVerificationCode() {
        String email = etAccount.getText().toString().trim(); // 获取输入的邮箱并去除空格
        // 校验邮箱：为空或格式不正确时提示
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showToast("请输入正确的邮箱地址");
            return;
        }

        // 开始倒计时（防止频繁发送验证码）
        startCountDown();

        // 构建请求体（表单形式，携带邮箱参数）
        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("email", email) // 添加邮箱参数
                .build();

        // 构建发送验证码的网络请求
        Request request = new Request.Builder()
                .url(BASE_API + "/api/user/sendcode?apipost_id=3b60623c30785e") // 发送验证码的接口地址
                .post(requestBody) // 使用POST方法
                .build();

        // 异步执行网络请求
        client.newCall(request).enqueue(new Callback() {
            // 请求失败时回调（如网络异常）
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> { // 切换到UI线程更新界面
                    cancelCountDown(); // 取消倒计时（恢复按钮状态）
                    showToast("网络连接失败");
                });
            }

            // 请求成功时回调
            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String body = response.body().string(); // 获取接口返回的内容
                runOnUiThread(() -> { // 切换到UI线程更新界面
                    if (isSucceed(body)) { // 判断接口返回是否成功
                        isCodeSent = true; // 标记验证码已发送
                        showToast("验证码已发送到您的邮箱");
                    } else {
                        cancelCountDown(); // 失败时取消倒计时
                        showToast("发送验证码失败");
                    }
                });
            }
        });
    }

    /**
     * 启动验证码倒计时
     * 倒计时60秒，期间按钮不可点击，显示剩余时间
     */
    private void startCountDown() {
        btnSendCode.setEnabled(false); // 禁用按钮
        // 初始化倒计时器：总时长60秒，间隔1秒
        countDownTimer = new CountDownTimer(60000, 1000) {
            @SuppressLint("SetTextI18n")
            @Override
            public void onTick(long millisUntilFinished) {
                // 每秒回调一次，更新按钮文本为剩余秒数
                btnSendCode.setText(millisUntilFinished / 1000 + "s后重发");
            }

            @Override
            public void onFinish() {
                // 倒计时结束，恢复按钮状态
                btnSendCode.setEnabled(true);
                btnSendCode.setText("获取验证码");
            }
        }.start(); // 启动倒计时
    }

    /**
     * 取消验证码倒计时
     * 在请求失败或活动销毁时调用，避免内存泄漏
     */
    private void cancelCountDown() {
        if (countDownTimer != null) {
            countDownTimer.cancel(); // 取消倒计时
            btnSendCode.setEnabled(true); // 恢复按钮可点击
            btnSendCode.setText("获取验证码"); // 恢复按钮文本
        }
    }

    /**
     * 执行注册操作
     * 1. 校验表单输入合法性
     * 2. 校验用户是否同意协议
     * 3. 发起注册网络请求
     * 4. 处理注册结果（成功/失败）
     */
    private void performRegister() {
        // 获取各输入框内容（去除空格）
        String account = etAccount.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();
        String code = etVerificationCode.getText().toString().trim();

        // 校验表单输入，若不通过则返回
        if (!validateForm(account, password, confirmPassword, code)) return;
        // 校验是否勾选用户协议
        if (!cbAgreement.isChecked()) {
            showToast("请先同意用户协议");
            return;
        }

        // 注册过程中禁用按钮并修改文本（防止重复点击）
        btnRegister.setEnabled(false);
        btnRegister.setText("注册中...");

        // 构建注册请求体（携带邮箱、密码、验证码）
        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("email", account)
                .addFormDataPart("password", password)
                .addFormDataPart("code", code)
                .build();

        // 构建注册网络请求
        Request request = new Request.Builder()
                .url(BASE_API + "/api/user/register?apipost_id=3b61abe6b0789c") // 注册接口地址
                .post(requestBody) // 使用POST方法
                .build();

        // 异步执行注册请求
        client.newCall(request).enqueue(new Callback() {
            // 请求失败时回调
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> {
                    resetRegisterButton(); // 重置注册按钮状态
                    showToast("网络连接失败");
                });
            }

            // 请求成功时回调
            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String body = response.body().string(); // 获取接口返回内容
                runOnUiThread(() -> {
                    if (isSucceed(body)) { // 判断注册是否成功
                        showToast("注册成功");
                        // 跳转到登录界面，并携带注册的账号
                        Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
                        intent.putExtra("registered_account", account);
                        startActivity(intent);
                        finish(); // 结束当前注册界面
                    } else {
                        resetRegisterButton(); // 注册失败时重置按钮
                        showToast("注册失败");
                    }
                });
            }
        });
    }

    /**
     * 校验表单输入的合法性
     * 包括邮箱格式、密码长度、密码一致性、验证码是否已获取等
     * @param account 账号（邮箱）
     * @param password 密码
     * @param confirmPassword 确认密码
     * @param code 验证码
     * @return 表单是否合法（true：合法；false：不合法）
     */
    private boolean validateForm(String account, String password, String confirmPassword, String code) {
        // 校验邮箱格式
        if (TextUtils.isEmpty(account) || !Patterns.EMAIL_ADDRESS.matcher(account).matches()) {
            showToast("请输入正确的邮箱");
            return false;
        }
        // 校验密码长度（不少于6位）
        if (TextUtils.isEmpty(password) || password.length() < 6) {
            showToast("密码不能少于6位");
            return false;
        }
        // 校验两次输入的密码是否一致
        if (!password.equals(confirmPassword)) {
            showToast("两次输入的密码不一致");
            return false;
        }
        // 校验验证码是否输入且已发送
        if (TextUtils.isEmpty(code) || !isCodeSent) {
            showToast("请先获取验证码并输入");
            return false;
        }
        return true; // 所有校验通过
    }

    /**
     * 判断接口响应是否成功
     * 解析JSON响应，判断"succeed"字段是否为true（或"true"字符串）
     * @param responseBody 接口返回的响应体字符串
     * @return 响应是否成功（true：成功；false：失败）
     */
    private boolean isSucceed(String responseBody) {
        try {
            JSONObject json = new JSONObject(responseBody); // 解析JSON
            if (json.has("succeed")) { // 检查是否包含"succeed"字段
                Object val = json.get("succeed");
                // 若为布尔类型，直接返回；若为字符串，判断是否为"true"
                if (val instanceof Boolean) return (Boolean) val;
                if (val instanceof String) return "true".equalsIgnoreCase((String) val);
            }
        } catch (JSONException e) {
            Log.e("Register", "JSON解析失败: " + e.getMessage()); // 解析异常时打印日志
        }
        return false; // 解析失败或字段不符合时返回失败
    }

    /**
     * 重置注册按钮状态
     * 恢复按钮可点击，并将文本改回"注册"
     */
    private void resetRegisterButton() {
        btnRegister.setEnabled(true);
        btnRegister.setText("注册");
    }

    /**
     * 显示短提示信息
     * @param msg 要显示的提示内容
     */
    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    /**
     * 活动销毁时调用
     * 取消倒计时器，避免内存泄漏
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) countDownTimer.cancel();
    }
}