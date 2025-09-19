package com.example.test;

import org.json.JSONArray;
import java.util.ArrayList;
import java.util.List;

/**
 * 学生考试数据类
 */
public class StudentExamData {
    private String className;
    private String studentId;
    private String studentName;
    private String subject;
    // 内部分数列表，依然保留 questionNumber 方便 UI 显示
    private List<ScoreInfo> scores = new ArrayList<>();
    private int totalScore = 0;
    private List<String> examImageUrls = new ArrayList<>();

    // ===== Getter / Setter =====
    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public List<ScoreInfo> getScores() { return scores; }

    public void setScores(List<ScoreInfo> scores) {
        this.scores = new ArrayList<>(scores);
        calculateTotalScore();
    }

    /** 添加单题分数（自动生成题号） */
    public void addScore(int score) {
        scores.add(new ScoreInfo(String.valueOf(scores.size() + 1), score));
        calculateTotalScore();
    }

    /** 添加单题分数（指定题号） */
    public void addScore(String questionNumber, int score) {
        scores.add(new ScoreInfo(questionNumber, score));
        calculateTotalScore();
    }

    public int getTotalScore() { return totalScore; }
    public void setTotalScore(int totalScore) { this.totalScore = totalScore; }

    /** 重新计算总分 */
    public void calculateTotalScore() {
        totalScore = 0;
        for (ScoreInfo scoreInfo : scores) {
            totalScore += scoreInfo.getScore();
        }
    }

    public List<String> getExamImageUrls() { return examImageUrls; }
    public void setExamImageUrls(List<String> examImageUrls) { this.examImageUrls = examImageUrls; }

    // ========= 新增核心方法 =========

    /** 从 int[] 批量设置分数（适配 [分数, 分数...] 数组格式） */
    public void fromScoreArray(int[] scoresArray) {
        scores.clear();
        for (int i = 0; i < scoresArray.length; i++) {
            scores.add(new ScoreInfo(String.valueOf(i + 1), scoresArray[i]));
        }
        calculateTotalScore();
    }

    /** 获取分数数组（int[]） */
    public int[] getQuestionScores() {
        int[] arr = new int[scores.size()];
        for (int i = 0; i < scores.size(); i++) {
            arr[i] = scores.get(i).getScore();
        }
        return arr;
    }

    /** 生成 JSONArray 分数数组（符合接口要求），下标即题号 */
    public JSONArray toScoreArrayJson() {
        JSONArray jsonArr = new JSONArray();
        for (ScoreInfo sc : scores) {
            jsonArr.put(sc.getScore());
        }
        return jsonArr;
    }

    /** 内部分数信息类 */
    public static class ScoreInfo {
        private String questionNumber;
        private int score;

        public ScoreInfo(String questionNumber, int score) {
            this.questionNumber = questionNumber;
            this.score = score;
        }
        public String getQuestionNumber() { return questionNumber; }
        public void setQuestionNumber(String questionNumber) { this.questionNumber = questionNumber; }
        public int getScore() { return score; }
        public void setScore(int score) { this.score = score; }
    }
}
