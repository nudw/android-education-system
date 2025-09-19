package com.example.test;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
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
 * 组长身份申请
 * 采用真实后台交互，提交教师升级申请
 */
public class ApplyGroupLeaderActivity extends AppCompatActivity {

    private EditText etApplyReason;
    private Button btnSubmitApply;

    private final OkHttpClient client = new OkHttpClient();

    // 真实接口地址，你需要替换成你项目的 API 地址
    private static final String BASE_URL = "https://你的真实后端地址";
    private static final String API_APPLY_GROUP_LEADER = "/api/groupLeader/apply";

    private String teacherRole;
    private String teacherName;
    private String teacherId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apply_group_leader);

        // 从 SharedPreferences 获取当前登录教师信息
        teacherRole = getSharedPreferences("user_prefs", MODE_PRIVATE)
                .getString("role", "");
        teacherName = getSharedPreferences("user_prefs", MODE_PRIVATE)
                .getString("name", "");
        teacherId = getSharedPreferences("user_prefs", MODE_PRIVATE)
                .getString("user_id", "");

        initViews();
        setSubmitClickListener();
    }

    /** 初始化UI组件 */
    private void initViews() {
        etApplyReason = findViewById(R.id.et_apply_reason);
        btnSubmitApply = findViewById(R.id.btn_submit_apply);
    }

    /** 设置提交按钮点击事件 */
    private void setSubmitClickListener() {
        btnSubmitApply.setOnClickListener(v -> submitApply());
    }

    /** 验证并提交申请 */
    private void submitApply() {
        String applyReason = etApplyReason.getText().toString().trim();

        if (applyReason.isEmpty()) {
            Toast.makeText(this, "请填写申请理由", Toast.LENGTH_SHORT).show();
            return;
        }
        if (applyReason.length() < 10) {
            Toast.makeText(this, "申请理由至少需要10个字符", Toast.LENGTH_SHORT).show();
            return;
        }

        if (teacherId.isEmpty() || teacherName.isEmpty()) {
            Toast.makeText(
                    this,
                    "未获取到教师信息，请重新登录",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Toast.makeText(this, "正在提交申请...", Toast.LENGTH_SHORT).show();
        btnSubmitApply.setEnabled(false);

        postApplyToServer(teacherId, teacherName, teacherRole, applyReason);
    }

    /** 调用真实后端接口提交申请 */
    private void postApplyToServer(String userId, String name, String role, String reason) {
        try {
            JSONObject json = new JSONObject();
            json.put("userId", userId);
            json.put("name", name);
            json.put("currentRole", role); // 现有角色，比如teacher
            json.put("applyReason", reason);

            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    json.toString()
            );

            String url = BASE_URL + API_APPLY_GROUP_LEADER;
            Request request = new Request.Builder()
                    .url(url)
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    runOnUiThread(() -> {
                        Toast.makeText(
                                ApplyGroupLeaderActivity.this,
                                "网络请求失败，请检查网络",
                                Toast.LENGTH_LONG
                        ).show();
                        btnSubmitApply.setEnabled(true);
                    });
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    runOnUiThread(() -> btnSubmitApply.setEnabled(true));
                    if (response.isSuccessful()) {
                        runOnUiThread(() -> {
                            Toast.makeText(
                                    ApplyGroupLeaderActivity.this,
                                    "申请已提交，请等待管理员审核",
                                    Toast.LENGTH_LONG
                            ).show();
                            finish();
                        });
                    } else {
                        runOnUiThread(() -> Toast.makeText(
                                ApplyGroupLeaderActivity.this,
                                "提交失败，服务器返回：" + response.code(),
                                Toast.LENGTH_LONG
                        ).show());
                    }
                }
            });

        } catch (Exception e) {
            runOnUiThread(() -> {
                Toast.makeText(
                        ApplyGroupLeaderActivity.this,
                        "提交失败: 数据异常",
                        Toast.LENGTH_LONG
                ).show();
                btnSubmitApply.setEnabled(true);
            });
            e.printStackTrace();
        }
    }
}
