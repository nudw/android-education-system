package com.example.test;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 成绩分析界面活动类
 * 功能：教师查看所教班级的学生成绩统计信息，包括总分分布、小题得分分析等
 */
public class ScoreAnalysisActivity extends AppCompatActivity {

    // UI控件
    private Spinner spinnerClass;
    private TextView tvTotalStudents, tvAverageScore, tvMaxScore, tvMinScore;
    private TextView tvSection1Value, tvSection2Value, tvSection3Value, tvSection4Value;
    private View vProgress1, vProgress2, vProgress3, vProgress4;
    private ImageButton btnBack;
    private TextView tvQuestionStats;

    // 网络与数据相关
    private OkHttpClient client = new OkHttpClient();
    private static final String BASE_URL = "https://api.school.com";

    private List<String> classList = new ArrayList<>();
    private List<StudentExamData> studentList = new ArrayList<>();

    // 用户信息
    private String teacherId;
    private String teacherName;
    private String role;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_score_analysis);

        initViews();

        // 读取本地用户信息
        SharedPreferences sp = getSharedPreferences("user_prefs", MODE_PRIVATE);
        teacherId = sp.getString("user_id", "");
        teacherName = sp.getString("name", "");
        role = sp.getString("role", "");

        if (teacherId.isEmpty()) {
            Toast.makeText(this, "未找到教师ID，请重新登录", Toast.LENGTH_SHORT).show();
            return;
        }

        fetchTeacherClasses();
        setBackButtonClickListener();
    }

    /** 初始化UI */
    private void initViews() {
        spinnerClass = findViewById(R.id.spinner_class);
        tvTotalStudents = findViewById(R.id.tv_total_students);
        tvAverageScore = findViewById(R.id.tv_average_score);
        tvMaxScore = findViewById(R.id.tv_max_score);
        tvMinScore = findViewById(R.id.tv_min_score);

        tvSection1Value = findViewById(R.id.tv_score_section_1);
        tvSection2Value = findViewById(R.id.tv_score_section_2);
        tvSection3Value = findViewById(R.id.tv_score_section_3);
        tvSection4Value = findViewById(R.id.tv_score_section_4);

        vProgress1 = findViewById(R.id.v_progress_1);
        vProgress2 = findViewById(R.id.v_progress_2);
        vProgress3 = findViewById(R.id.v_progress_3);
        vProgress4 = findViewById(R.id.v_progress_4);

        btnBack = findViewById(R.id.btn_back);
        tvQuestionStats = findViewById(R.id.tv_question_stats);
    }

    private void setBackButtonClickListener() {
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }
    }

    /** 获取教师所教的班级列表（POST，可为空参数） */
    private void fetchTeacherClasses() {
        try {
            JSONObject params = new JSONObject(); // 不传 teacherId
            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    params.toString()
            );

            Request request = new Request.Builder()
                    .url(BASE_URL + "/api/teachers/classes")
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    runOnUiThread(() ->
                            Toast.makeText(ScoreAnalysisActivity.this, "获取班级失败", Toast.LENGTH_SHORT).show());
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    String responseBody = response.body() != null ? response.body().string() : "";
                    try {
                        JSONObject json = new JSONObject(responseBody);
                        JSONArray arr = json.getJSONArray("data");
                        classList.clear();
                        for (int i = 0; i < arr.length(); i++) {
                            classList.add(arr.getString(i));
                        }
                        runOnUiThread(() -> setupClassSpinner());
                    } catch (Exception e) {
                        runOnUiThread(() ->
                                Toast.makeText(ScoreAnalysisActivity.this, "解析班级数据失败", Toast.LENGTH_SHORT).show());
                    }
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** 设置下拉框事件 */
    private void setupClassSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, classList);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerClass.setAdapter(adapter);

        spinnerClass.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                fetchClassScores(classList.get(position));
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    /** 获取班级成绩（POST），解析[分数数组]格式 */
    private void fetchClassScores(String className) {
        try {
            JSONObject params = new JSONObject();
            params.put("teacherId", teacherId);
            params.put("className", className);

            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    params.toString()
            );

            Request req = new Request.Builder()
                    .url(BASE_URL + "/api/exams/class-scores")
                    .post(body)
                    .build();

            client.newCall(req).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    runOnUiThread(() ->
                            Toast.makeText(ScoreAnalysisActivity.this, "获取成绩失败", Toast.LENGTH_SHORT).show());
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    String resp = response.body() != null ? response.body().string() : "";
                    try {
                        JSONObject root = new JSONObject(resp);
                        JSONArray arr = root.getJSONArray("data");

                        studentList.clear();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject stuJson = arr.getJSONObject(i);
                            StudentExamData stu = new StudentExamData();

                            stu.setClassName(stuJson.optString("className"));
                            stu.setStudentId(stuJson.optString("studentId"));
                            stu.setStudentName(stuJson.optString("studentName"));
                            stu.setTotalScore(stuJson.optInt("totalScore"));

                            // ✅ 解析 [20,18,15...] 数组
                            if (stuJson.has("questionScores")) {
                                JSONArray qArr = stuJson.getJSONArray("questionScores");
                                int[] scoresArray = new int[qArr.length()];
                                for (int j = 0; j < qArr.length(); j++) {
                                    scoresArray[j] = qArr.getInt(j);
                                }
                                stu.fromScoreArray(scoresArray);
                            }

                            studentList.add(stu);
                        }

                        runOnUiThread(() -> {
                            analyzeScores();
                            analyzeQuestionScores();
                        });
                    } catch (Exception e) {
                        runOnUiThread(() ->
                                Toast.makeText(ScoreAnalysisActivity.this, "解析成绩数据失败", Toast.LENGTH_SHORT).show());
                    }
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** 总分分析 */
    private void analyzeScores() {
        if (studentList.isEmpty()) return;

        int total = studentList.size();
        int sum = 0, max = Integer.MIN_VALUE, min = Integer.MAX_VALUE;
        int[] sections = new int[4];

        for (StudentExamData s : studentList) {
            int score = s.getTotalScore();
            sum += score;
            max = Math.max(max, score);
            min = Math.min(min, score);

            if (score <= 60) sections[0]++;
            else if (score <= 70) sections[1]++;
            else if (score <= 85) sections[2]++;
            else sections[3]++;
        }

        tvTotalStudents.setText(String.valueOf(total));
        tvAverageScore.setText(String.format("%.2f", sum * 1.0 / total));
        tvMaxScore.setText(String.valueOf(max));
        tvMinScore.setText(String.valueOf(min));

        tvSection1Value.setText(String.format("%d人 (%.1f%%)", sections[0], sections[0] * 100.0 / total));
        tvSection2Value.setText(String.format("%d人 (%.1f%%)", sections[1], sections[1] * 100.0 / total));
        tvSection3Value.setText(String.format("%d人 (%.1f%%)", sections[2], sections[2] * 100.0 / total));
        tvSection4Value.setText(String.format("%d人 (%.1f%%)", sections[3], sections[3] * 100.0 / total));

        setProgressBar(vProgress1, sections[0], total);
        setProgressBar(vProgress2, sections[1], total);
        setProgressBar(vProgress3, sections[2], total);
        setProgressBar(vProgress4, sections[3], total);
    }

    /** 小题分析 */
    private void analyzeQuestionScores() {
        if (studentList.isEmpty()) return;

        int questionCount = studentList.get(0).getScores().size();
        double[] totalPerQuestion = new double[questionCount];
        int[] maxPerQuestion = new int[questionCount];
        int[] minPerQuestion = new int[questionCount];

        for (int k = 0; k < questionCount; k++) {
            maxPerQuestion[k] = Integer.MIN_VALUE;
            minPerQuestion[k] = Integer.MAX_VALUE;
        }

        for (StudentExamData stu : studentList) {
            List<StudentExamData.ScoreInfo> scores = stu.getScores();
            for (int i = 0; i < scores.size(); i++) {
                int s = scores.get(i).getScore();
                totalPerQuestion[i] += s;
                if (s > maxPerQuestion[i]) maxPerQuestion[i] = s;
                if (s < minPerQuestion[i]) minPerQuestion[i] = s;
            }
        }

        int totalStudents = studentList.size();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < questionCount; i++) {
            double avg = totalPerQuestion[i] / totalStudents;
            sb.append(String.format("第%d题: 平均%.2f, 最高%d, 最低%d  ",
                    i + 1, avg, maxPerQuestion[i], minPerQuestion[i]));
        }
        tvQuestionStats.setText(sb.toString());
    }

    /** 设置进度条权重 */
    private void setProgressBar(View view, int count, int total) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        params.weight = count;
        view.setLayoutParams(params);
    }
}
