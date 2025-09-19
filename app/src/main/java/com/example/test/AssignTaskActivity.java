package com.example.test;

import android.os.Bundle;
import android.widget.*;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import okhttp3.*;

/**
 * 组长任务分配页面（AssignTaskActivity）
 * 核心功能：供组长角色用户，将试卷任务分配给教师
 * 业务流程：读取当前组长信息 → 加载剩余试卷数/教师列表 → 接收用户输入（选择教师+分配数量） → 提交分配请求
 * 网络交互：所有接口均采用POST方式，需携带当前组长ID（userId）进行身份关联
 */
public class AssignTaskActivity extends AppCompatActivity {

    // 显示"剩余可分配试卷数量"的文本控件
    private TextView tvPaperCount;
    // 下拉选择器：展示可分配任务的教师姓名列表
    private Spinner spinnerTeacher;
    // 输入框：供组长填写"分配给选中教师的试卷数量"
    private EditText etCount;

    // 存储教师ID的列表：与spinnerTeacher的"教师姓名"一一对应（提交时需传教师ID，而非姓名）
    private final ArrayList<Integer> teacherIds = new ArrayList<>();
    // 全局OkHttp客户端实例：复用客户端，减少资源消耗，用于发起所有网络请求
    private final OkHttpClient client = new OkHttpClient();

    // 真实后端服务基础地址：需替换为项目实际的后端域名/IP+端口
    private static final String BASE_URL = "http://your-server-address:8080";

    // 当前登录用户（组长）的核心信息：从SharedPreferences读取
    private String userId;    // 组长ID（用于接口身份验证和请求关联）
    private String userName;  // 组长姓名（当前页面暂未直接使用，预留扩展）
    private String userRole;  // 组长角色（当前页面暂未直接使用，预留权限校验扩展）

    /**
     * Activity创建生命周期：初始化页面核心逻辑
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 加载当前页面的布局文件
        setContentView(R.layout.activity_assign_task);

        // 1. 绑定布局中的UI控件
        bindViews();
        // 2. 从SharedPreferences读取当前登录用户（组长）的信息
        loadCurrentUserInfo();
        // 3. 绑定按钮点击事件（取消/确认）
        setButtonListeners();
        // 4. 加载初始数据：剩余试卷数 + 可分配教师列表
        loadInitialData();
    }

    /**
     * 绑定布局中的UI控件：将代码中的变量与XML布局的控件关联
     */
    private void bindViews() {
        tvPaperCount = findViewById(R.id.tv_paper_count);
        spinnerTeacher = findViewById(R.id.spinner_teacher);
        etCount = findViewById(R.id.et_paper_count);
        // 取消按钮：无需单独定义成员变量，直接绑定事件
        Button btnCancel = findViewById(R.id.btn_cancel);
        // 确认按钮：无需单独定义成员变量，直接绑定事件
        Button btnConfirm = findViewById(R.id.btn_confirm);
    }

    /**
     * 从SharedPreferences读取当前登录用户（组长）的信息
     * 数据来源：用户登录时存入"user_prefs"的共享偏好文件
     */
    private void loadCurrentUserInfo() {
        userId = getSharedPreferences("user_prefs", MODE_PRIVATE)
                .getString("user_id", "");  // 组长ID：为空时需后续处理（如提示重新登录）
        userName = getSharedPreferences("user_prefs", MODE_PRIVATE)
                .getString("name", "");    // 组长姓名
        userRole = getSharedPreferences("user_prefs", MODE_PRIVATE)
                .getString("role", "");    // 组长角色（如"group_leader"）
    }

    /**
     * 绑定按钮点击事件：处理取消和确认操作
     */
    private void setButtonListeners() {
        // 取消按钮：点击直接关闭当前页面
        findViewById(R.id.btn_cancel).setOnClickListener(v -> finish());
        // 确认按钮：点击触发"提交任务分配请求"
        findViewById(R.id.btn_confirm).setOnClickListener(v -> sendAssignRequest());
    }

    /**
     * 加载页面初始数据：剩余试卷数 + 教师列表
     * 两个请求并行发起，确保页面打开后快速展示核心数据
     */
    private void loadInitialData() {
        loadPaperCount();     // 加载剩余可分配试卷数
        loadTeacherList();    // 加载可分配任务的教师列表
    }

