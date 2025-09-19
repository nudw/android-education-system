package com.example.test;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 组长首页Fragment
 * 核心功能：
 * 1. 任务分配：跳转到任务分配页面
 * 2. 科目管理：支持添加/删除科目，本地存储科目列表
 * 3. 图片上传：通过相机拍摄或相册选择图片，携带用户信息和时间戳上传至服务器
 */
public class LeaderHomeFragment extends Fragment {

    // 图片上传的服务器接口地址（需替换为实际后端地址）
    private static final String UPLOAD_URL = "http://your-server-address:8080/api/file/upload";
    // SharedPreferences中存储科目列表的键名
    private static final String PREF_SUBJECTS = "subjects";

    // 相机拍摄的图片Uri
    private Uri cameraImageUri;
    // 当前选中的图片Uri（用于预览和上传）
    private Uri selectedImageUri;
    // 图片预览控件
    private ImageView imagePreview;
    // 上传按钮
    private Button btnUpload;
    // 科目选择下拉框
    private Spinner spinnerSubjects;
    // 科目列表数据集合
    private ArrayList<String> subjectList = new ArrayList<>();
    // 科目列表的适配器（用于将数据绑定到Spinner）
    private ArrayAdapter<String> subjectAdapter;

    // 当前登录组长的信息
    private String leaderId;    // 组长ID
    private String leaderName;  // 组长姓名
    private String leaderRole;  // 组长角色

