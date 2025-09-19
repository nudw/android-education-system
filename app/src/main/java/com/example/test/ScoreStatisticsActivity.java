package com.example.test;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.test.StudentExamData.ScoreInfo;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 成绩统计Activity
 * 功能：展示学生试卷信息、录入/编辑分数、通过OCR识别试卷信息自动填充数据、保存成绩到服务器
 */
public class ScoreStatisticsActivity extends AppCompatActivity {

    // UI组件
    private ImageView paperImageView; // 试卷图片展示
    private EditText tvClass, tvStudentId, tvStudentName; // 班级、学号、姓名输入框
    private LinearLayout llScoreList; // 分数列表容器
    private TextView tvTotalScore; // 总分显示
    private Button btnPrev, btnConfirm, btnNext, btnOcrRecognize; // 上一个、确认保存、下一个、OCR识别按钮

    // 数据存储
    private final List<EditText> scoreEditTextList = new ArrayList<>(); // 存储各题分数输入框的列表
    private List<StudentExamData> studentExamDataList = new ArrayList<>(); // 所有学生的考试数据列表
    private int currentIndex = 0; // 当前显示的学生索引

    // 网络请求客户端
    private final OkHttpClient client = new OkHttpClient();

    // 后端API地址（调试时替换为实际地址）
    private static final String BASE_URL = "https://mock.apipost.net/mock/4f910cf9d878000";
    private static final String API_GET_ASSIGNED = "/api/exams/assigned/%s?apipost_id=3caf5b8fb3f002"; // 获取分配给教师的试卷接口
    private static final String API_POST_UPDATE = "/api/exams/students/%s?apipost_id=3cb43743b3f012"; // 更新学生成绩接口

    // 教师信息（从本地存储获取）
    private String teacherId; // 教师ID
    private String teacherName; // 教师姓名
    private String teacherRole; // 教师角色