    /**
     * POST请求：获取当前组长可分配的"剩余试卷数量"
     * 接口：BASE_URL + "/api/tasks/papers/remaining"
     * 请求参数：userId（当前组长ID，用于后端校验权限和统计剩余量）
     */
    private void loadPaperCount() {
        try {
            // 1. 构造请求体：JSON格式携带组长ID
            JSONObject json = new JSONObject();
            json.put("userId", userId);  // 关键参数：关联当前请求的组长身份

            // 2. 创建RequestBody：指定媒体类型为JSON，传入JSON字符串
            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    json.toString()
            );

            // 3. 构造POST请求：指定接口URL、请求体
            Request request = new Request.Builder()
                    .url(BASE_URL + "/api/tasks/papers/remaining")
                    .post(body)
                    .build();

            // 4. 发起异步网络请求（避免阻塞主线程）
            client.newCall(request).enqueue(new Callback() {
                // 请求失败（如网络异常、连接超时）
                @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    // 切回主线程更新UI（Toast提示）
                    runOnUiThread(() ->
                            Toast.makeText(AssignTaskActivity.this, "获取试卷失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }

                // 请求成功（收到后端响应）
                @Override public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    // 先判断响应状态码（200-299为成功）
                    if (!response.isSuccessful()) {
                        runOnUiThread(() ->
                                Toast.makeText(AssignTaskActivity.this, "获取试卷失败: " + response.code(), Toast.LENGTH_SHORT).show());
                        return;
                    }

                    // 5. 解析响应数据：提取"count"字段（剩余试卷数）
                    String jsonResp = response.body() != null ? response.body().string() : "";
                    try {
                        JSONObject respObj = new JSONObject(jsonResp);
                        // 从响应中获取剩余试卷数，默认值为0（避免解析失败时显示异常）
                        final int remainingCount = respObj.optInt("count", 0);
                        // 切回主线程更新UI：展示剩余试卷数
                        runOnUiThread(() ->
                                tvPaperCount.setText("剩余试卷数目: " + remainingCount + "份"));
                    } catch (Exception e) {
                        // JSON解析失败（如后端返回格式异常）
                        runOnUiThread(() ->
                                Toast.makeText(AssignTaskActivity.this, "解析试卷数量失败", Toast.LENGTH_SHORT).show());
                    }
                }
            });

        } catch (Exception e) {
            // 构造请求体时的异常（如JSON格式错误）
            e.printStackTrace();
        }
    }