    // OkHttp客户端实例（配置超时时间）
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)  // 连接超时
            .readTimeout(15, TimeUnit.SECONDS)     // 读取超时
            .writeTimeout(15, TimeUnit.SECONDS)    // 写入超时
            .build();

    // 相机拍摄的结果处理器
    // 接收相机返回的结果，success为true表示拍摄成功
    private final ActivityResultLauncher<Uri> takePhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success) {
                    // 拍摄成功后预览图片
                    previewImage(cameraImageUri);
                }
            });

    // 相册选择的结果处理器
    // 接收相册返回的图片Uri，uri不为null表示选择成功
    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    // 选择成功后预览图片
                    previewImage(uri);
                }
            });

    // 权限申请的结果处理器
    // 处理相机和存储权限的申请结果
    private final ActivityResultLauncher<String[]> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                // 检查权限是否被授予
                Boolean cameraGranted = result.getOrDefault(Manifest.permission.CAMERA, false);
                Boolean storageGranted = result.getOrDefault(Manifest.permission.READ_EXTERNAL_STORAGE, false);

                if (Boolean.TRUE.equals(cameraGranted) && Boolean.TRUE.equals(storageGranted)) {
                    // 权限授予成功，打开相机
                    openCamera();
                } else {
                    // 权限被拒绝，提示用户
                    Toast.makeText(getContext(), "需要相机和存储权限", Toast.LENGTH_SHORT).show();
                }
            });

    /**
     * 创建Fragment视图
     * @param inflater 布局解析器
     * @param container 父容器
     * @param savedInstanceState 保存的实例状态
     * @return 解析后的视图
     */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // 加载组长首页的布局文件
        return inflater.inflate(R.layout.fragment_home_leader, container, false);
    }

    /**
     * 视图创建完成后调用
     * 初始化控件、绑定事件、加载数据
     * @param view 创建的视图
     * @param savedInstanceState 保存的实例状态
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 初始化控件
        spinnerSubjects = view.findViewById(R.id.spinner_subject);
        Button btnAssignTask = view.findViewById(R.id.btn_assign_task);
        Button btnEditSubjects = view.findViewById(R.id.btn_edit_subjects);
        ImageView btnTakePhoto = view.findViewById(R.id.btn_take_photo);
        ImageView btnPickPhoto = view.findViewById(R.id.btn_pick_photo);
        imagePreview = view.findViewById(R.id.image_preview);
        btnUpload = view.findViewById(R.id.btn_upload);

        // 从SharedPreferences读取当前登录用户信息
        SharedPreferences spUser = requireActivity().getSharedPreferences("user_prefs", Context.MODE_PRIVATE);
        leaderId = spUser.getString("user_id", "");
        leaderName = spUser.getString("name", "");
        leaderRole = spUser.getString("role", "");

        // 加载本地保存的科目列表
        loadSubjects();
        // 初始化科目适配器并绑定到Spinner
        subjectAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, subjectList);
        spinnerSubjects.setAdapter(subjectAdapter);

        // 分配任务按钮点击事件：跳转到任务分配页面
        btnAssignTask.setOnClickListener(v ->
                startActivity(new Intent(getActivity(), AssignTaskActivity.class)));

        // 科目管理按钮点击事件：显示添加科目对话框
        btnEditSubjects.setOnClickListener(v -> showAddSubjectDialog());

        // 长按科目下拉框事件：删除选中的科目
        spinnerSubjects.setOnLongClickListener(v -> {
            if (!subjectList.isEmpty()) {
                String selected = (String) spinnerSubjects.getSelectedItem();
                showDeleteSubjectDialog(selected);
            }
            return true;
        });

        // 拍照按钮点击事件：申请权限后打开相机
        btnTakePhoto.setOnClickListener(v ->
                requestPermissionLauncher.launch(new String[]{
                        Manifest.permission.CAMERA,               // 相机权限
                        Manifest.permission.READ_EXTERNAL_STORAGE  // 存储读取权限
                }));

        // 相册按钮点击事件：打开相册选择图片
        btnPickPhoto.setOnClickListener(v ->
                pickImageLauncher.launch("image/*"));  // 过滤只显示图片类型

        // 上传按钮点击事件：上传选中的图片
        btnUpload.setOnClickListener(v -> {
            if (selectedImageUri != null) {
                uploadImage(selectedImageUri);
            } else {
                Toast.makeText(getContext(), "请先选择或拍摄图片", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * 打开相机拍摄图片
     * 1. 创建临时图片文件（带时间戳）
     * 2. 通过FileProvider获取图片Uri（适配Android 7.0+文件权限）
     * 3. 启动相机
     */
    private void openCamera() {
        try {
            // 创建带时间戳的图片文件
            File photoFile = createImageFile();
            // 通过FileProvider生成内容Uri（避免文件权限问题）
            cameraImageUri = FileProvider.getUriForFile(requireContext(),
                    requireContext().getPackageName() + ".fileprovider", photoFile);
            // 启动相机，传入图片Uri（相机拍摄的图片会保存到该Uri）
            takePhotoLauncher.launch(cameraImageUri);
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(getContext(), "无法创建照片文件", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 创建临时图片文件（包含时间戳，避免文件名重复）
     * @return 生成的图片文件
     * @throws IOException 创建文件失败时抛出异常
     */
    private File createImageFile() throws IOException {
        // 生成时间戳（用于文件名，确保唯一性）
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
        String imageFileName = "IMG_" + timeStamp + "_";  // 文件名前缀
        // 获取应用私有图片目录（无需额外权限）
        File storageDir = requireContext().getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        // 创建临时文件（前缀 + 随机数 + .jpg）
        return File.createTempFile(imageFileName, ".jpg", storageDir);
    }

    /**
     * 预览选中的图片
     * @param uri 图片的Uri
     */
    private void previewImage(Uri uri) {
        selectedImageUri = uri;  // 记录当前选中的图片Uri
        imagePreview.setImageURI(uri);  // 在ImageView中显示图片
        btnUpload.setVisibility(View.VISIBLE);  // 显示上传按钮
    }

    /**
     * 上传图片到服务器
     * 1. 校验用户信息
     * 2. 读取图片文件为字节数组
     * 3. 构建包含用户信息、时间戳、科目和图片的请求体
     * 4. 发起OkHttp POST请求上传
     * @param uri 要上传的图片Uri
     */
    private void uploadImage(Uri uri) {
        // 校验用户信息是否存在
        if (leaderId.isEmpty() || leaderName.isEmpty()) {
            Toast.makeText(getContext(), "未获取到用户信息，请重新登录", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            // 将图片Uri转换为字节数组
            byte[] bytes = readBytesFromUri(requireContext(), uri);
            if (bytes == null) {
                Toast.makeText(getContext(), "无法读取文件", Toast.LENGTH_SHORT).show();
                return;
            }

            // 生成上传时间戳（格式：yyyy-MM-dd HH:mm:ss）
            String timeStamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
            // 生成唯一文件名（时间戳 + .jpg）
            String fileName = "IMG_" + System.currentTimeMillis() + ".jpg";
            // 获取选中的科目
            String selectedSubject = (String) spinnerSubjects.getSelectedItem();

            // 构建multipart/form-data类型的请求体
            RequestBody requestBody = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    // 添加用户信息参数
                    .addFormDataPart("leaderId", leaderId)           // 组长ID
                    // 添加科目参数
                    .addFormDataPart("subject", selectedSubject)     // 选中的科目
                    // 添加上传时间戳参数
                    .addFormDataPart("uploadTime", timeStamp)        // 上传时间
                    // 添加图片文件（键名：file，文件名：fileName，文件内容：字节数组）
                    .addFormDataPart("file", fileName,
                            RequestBody.create(MediaType.parse("image/*"), bytes))
                    .build();

            // 构建POST请求
            Request request = new Request.Builder()
                    .url(UPLOAD_URL)  // 服务器上传接口
                    .post(requestBody) // 设置请求体
                    .build();

            // 发起异步网络请求
            client.newCall(request).enqueue(new Callback() {
                // 请求失败回调
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    // 在主线程显示提示
                    requireActivity().runOnUiThread(() ->
                            Toast.makeText(getContext(), "上传失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }

                // 请求成功回调
                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    // 获取服务器返回的响应内容
                    String respStr = response.body() != null ? response.body().string() : "";
                    // 在主线程处理响应结果
                    requireActivity().runOnUiThread(() -> {
                        if (response.isSuccessful()) {
                            Toast.makeText(getContext(), "上传成功: " + respStr, Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(getContext(), "上传失败: " + respStr, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(getContext(), "上传出错: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 将Uri对应的文件转换为字节数组
     * @param context 上下文
     * @param uri 文件的Uri
     * @return 文件的字节数组，失败则返回null
     */
    private byte[] readBytesFromUri(Context context, Uri uri) {
        // 使用try-with-resources自动关闭流
        try (InputStream inputStream = context.getContentResolver().openInputStream(uri);
             ByteArrayOutputStream byteBuffer = new ByteArrayOutputStream()) {

            if (inputStream == null) return null;

            byte[] buffer = new byte[1024];  // 缓冲区大小
            int len;
            // 循环读取文件内容到缓冲区
            while ((len = inputStream.read(buffer)) != -1) {
                byteBuffer.write(buffer, 0, len);  // 将缓冲区内容写入字节输出流
            }
            return byteBuffer.toByteArray();  // 转换为字节数组并返回
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * 显示添加科目对话框
     * 1. 输入科目名称
     * 2. 校验非空和非重复后添加到列表
     * 3. 保存到本地并刷新适配器
     */
    private void showAddSubjectDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        builder.setTitle("添加科目");  // 对话框标题
        final EditText input = new EditText(requireContext());
        input.setHint("输入科目名称");  // 输入提示
        builder.setView(input);  // 设置输入框为对话框内容

        // 确认按钮点击事件
        builder.setPositiveButton("添加", (dialog, which) -> {
            String newSubject = input.getText().toString().trim();  // 获取输入并去除空格
            // 校验：非空且不在列表中
            if (!newSubject.isEmpty() && !subjectList.contains(newSubject)) {
                subjectList.add(newSubject);  // 添加到科目列表
                subjectAdapter.notifyDataSetChanged();  // 刷新适配器
                saveSubjects();  // 保存到本地
            } else {
                Toast.makeText(getContext(), "重复或为空", Toast.LENGTH_SHORT).show();
            }
        });

        // 取消按钮点击事件
        builder.setNegativeButton("取消", (dialog, which) -> dialog.cancel());
        builder.show();  // 显示对话框
    }

    /**
     * 显示删除科目确认对话框
     * @param subject 要删除的科目名称
     */
    private void showDeleteSubjectDialog(String subject) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        builder.setTitle("删除科目");  // 对话框标题
        builder.setMessage("确定要删除 \"" + subject + "\" 吗？");  // 确认消息

        // 确认删除按钮点击事件
        builder.setPositiveButton("删除", (dialog, which) -> {
            subjectList.remove(subject);  // 从列表中移除
            subjectAdapter.notifyDataSetChanged();  // 刷新适配器
            saveSubjects();  // 保存到本地
        });

        // 取消按钮（不做操作）
        builder.setNegativeButton("取消", null);
        builder.show();  // 显示对话框
    }

    /**
     * 将科目列表保存到SharedPreferences（使用Gson序列化）
     */
    private void saveSubjects() {
        SharedPreferences sp = requireContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
        // 使用Gson将List转换为JSON字符串后保存
        sp.edit().putString(PREF_SUBJECTS, new Gson().toJson(subjectList)).apply();
    }

    /**
     * 从SharedPreferences加载科目列表（使用Gson反序列化）
     * 若本地无数据，则初始化默认科目
     */
    private void loadSubjects() {
        SharedPreferences sp = requireContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
        String json = sp.getString(PREF_SUBJECTS, null);  // 获取保存的JSON字符串
        if (json != null) {
            // 定义Gson反序列化的类型（ArrayList<String>）
            Type type = new TypeToken<ArrayList<String>>() {}.getType();
            subjectList = new Gson().fromJson(json, type);  // 反序列化为List
        } else {
            // 初始化默认科目
            subjectList.addAll(Arrays.asList("英语", "数学", "物理", "化学"));
        }
    }
}