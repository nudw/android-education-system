package com.example.test;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.Editable;
import android.util.Log;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * 密码重置界面活动类
 * 处理用户密码重置流程，包括发送验证码、密码强度检测、提交重置请求等功能
 */
public class ResetPasswordActivity extends AppCompatActivity {

    // 界面控件
    private ImageView ivBack; // 返回按钮（返回上一界面）
    private ImageView ivNewPasswordToggle; // 新密码可见性切换按钮
    private ImageView ivConfirmNewPasswordToggle; // 确认新密码可见性切换按钮
    private EditText etAccount; // 账号输入框（此处用于输入邮箱）
    private EditText etVerificationCode; // 验证码输入框
    private EditText etNewPassword; // 新密码输入框
    private EditText etConfirmNewPassword; // 确认新密码输入框
    private Button btnSendCode; // 发送验证码按钮
    private Button btnResetPassword; // 重置密码按钮
    private TextView tvPasswordStrength; // 密码强度提示文本
    private TextView tvBackToLogin; // 跳转登录界面的文本

    private OkHttpClient client; // 网络请求客户端实例
    private static final String BASE_API = "https://mock.apipost.net/mock/4f910cf9d878000"; // 后端API基础路径

    // 密码可见性状态标识
    private boolean isNewPasswordVisible = false; // 新密码是否可见（默认不可见）
    private boolean isConfirmNewPasswordVisible = false; // 确认新密码是否可见（默认不可见）
    private CountDownTimer countDownTimer; // 验证码倒计时器（控制按钮重发时间）
    private boolean isCodeSent = false; // 验证码是否已发送（用于重置时校验）

    /**
     * 密码强度枚举
     * 定义弱、中、强三种强度，包含对应的描述和显示颜色
     */
    private enum PasswordStrength {
        WEAK("密码强度：弱（建议包含字母、数字和特殊字符）", "#FF6B6B"),
        MEDIUM("密码强度：中等（可以使用，建议增加特殊字符）", "#FFA726"),
        STRONG("密码强度：强（很好的密码）", "#66BB6A");

        private final String description; // 强度描述文本
        private final String color; // 描述文本的颜色值

        PasswordStrength(String description, String color) {
            this.description = description;
            this.color = color;
        }
    }

    /**
     * 活动创建时调用的方法
     * 初始化界面布局、HTTP客户端、视图控件、事件监听器和密码强度检测
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset_password); // 设置布局文件

        initHttpClient(); // 初始化网络请求客户端
        initViews(); // 初始化界面控件
        initListeners(); // 初始化控件事件监听器
        setupPasswordStrengthChecker(); // 设置密码强度检测监听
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
        etVerificationCode = findViewById(R.id.et_verification_code);
        etNewPassword = findViewById(R.id.et_new_password);
        etConfirmNewPassword = findViewById(R.id.et_confirm_new_password);
        ivNewPasswordToggle = findViewById(R.id.iv_new_password_toggle);
        ivConfirmNewPasswordToggle = findViewById(R.id.iv_confirm_new_password_toggle);
        btnSendCode = findViewById(R.id.btn_send_code);
        btnResetPassword = findViewById(R.id.btn_reset_password);
        tvPasswordStrength = findViewById(R.id.tv_password_strength);
        tvBackToLogin = findViewById(R.id.tv_back_to_login);
    }

    /**
     * 初始化控件的点击事件监听器
     * 为各按钮、图片等设置点击后的处理逻辑
     */
    private void initListeners() {
        // 返回按钮点击：结束当前活动（返回上一页）
        ivBack.setOnClickListener(v -> finish());
        // 新密码可见性切换按钮点击：调用切换新密码可见性方法
        ivNewPasswordToggle.setOnClickListener(v -> toggleNewPasswordVisibility());
        // 确认新密码可见性切换按钮点击：调用切换确认新密码可见性方法
        ivConfirmNewPasswordToggle.setOnClickListener(v -> toggleConfirmNewPasswordVisibility());
        // 发送验证码按钮点击：调用发送验证码方法
        btnSendCode.setOnClickListener(v -> sendVerificationCode());
        // 重置密码按钮点击：调用执行密码重置方法
        btnResetPassword.setOnClickListener(v -> performResetPassword());
        // 跳转登录文本点击：调用返回登录界面方法
        tvBackToLogin.setOnClickListener(v -> backToLogin());
    }