    /**
     * POST请求：获取当前组长可分配任务的"教师列表"
     * 接口：BASE_URL + "/api/teachers/list"
     * 请求参数：userId（当前组长ID，用于后端筛选该组长可管理的教师）
     */
    private void loadTeacherList() {
        try {
            // 1. 构造请求体：JSON格式携带组长ID
            JSONObject json = new JSONObject();
            json.put("userId", userId);  // 关键参数：后端根据组长ID返回其可管理的教师

            // 2. 创建RequestBody：指定媒体类型为JSON
            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    json.toString()
            );

            // 3. 构造POST请求：指定教师列表接口URL
            Request request = new Request.Builder()
                    .url(BASE_URL + "/api/teachers/list")
                    .post(body)
                    .build();

            // 4. 发起异步网络请求
            client.newCall(request).enqueue(new Callback() {
                // 请求失败
                @Override public void onFailure(Call call, IOException e) {
                    runOnUiThread(() ->
                            Toast.makeText(AssignTaskActivity.this, "获取教师失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }

                // 请求成功
                @Override public void onResponse(Call call, Response response) throws IOException {
                    if (!response.isSuccessful()) {
                        runOnUiThread(() ->
                                Toast.makeText(AssignTaskActivity.this, "获取教师失败: " + response.code(), Toast.LENGTH_SHORT).show());
                        return;
                    }

                    // 5. 解析响应数据：后端返回JSON数组（教师列表）
                    String jsonResp = response.body() != null ? response.body().string() : "";
                    try {
                        JSONArray teacherArray = new JSONArray(jsonResp);
                        // 存储教师姓名的列表（用于Spinner显示）
                        final ArrayList<String> teacherNames = new ArrayList<>();
                        // 清空历史教师ID列表（避免数据重复）
                        teacherIds.clear();

                        // 遍历教师数组，提取每个教师的ID和姓名
                        for (int i = 0; i < teacherArray.length(); i++) {
                            JSONObject teacherObj = teacherArray.getJSONObject(i);
                            teacherIds.add(teacherObj.getInt("id"));          // 存储教师ID（提交时用）
                            teacherNames.add(teacherObj.getString("name"));  // 存储教师姓名（显示用）
                        }

                        // 6. 切回主线程更新Spinner：设置教师列表适配器
                        runOnUiThread(() -> {
                            // 创建Spinner适配器：使用系统默认下拉样式
                            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                                    AssignTaskActivity.this,
                                    android.R.layout.simple_spinner_item,
                                    teacherNames
                            );
                            // 设置下拉列表的样式
                            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                            // 给Spinner设置适配器
                            spinnerTeacher.setAdapter(adapter);
                            // 若教师列表非空，默认选中第一个教师
                            if (!teacherNames.isEmpty()) {
                                spinnerTeacher.setSelection(0);
                            }
                        });

                    } catch (Exception e) {
                        // JSON解析失败（如后端返回非数组格式）
                        runOnUiThread(() ->
                                Toast.makeText(AssignTaskActivity.this, "解析教师列表失败", Toast.LENGTH_SHORT).show());
                    }
                }
            });

        } catch (Exception e) {
            // 构造请求体异常
            e.printStackTrace();
        }
    }

    /**
     * POST请求：提交任务分配请求（核心业务方法）
     * 接口：BASE_URL + "/api/tasks/assign"
     * 前置校验：选择教师、输入有效数量 → 构造请求参数 → 提交后端
     */
    private void sendAssignRequest() {
        // 1. 校验：是否选择了教师（Spinner选中位置≥0）
        int selectedTeacherIndex = spinnerTeacher.getSelectedItemPosition();
        if (selectedTeacherIndex < 0) {
            Toast.makeText(this, "请选择教师", Toast.LENGTH_SHORT).show();
            return;
        }

        // 2. 校验：是否输入了分配数量（输入框非空）
        String assignCountStr = etCount.getText().toString().trim();
        if (assignCountStr.isEmpty()) {
            Toast.makeText(this, "请输入分配数量", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            // 3. 数据转换：获取选中教师的ID + 解析分配数量（确保为整数）
            int targetTeacherId = teacherIds.get(selectedTeacherIndex);  // 从列表中获取选中教师的ID
            int assignCount = Integer.parseInt(assignCountStr);          // 转换分配数量为整数

            // 4. 构造请求体：携带分配相关的核心参数
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("assignerId", userId);    // 分配人ID（当前组长ID）
            jsonBody.put("teacherId", targetTeacherId);  // 被分配教师ID
            jsonBody.put("count", assignCount);    // 分配的试卷数量

            // 5. 创建RequestBody：JSON格式
            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    jsonBody.toString()
            );

            // 6. 构造POST请求：指定分配接口URL
            Request request = new Request.Builder()
                    .url(BASE_URL + "/api/tasks/assign")
                    .post(body)
                    .build();

            // 7. 发起异步请求：提交分配指令
            client.newCall(request).enqueue(new Callback() {
                // 请求失败
                @Override public void onFailure(Call call, IOException e) {
                    runOnUiThread(() ->
                            Toast.makeText(AssignTaskActivity.this, "提交失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }

                // 请求成功
                @Override public void onResponse(Call call, Response response) throws IOException {
                    // 解析后端返回的结果（成功/失败信息）
                    String respStr = response.body() != null ? response.body().string() : "";
                    try {
                        JSONObject respJson = new JSONObject(respStr);
                        boolean isSuccess = respJson.optBoolean("success", false);  // 是否分配成功
                        // 提取后端返回的提示信息，默认值为"分配成功"/"分配失败"
                        String tips = respJson.optString("message", isSuccess ? "分配成功" : "分配失败");

                        // 8. 切回主线程处理结果
                        runOnUiThread(() -> {
                            Toast.makeText(AssignTaskActivity.this, tips, Toast.LENGTH_SHORT).show();
                            // 若分配成功，关闭当前页面（返回上一级）
                            if (isSuccess) {
                                finish();
                            }
                        });
                    } catch (Exception e) {
                        // 解析结果失败（后端返回格式异常）
                        runOnUiThread(() ->
                                Toast.makeText(AssignTaskActivity.this, "解析提交结果失败", Toast.LENGTH_SHORT).show());
                    }
                }
            });

        } catch (NumberFormatException e) {
            // 分配数量解析失败（输入非整数，如"abc"）
            Toast.makeText(this, "请输入有效数量", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            // 其他异常（如构造请求体失败）
            e.printStackTrace();
            Toast.makeText(this, "提交失败", Toast.LENGTH_SHORT).show();
        }
    }
}