    // 百度OCR接口密钥（需替换为实际申请的密钥）
    private static final String API_KEY = "KuWPTg96jPuh1QcSj6zZ3Kuh";
    private static final String SECRET_KEY = "RNaz9D3osWiMfSI7mwwlIDrr8XclpBql";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_score_statistics);

        // 初始化视图组件
        initViews();
        // 设置按钮点击事件监听
        setClickListeners();

        // 从SharedPreferences读取登录教师信息
        SharedPreferences sp = getSharedPreferences("user_prefs", MODE_PRIVATE);
        teacherId = sp.getString("user_id", "");
        teacherName = sp.getString("name", "");
        teacherRole = sp.getString("role", "");

        // 校验教师ID，若为空则提示并关闭页面
        if (teacherId.isEmpty()) {
            Toast.makeText(this, "未获取到教师ID，请重新登录", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 从服务器获取分配给当前教师的试卷数据
        fetchAssignedExamDataFromServer();
    }

    /**
     * 初始化所有UI视图组件
     * 包括动态创建试卷图片展示控件、绑定布局中的输入框和按钮
     */
    private void initViews() {
        LinearLayout ivExamPaper = findViewById(R.id.iv_exam_paper);
        // 动态创建试卷图片展示控件
        paperImageView = new ImageView(this);
        paperImageView.setAdjustViewBounds(true); // 保持宽高比
        paperImageView.setScaleType(ImageView.ScaleType.FIT_CENTER); // 居中显示
        // 添加到容器并设置布局参数
        ivExamPaper.addView(paperImageView,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));

        // 绑定布局中的其他控件
        tvClass = findViewById(R.id.tv_class);
        tvStudentId = findViewById(R.id.tv_student_id);
        tvStudentName = findViewById(R.id.tv_student_name);
        llScoreList = findViewById(R.id.ll_score_list);
        tvTotalScore = findViewById(R.id.tv_total_score);
        btnPrev = findViewById(R.id.btn_prev);
        btnConfirm = findViewById(R.id.btn_confirm);
        btnNext = findViewById(R.id.btn_next);
        btnOcrRecognize = findViewById(R.id.btnOcrRecognize);
    }

    /**
     * 从服务器获取分配给当前教师的试卷数据
     * 发起GET请求，解析返回的JSON数据并更新学生列表
     */
    private void fetchAssignedExamDataFromServer() {
        // 构建请求URL（替换%s为教师ID）
        String url = BASE_URL + String.format(API_GET_ASSIGNED, teacherId);
        Request request = new Request.Builder().url(url).get().build();

        // 发起异步网络请求
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                // 请求失败时在UI线程显示提示
                runOnUiThread(() -> Toast.makeText(ScoreStatisticsActivity.this, "网络请求失败", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                // 读取响应内容
                String resp = response.body() != null ? response.body().string() : "";
                try {
                    JSONObject obj = new JSONObject(resp);
                    JSONArray dataArr = obj.optJSONArray("data");

                    // 若没有数据，提示用户
                    if (dataArr == null || dataArr.length() == 0) {
                        runOnUiThread(() -> Toast.makeText(ScoreStatisticsActivity.this, "没有试卷数据", Toast.LENGTH_SHORT).show());
                        return;
                    }

                    // 解析JSON数组为StudentExamData列表
                    List<StudentExamData> list = new ArrayList<>();
                    for (int i = 0; i < dataArr.length(); i++) {
                        list.add(parseStudent(dataArr.getJSONObject(i)));
                    }
                    studentExamDataList = list;

                    // 在UI线程显示当前学生数据
                    runOnUiThread(() -> displayCurrentStudentData());
                } catch (Exception e) {
                    // 数据解析失败时提示
                    runOnUiThread(() -> Toast.makeText(ScoreStatisticsActivity.this, "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    /**
     * 解析单个学生的JSON数据为StudentExamData对象
     * @param item 单个学生的JSON对象
     * @return 解析后的StudentExamData实例
     * @throws Exception 解析过程中可能抛出的异常
     */
    private StudentExamData parseStudent(JSONObject item) throws Exception {
        StudentExamData s = new StudentExamData();
        // 解析基本信息
        s.setClassName(item.optString("className", ""));
        s.setStudentId(item.optString("studentId", ""));
        s.setStudentName(item.optString("studentName", ""));
        s.setSubject(item.optString("subject", "")); // 保留学科信息供后台使用

        // 解析分数列表
        if (item.has("scores")) {
            JSONArray scores = item.getJSONArray("scores");
            for (int j = 0; j < scores.length(); j++) {
                JSONObject sc = scores.getJSONObject(j);
                s.addScore(
                        sc.optString("questionNumber", String.valueOf(j + 1)), // 题号
                        sc.optInt("score", 0) // 分数
                );
            }
        }
        // 确保至少有5道题的分数（不足则补0）
        while (s.getScores().size() < 5) {
            s.addScore(String.valueOf(s.getScores().size() + 1), 0);
        }

        // 解析试卷图片URL列表
        List<String> imgs = new ArrayList<>();
        if (item.has("examImages")) {
            JSONArray arr = item.getJSONArray("examImages");
            for (int k = 0; k < arr.length(); k++) {
                String url = arr.getString(k);
                // 若URL不是完整路径，则拼接基础URL
                if (!url.startsWith("http")) {
                    url = BASE_URL + url;
                }
                imgs.add(url);
            }
        }
        s.setExamImageUrls(imgs);
        // 计算总分
        s.calculateTotalScore();
        return s;
    }

    /**
     * 显示当前索引对应的学生数据
     * 包括班级、学号、姓名、各题分数和试卷图片
     */
    private void displayCurrentStudentData() {
        if (studentExamDataList.isEmpty()) return;
        StudentExamData cur = studentExamDataList.get(currentIndex);

        // 更新基本信息
        tvClass.setText(cur.getClassName());
        tvStudentId.setText(cur.getStudentId());
        tvStudentName.setText(cur.getStudentName());
        tvTotalScore.setText(String.valueOf(cur.getTotalScore()));

        // 清空并重新构建分数列表
        llScoreList.removeAllViews();
        scoreEditTextList.clear();
        LayoutInflater inflater = LayoutInflater.from(this);

        // 确保有5道题的分数（兼容数据不足的情况）
        while (cur.getScores().size() < 5) {
            cur.addScore(String.valueOf(cur.getScores().size() + 1), 0);
        }

        // 动态添加每个题目分数的输入项
        for (ScoreInfo scoreInfo : cur.getScores()) {
            LinearLayout row = (LinearLayout) inflater.inflate(R.layout.item_score_statistics, llScoreList, false);
            ((TextView) row.findViewById(R.id.tv_question_number)).setText(scoreInfo.getQuestionNumber());
            EditText tvScore = row.findViewById(R.id.tv_score);
            tvScore.setText(String.valueOf(scoreInfo.getScore()));
            scoreEditTextList.add(tvScore); // 保存输入框引用
            llScoreList.addView(row);
        }

        // 显示试卷图片（取第一张）
        List<String> imgs = cur.getExamImageUrls();
        if (imgs != null && !imgs.isEmpty()) {
            showExamImage(imgs.get(0));
        }
    }

    /**
     * 设置所有按钮的点击事件监听
     */
    private void setClickListeners() {
        // 上一个学生
        btnPrev.setOnClickListener(v -> {
            if (currentIndex > 0) {
                currentIndex--;
                displayCurrentStudentData();
            }
        });

        // 下一个学生
        btnNext.setOnClickListener(v -> {
            if (currentIndex < studentExamDataList.size() - 1) {
                currentIndex++;
                displayCurrentStudentData();
            }
        });

        // 确认保存当前学生的成绩
        btnConfirm.setOnClickListener(v -> {
            if (!studentExamDataList.isEmpty()) {
                saveStudentExamDataToServer(studentExamDataList.get(currentIndex));
            }
        });

        // 触发OCR识别
        btnOcrRecognize.setOnClickListener(v -> {
            if (!studentExamDataList.isEmpty()) {
                List<String> imgs = studentExamDataList.get(currentIndex).getExamImageUrls();
                if (imgs != null && !imgs.isEmpty()) {
                    ocrRecognizeFromUrl(imgs.get(0)); // 使用第一张图片进行识别
                }
            }
        });
    }

    /**
     * 加载并显示试卷图片
     * @param url 图片的网络URL
     */
    private void showExamImage(String url) {
        // 发起图片请求
        client.newCall(new Request.Builder().url(url).get().build()).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                // 加载失败提示
                runOnUiThread(() -> Toast.makeText(ScoreStatisticsActivity.this, "图片加载失败", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                // 读取图片字节并转换为Bitmap
                byte[] imgBytes = response.body() != null ? response.body().bytes() : null;
                if (imgBytes != null) {
                    Bitmap bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.length);
                    // 在UI线程更新图片
                    runOnUiThread(() -> paperImageView.setImageBitmap(bmp));
                }
            }
        });
    }

    /**
     * 从图片URL发起OCR识别
     * 步骤：下载图片 -> 裁剪关键区域 -> 分别识别学生信息和分数表
     * @param imageUrl 试卷图片URL
     */
    private void ocrRecognizeFromUrl(String imageUrl) {
        // 先下载图片
        client.newCall(new Request.Builder().url(imageUrl).get().build()).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, IOException e) {}

            @Override
            public void onResponse(@NonNull Call call, Response response) throws IOException {
                byte[] imgBytes = response.body() != null ? response.body().bytes() : null;
                if (imgBytes != null) {
                    Bitmap bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.length);

                    // 裁剪侧边学生信息区域（按比例裁剪）
                    Bitmap sideInfo = cropRegion(bmp, 0.01f, 0.04f, 0.14f, 1f);
                    sideInfo = rotateBitmap(sideInfo); // 旋转图片（适配实际排版）

                    // 裁剪分数表格区域（按比例裁剪）
                    Bitmap scoreTable = cropRegion(bmp, 0.15f, 0.1f, 0.96f, 0.3f);

                    // 分别识别两个区域
                    recognizeSideInfo(sideInfo); // 识别学生信息（姓名、学号、班级）
                    recognizeScoreTable(scoreTable); // 识别分数表
                }
            }
        });
    }

    /**
     * 按比例裁剪图片区域
     * @param src 源图片
     * @param x1Ratio 左上角x坐标比例（0-1）
     * @param y1Ratio 左上角y坐标比例（0-1）
     * @param x2Ratio 右下角x坐标比例（0-1）
     * @param y2Ratio 右下角y坐标比例（0-1）
     * @return 裁剪后的图片
     */
    private Bitmap cropRegion(Bitmap src, float x1Ratio, float y1Ratio, float x2Ratio, float y2Ratio) {
        int w = src.getWidth(), h = src.getHeight();
        return Bitmap.createBitmap(
                src,
                (int)(w * x1Ratio), // 起始x坐标
                (int)(h * y1Ratio), // 起始y坐标
                (int)(w * (x2Ratio - x1Ratio)), // 宽度
                (int)(h * (y2Ratio - y1Ratio))  // 高度
        );
    }

    /**
     * 旋转图片（顺时针90度）
     * @param src 源图片
     * @return 旋转后的图片
     */
    private Bitmap rotateBitmap(Bitmap src) {
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postRotate(90); // 旋转90度
        return Bitmap.createBitmap(
                src,
                0, 0,
                src.getWidth(), src.getHeight(),
                m,
                true
        );
    }

    /**
     * 识别侧边学生信息（姓名、学号、班级）
     * 使用百度OCR的手写体识别接口
     * @param bmp 包含学生信息的图片区域
     */
    private void recognizeSideInfo(Bitmap bmp) {
        new Thread(() -> {
            try {
                // 获取百度OCR的访问令牌
                String token = getAccessToken();
                // 构建识别接口URL
                String url = "https://aip.baidubce.com/rest/2.0/ocr/v1/handwriting?access_token=" + token;
                // 构建请求体（图片转换为Base64）
                RequestBody body = new FormBody.Builder()
                        .add("image", bitmapToBase64(bmp))
                        .build();
                // 发起识别请求
                new OkHttpClient().newCall(new Request.Builder()
                        .url(url)
                        .post(body)
                        .addHeader("Content-Type", "application/x-www-form-urlencoded")
                        .build()).enqueue(sideInfoCallback()); // 设置回调处理结果
            } catch (Exception ignored) {}
        }).start();
    }

    /**
     * 识别分数表格
     * 使用百度OCR的表格识别接口
     * @param bmp 包含分数表格的图片区域
     */
    private void recognizeScoreTable(Bitmap bmp) {
        new Thread(() -> {
            try {
                String token = getAccessToken();
                // 构建表格识别接口URL
                String url = "https://aip.baidubce.com/rest/2.0/ocr/v1/table?access_token=" + token;
                // 构建请求体
                RequestBody body = new FormBody.Builder()
                        .add("image", bitmapToBase64(bmp))
                        .add("request_type", "json")
                        .build();
                // 发起识别请求
                new OkHttpClient().newCall(new Request.Builder()
                        .url(url)
                        .post(body)
                        .addHeader("Content-Type", "application/x-www-form-urlencoded")
                        .build()).enqueue(scoreTableCallback()); // 设置回调处理结果
            } catch (Exception ignored) {}
        }).start();
    }

    /**
     * 侧边信息识别的回调处理
     * 解析识别结果，提取姓名、学号、班级并更新UI
     */
    private Callback sideInfoCallback() {
        return new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {}

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        JSONObject obj = new JSONObject(response.body().string());
                        if (!obj.has("words_result")) return;
                        JSONArray arr = obj.getJSONArray("words_result");

                        String name = "", stuId = "", clazz = "";
                        // 遍历识别结果，提取关键信息
                        for (int i = 0; i < arr.length(); i++) {
                            String w = arr.getJSONObject(i).getString("words").trim();
                            // 姓名：匹配"姓名"关键字，取下一项作为姓名
                            if (w.contains("姓名") && i + 1 < arr.length()) {
                                name = arr.getJSONObject(i + 1).getString("words").trim();
                            }
                            // 学号：匹配"学号"关键字，取下一项作为学号
                            else if (w.contains("学号") && i + 1 < arr.length()) {
                                stuId = arr.getJSONObject(i + 1).getString("words").trim();
                            }
                            // 班级：匹配"专业班级"关键字，取下一项作为班级
                            else if (w.contains("专业班级") && i + 1 < arr.length()) {
                                clazz = arr.getJSONObject(i + 1).getString("words").trim();
                            }
                        }

                        // 在UI线程更新输入框
                        String finalName = name;
                        String finalStuId = stuId;
                        String finalClazz = clazz;
                        runOnUiThread(() -> {
                            tvStudentName.setText(finalName);
                            tvStudentId.setText(finalStuId);
                            tvClass.setText(finalClazz);
                        });
                    } catch (JSONException e) {
                        throw new RuntimeException(e);
                    }
                }
            }
        };
    }

    /**
     * 分数表格识别的回调处理
     * 解析识别结果，提取各题分数和总分并更新UI
     */
    private Callback scoreTableCallback() {
        return new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {}

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        JSONObject root = new JSONObject(response.body().string());
                        if (!root.has("tables_result")) return;

                        // 提取表格内容
                        JSONArray body = root.getJSONArray("tables_result")
                                .getJSONObject(0).getJSONArray("body");

                        // 查找"实得分"所在的行（目标行）
                        Integer targetRow = null;
                        for (int i = 0; i < body.length(); i++) {
                            if ("实得分".equals(body.getJSONObject(i).optString("words", "").trim())) {
                                targetRow = body.getJSONObject(i).getInt("row_start");
                            }
                        }
                        if (targetRow == null) return; // 未找到目标行则返回

                        // 提取目标行的分数数据
                        List<String> scores = new ArrayList<>();
                        String ocrTotalStr = "";
                        for (int i = 0; i < body.length(); i++) {
                            JSONObject cell = body.getJSONObject(i);
                            if (cell.getInt("row_start") == targetRow) {
                                String val = cell.optString("words", "").trim();
                                if (!val.isEmpty() && !"实得分".equals(val)) {
                                    ocrTotalStr = val; // 总分字符串
                                    String clean = val.replace("\n", " ").trim();
                                    // 按空格分割分数
                                    for (String num : clean.split("\\s+")) {
                                        if (!num.isEmpty()) scores.add(num);
                                    }
                                }
                            }
                        }

                        // 整理各题分数（确保有5个分数，不足补0）
                        List<String> questionScores = new ArrayList<>();
                        for (int i = 0; i < 5; i++) {
                            questionScores.add(i < scores.size() ? scores.get(i) : "0");
                        }

                        // 计算总分（对比识别的总分和各题分数之和，取更合理的值）
                        float sum = 0f;
                        for (String s : questionScores) {
                            try {
                                sum += Float.parseFloat(s);
                            } catch (Exception ignored) {}
                        }
                        float ocrTotal = 0f;
                        try {
                            ocrTotal = Float.parseFloat(ocrTotalStr);
                        } catch (Exception ignored) {}
                        // 若两者差值小于0.01，则取识别的总分，否则取各题之和
                        float finalScore = Math.abs(sum - ocrTotal) > 0.01f ? sum : ocrTotal;

                        // 在UI线程更新分数输入框和总分
                        runOnUiThread(() -> {
                            tvTotalScore.setText(String.valueOf(finalScore));
                            for (int k = 0; k < 5 && k < scoreEditTextList.size(); k++) {
                                scoreEditTextList.get(k).setText(questionScores.get(k));
                                // 更新数据源
                                studentExamDataList.get(currentIndex).getScores().get(k)
                                        .setScore(parseIntSafe(questionScores.get(k)));
                            }
                        });
                    } catch (JSONException e) {
                        throw new RuntimeException(e);
                    }
                }
            }
        };
    }

    /**
     * 安全解析字符串为整数（避免格式错误导致崩溃）
     * @param s 待解析的字符串
     * @return 解析后的整数，失败则返回0
     */
    private int parseIntSafe(String s) {
        try {
            return (int) Float.parseFloat(s); // 先转float再转int（兼容小数分数）
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * 获取百度OCR的访问令牌
     * 需使用API_KEY和SECRET_KEY换取
     * @return 访问令牌字符串
     * @throws Exception 可能的网络或解析异常
     */
    private String getAccessToken() throws Exception {
        Response res = client.newCall(new Request.Builder()
                .url("https://aip.baidubce.com/oauth/2.0/token?grant_type=client_credentials&client_id="
                        + API_KEY + "&client_secret=" + SECRET_KEY)
                .build()).execute();
        return new JSONObject(res.body().string()).getString("access_token");
    }

    /**
     * 将Bitmap转换为Base64字符串（用于OCR接口提交图片）
     * @param bitmap 待转换的图片
     * @return Base64编码字符串
     */
    private String bitmapToBase64(Bitmap bitmap) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, baos); // 压缩为JPEG格式
        return android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP);
    }

    /**
     * 将当前学生的成绩数据保存到服务器
     * @param studentData 当前学生的考试数据对象
     */
    private void saveStudentExamDataToServer(StudentExamData studentData) {
        try {
            // 更新基本信息
            studentData.setClassName(tvClass.getText().toString().trim());
            studentData.setStudentId(tvStudentId.getText().toString().trim());
            studentData.setStudentName(tvStudentName.getText().toString().trim());

            // 确保有5道题的分数
            while (studentData.getScores().size() < 5) {
                studentData.addScore(String.valueOf(studentData.getScores().size() + 1), 0);
            }
            // 从输入框更新各题分数
            for (int i = 0; i < 5; i++) {
                studentData.getScores().get(i).setScore(
                        parseIntSafe(scoreEditTextList.get(i).getText().toString().trim())
                );
            }
            studentData.calculateTotalScore();

            // 构建 JSON 数据
            org.json.JSONObject json = new org.json.JSONObject();
            json.put("teacherId", teacherId);
            json.put("teacherName", teacherName);
            json.put("teacherRole", teacherRole);
            json.put("subject", studentData.getSubject());
            json.put("timestamp", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                    .format(new java.util.Date()));
            json.put("studentName", studentData.getStudentName());
            json.put("studentId", studentData.getStudentId());
            json.put("className", studentData.getClassName());
            json.put("totalScore", studentData.getTotalScore());

            // 分数数组：直接用下标对应题号（[分数,分数,...]）
            json.put("scores", studentData.toScoreArrayJson());

            // 发起 POST 请求
            String url = BASE_URL + String.format(API_POST_UPDATE, studentData.getStudentId());
            okhttp3.RequestBody body = okhttp3.RequestBody.create(
                    okhttp3.MediaType.parse("application/json; charset=utf-8"),
                    json.toString()
            );

            client.newCall(new okhttp3.Request.Builder().url(url).post(body).build())
                    .enqueue(new okhttp3.Callback() {
                        @Override
                        public void onFailure(okhttp3.Call call, java.io.IOException e) {
                            runOnUiThread(() ->
                                    Toast.makeText(ScoreStatisticsActivity.this,
                                            "保存失败: 网络错误", Toast.LENGTH_SHORT).show());
                        }

                        @Override
                        public void onResponse(okhttp3.Call call, okhttp3.Response response)
                                throws java.io.IOException {
                            runOnUiThread(() -> Toast.makeText(ScoreStatisticsActivity.this,
                                    response.isSuccessful() ? "保存成功" : "保存失败: " + response.code(),
                                    Toast.LENGTH_SHORT).show());
                        }
                    });

        } catch (Exception e) {
            Toast.makeText(this, "保存失败: 数据异常", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }
}