    /**
     * 设置密码强度检测监听
     * 为新密码输入框添加文本变化监听器，实时检测密码强度
     */
    private void setupPasswordStrengthChecker() {
        etNewPassword.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            // 文本变化后触发：检查并更新密码强度
            @Override
            public void afterTextChanged(Editable s) {
                checkPasswordStrength(s.toString());
            }
        });
    }

    /**
     * 检查并更新密码强度显示
     * 根据输入的密码内容，更新强度提示文本和颜色
     * @param password 输入的密码字符串
     */
    private void checkPasswordStrength(String password) {
        if (TextUtils.isEmpty(password)) {
            // 密码为空时显示默认提示
            tvPasswordStrength.setText("密码强度：请设置6-20位密码，包含字母和数字");
            tvPasswordStrength.setTextColor(android.graphics.Color.parseColor("#999999"));
            return;
        }
        // 计算密码强度并更新显示
        PasswordStrength strength = calculatePasswordStrength(password);
        tvPasswordStrength.setText(strength.description);
        tvPasswordStrength.setTextColor(android.graphics.Color.parseColor(strength.color));
    }

    /**
     * 计算密码强度
     * 根据密码长度、包含的字符类型（字母、数字、特殊字符、大小写）评分，判断强度等级
     * @param password 输入的密码字符串
     * @return 密码强度等级（WEAK/MEDIUM/STRONG）
     */
    private PasswordStrength calculatePasswordStrength(String password) {
        // 密码长度不足6位直接判定为弱
        if (password.length() < 6) return PasswordStrength.WEAK;

        // 检查密码包含的字符类型
        boolean hasLetter = Pattern.compile("[a-zA-Z]").matcher(password).find(); // 是否包含字母
        boolean hasDigit = Pattern.compile("\\d").matcher(password).find(); // 是否包含数字
        boolean hasSpecial = Pattern.compile("[^a-zA-Z0-9\\s]").matcher(password).find(); // 是否包含特殊字符
        boolean hasUpperCase = Pattern.compile("[A-Z]").matcher(password).find(); // 是否包含大写字母
        boolean hasLowerCase = Pattern.compile("[a-z]").matcher(password).find(); // 是否包含小写字母

        // 基于字符类型评分（最高4分）
        int score = 0;
        if (hasLetter) score++;
        if (hasDigit) score++;
        if (hasSpecial) score++;
        if (hasUpperCase && hasLowerCase) score++;

        // 根据评分和长度判断强度等级
        if (score >= 4 && password.length() >= 8) return PasswordStrength.STRONG;
        else if (score >= 2 && password.length() >= 8) return PasswordStrength.MEDIUM;
        else return PasswordStrength.WEAK;
    }

    /**
     * 切换新密码输入框的可见性
     * 点击切换按钮时，切换新密码的显示/隐藏状态，并更换对应图标
     */
    private void toggleNewPasswordVisibility() {
        if (isNewPasswordVisible) {
            // 若当前可见，则切换为隐藏状态（密码类型输入框）
            etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            ivNewPasswordToggle.setImageResource(R.drawable.ic_eye_off); // 显示"闭眼"图标
        } else {
            // 若当前隐藏，则切换为可见状态（普通文本输入框）
            etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            ivNewPasswordToggle.setImageResource(R.drawable.ic_eye_on); // 显示"睁眼"图标
        }
        isNewPasswordVisible = !isNewPasswordVisible; // 反转状态标识
        // 将光标定位到输入框末尾
        etNewPassword.setSelection(etNewPassword.getText().length());
    }

    /**
     * 切换确认新密码输入框的可见性
     * 逻辑与新密码可见性切换一致，作用于确认新密码输入框
     */
    private void toggleConfirmNewPasswordVisibility() {
        if (isConfirmNewPasswordVisible) {
            etConfirmNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            ivConfirmNewPasswordToggle.setImageResource(R.drawable.ic_eye_off);
        } else {
            etConfirmNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            ivConfirmNewPasswordToggle.setImageResource(R.drawable.ic_eye_on);
        }
        isConfirmNewPasswordVisible = !isConfirmNewPasswordVisible;
        etConfirmNewPassword.setSelection(etConfirmNewPassword.getText().length());
    }

    /**
     * 发送密码重置验证码到用户邮箱
     * 1. 校验邮箱格式合法性
     * 2. 发起网络请求发送验证码
     * 3. 处理请求结果（成功/失败）
     */
    private void sendVerificationCode() {
        String account = etAccount.getText().toString().trim(); // 获取输入的邮箱并去除空格
        // 校验邮箱：为空或格式不正确时提示
        if (TextUtils.isEmpty(account) || !Patterns.EMAIL_ADDRESS.matcher(account).matches()) {
            showToast("请输入正确邮箱地址");
            return;
        }

        // 开始倒计时（防止频繁发送验证码）
        startCountDown();

        // 构建请求体（表单形式，携带邮箱参数）
        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("account", account) // 添加邮箱参数
                .build();

        // 构建发送验证码的网络请求
        Request request = new Request.Builder()
                .url(BASE_API + "/api/user/send-reset-code?apipost_id=3b57244b307784") // 发送重置验证码的接口地址
                .post(requestBody) // 使用POST方法
                .build();

        // 异步执行网络请求
        client.newCall(request).enqueue(new Callback() {
            // 请求失败时回调（如网络异常）
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> { // 切换到UI线程更新界面
                    cancelCountDown(); // 取消倒计时（恢复按钮状态）
                    showToast("网络连接失败");
                });
            }

            // 请求成功时回调
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String body = response.body().string(); // 获取接口返回的内容
                runOnUiThread(() -> { // 切换到UI线程更新界面
                    if (isSucceed(body)) { // 判断接口返回是否成功
                        isCodeSent = true; // 标记验证码已发送
                        showToast("验证码已发送");
                    } else {
                        cancelCountDown(); // 失败时取消倒计时
                        showToast("发送验证码失败");
                    }
                });
            }
        });
    }

    /**
     * 执行密码重置操作
     * 1. 校验表单输入合法性
     * 2. 显示确认对话框，询问用户是否确认重置
     * 3. 确认后调用实际重置密码的方法
     */
    private void performResetPassword() {
        // 获取各输入框内容（去除空格）
        String account = etAccount.getText().toString().trim();
        String code = etVerificationCode.getText().toString().trim();
        String newPwd = etNewPassword.getText().toString().trim();
        String confirmPwd = etConfirmNewPassword.getText().toString().trim();

        // 校验表单输入，若不通过则返回
        if (!validateForm(account, code, newPwd, confirmPwd)) return;

        // 显示确认对话框，防止误操作
        new AlertDialog.Builder(this)
                .setTitle("确认重置密码")
                .setMessage("确定重置 " + maskAccount(account) + " 的密码吗？") // 显示隐藏部分字符的账号
                .setPositiveButton("确定", (d, w) -> resetPassword(account, code, newPwd)) // 确认后执行重置
                .setNegativeButton("取消", null) // 取消则不操作
                .show();
    }

    /**
     * 校验表单输入的合法性
     * 包括邮箱格式、验证码是否已获取、密码长度、密码一致性等
     * @param account 账号（邮箱）
     * @param code 验证码
     * @param newPwd 新密码
     * @param confirmPwd 确认新密码
     * @return 表单是否合法（true：合法；false：不合法）
     */
    private boolean validateForm(String account, String code, String newPwd, String confirmPwd) {
        // 校验邮箱格式
        if (TextUtils.isEmpty(account) || !Patterns.EMAIL_ADDRESS.matcher(account).matches()) {
            showToast("请输入正确的邮箱");
            return false;
        }
        // 校验验证码是否输入且已发送
        if (TextUtils.isEmpty(code) || !isCodeSent) {
            showToast("请先获取验证码并输入");
            return false;
        }
        // 校验新密码长度（至少6位）
        if (newPwd.length() < 6) {
            showToast("密码至少6位");
            return false;
        }
        // 校验两次输入的新密码是否一致
        if (!newPwd.equals(confirmPwd)) {
            showToast("两次密码不一致");
            return false;
        }
        return true; // 所有校验通过
    }

    /**
     * 隐藏账号（邮箱）的部分字符
     * 保护用户隐私，如将"example@email.com"显示为"exa***@email.com"
     * @param account 原始账号（邮箱）
     * @return 隐藏部分字符后的账号
     */
    private String maskAccount(String account) {
        int atIndex = account.indexOf('@'); // 找到@符号的位置
        // 若@前的字符长度大于3，则隐藏中间部分
        if (atIndex > 3) {
            return account.substring(0, 3) + "***" + account.substring(atIndex);
        }
        return account; // 否则返回原始账号
    }

    /**
     * 实际发起密码重置请求
     * 向服务器提交账号、验证码和新密码，完成密码重置
     * @param account 账号（邮箱）
     * @param code 验证码
     * @param newPwd 新密码
     */
    private void resetPassword(String account, String code, String newPwd) {
        // 重置过程中禁用按钮并修改文本（防止重复点击）
        btnResetPassword.setEnabled(false);
        btnResetPassword.setText("重置中...");

        // 构建重置密码的请求体（携带账号、验证码、新密码）
        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("account", account)
                .addFormDataPart("code", code)
                .addFormDataPart("new_password", newPwd)
                .build();

        // 构建重置密码的网络请求
        Request request = new Request.Builder()
                .url(BASE_API + "/api/user/reset-password?apipost_id=3b5867dcf0781c") // 重置密码的接口地址
                .post(requestBody) // 使用POST方法
                .build();

        // 异步执行重置请求
        client.newCall(request).enqueue(new Callback() {
            // 请求失败时回调
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    resetPasswordButton(); // 重置按钮状态
                    showToast("网络连接失败");
                });
            }

            // 请求成功时回调
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String body = response.body().string(); // 获取接口返回内容
                runOnUiThread(() -> {
                    if (isSucceed(body)) { // 判断重置是否成功
                        showSuccessDialog(); // 显示重置成功对话框
                    } else {
                        resetPasswordButton(); // 重置失败时重置按钮
                        showToast("重置失败");
                    }
                });
            }
        });
    }

    /**
     * 统一判断接口响应是否成功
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
            Log.e("ResetPassword", "JSON解析失败: " + e.getMessage()); // 解析异常时打印日志
        }
        return false; // 解析失败或字段不符合时返回失败
    }

    /**
     * 启动验证码倒计时
     * 倒计时60秒，期间按钮不可点击，显示剩余时间
     */
    private void startCountDown() {
        btnSendCode.setEnabled(false); // 禁用按钮
        // 初始化倒计时器：总时长60秒，间隔1秒
        countDownTimer = new CountDownTimer(60000, 1000) {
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
     * 重置密码按钮状态
     * 恢复按钮可点击，并将文本改回"重置密码"
     */
    private void resetPasswordButton() {
        btnResetPassword.setEnabled(true);
        btnResetPassword.setText("重置密码");
    }

    /**
     * 显示密码重置成功对话框
     * 提示用户重置成功，并提供"去登录"按钮跳转至登录界面
     */
    private void showSuccessDialog() {
        new AlertDialog.Builder(this)
                .setTitle("重置成功")
                .setMessage("密码已重置，请用新密码登录")
                .setPositiveButton("去登录", (d, w) -> backToLogin()) // 点击后跳转登录
                .setCancelable(false) // 不可通过点击外部取消
                .show();
    }

    /**
     * 返回登录界面
     * 启动登录界面（MainActivity），并结束当前活动
     */
    private void backToLogin() {
        Intent intent = new Intent(this, MainActivity.class);
        // 设置标志：清除栈顶所有活动，只保留登录界面（避免返回时回到重置界面）
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish(); // 结束当前活动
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