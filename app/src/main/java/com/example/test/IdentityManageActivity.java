package com.example.test;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * ============================
 * 管理员身份申请审批页面
 * ============================
 * 功能：
 *  - 管理员登录后可以查看所有待审批的身份申请
 *  - 支持审批操作（同意 / 拒绝）
 *  - 与真实后端进行交互（POST 请求）
 */
public class IdentityManageActivity extends AppCompatActivity {

    // 列表适配器：用于RecyclerView的数据展示和交互处理
    private IdentityRequestAdapter adapter;
    // 请求列表数据源：存储从后端获取的待审批申请数据
    private final List<IdentityRequest> requestList = new ArrayList<>();
    // 活跃网络请求集合：保存当前已发送但未完成的OkHttp Call对象，用于页面销毁时取消请求
    private final List<Call> activeCalls = new ArrayList<>();
    // 全局Toast实例：避免短时间内多次显示Toast导致的叠加问题
    private Toast toast;
    // 空数据提示控件：当没有待审批数据时显示
    private TextView tvEmpty;

    // 后端基础地址（实际开发中需要替换为真实部署的服务器地址）
    private static final String BASE_URL = "http://your-server-address:8080";

    // OkHttp客户端配置：设置连接超时、读写超时等参数，全局共用一个实例
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS) // 连接超时时间
            .readTimeout(15, TimeUnit.SECONDS)    // 读取数据超时时间
            .writeTimeout(15, TimeUnit.SECONDS)   // 写入数据超时时间
            .build();

    // Gson实例：用于JSON数据的序列化（对象转JSON）和反序列化（JSON转对象）
    private final Gson gson = new Gson();

    // 当前管理员信息：从SharedPreferences中读取的管理员ID
    private String userId;    // 管理员ID（登录后保存在 SharedPreferences）

    /**
     * 页面创建时的初始化方法
     * 负责加载布局、初始化UI控件、读取用户信息、初始化列表等
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 加载页面布局
        setContentView(R.layout.activity_identity_manage);

        // 初始化顶部管理员信息展示控件
        TextView tvRole = findViewById(R.id.tv_role);
        TextView tvName = findViewById(R.id.tv_name);
        tvEmpty = findViewById(R.id.tv_empty);

        // 从SharedPreferences读取当前登录管理员的信息
        // SharedPreferences是Android中用于轻量级数据存储的工具
        userId = getSharedPreferences("user_prefs", MODE_PRIVATE).getString("user_id", "");
        String adminName = getSharedPreferences("user_prefs", MODE_PRIVATE).getString("name", "");
        String adminRole = getSharedPreferences("user_prefs", MODE_PRIVATE).getString("role", "");

        // 将管理员信息显示到顶部栏
        tvRole.setText(adminRole);
        tvName.setText(adminName);

        // 初始化RecyclerView（列表控件）
        RecyclerView recyclerView = findViewById(R.id.recycler_requests);
        // 设置布局管理器：LinearLayoutManager表示线性布局（类似ListView）
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        // 初始化适配器并绑定数据源
        adapter = new IdentityRequestAdapter(this, requestList);
        recyclerView.setAdapter(adapter);

        // 首次进入页面时加载待审批列表数据
        loadRequestsFromServer();
    }

    /**
     * 从后端服务器获取待审批申请列表
     * 发送POST请求，携带当前管理员ID作为参数
     */
    private void loadRequestsFromServer() {
        // 校验管理员ID是否存在，不存在则提示重新登录
        if (userId.isEmpty()) {
            showToast("未找到管理员ID，请重新登录");
            return;
        }
        // 显示加载提示
        showToast("正在加载数据...");

        try {
            // 构造请求体：将管理员ID封装成AdminRequest对象并转为JSON
            String jsonBody = new Gson().toJson(new AdminRequest(userId));
            // 创建请求体对象，指定数据类型为JSON
            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    jsonBody
            );

            // 构建POST请求：指定接口地址和请求体
            Request request = new Request.Builder()
                    .url(BASE_URL + "/api/identity/getRequests") // 后端获取申请列表的接口路径
                    .post(body)
                    .build();

            // 发送异步网络请求
            Call call = client.newCall(request);
            // 将请求添加到活跃请求集合，便于后续管理
            activeCalls.add(call);

            // 异步执行请求（回调方法运行在子线程）
            call.enqueue(new Callback() {
                /**
                 * 网络请求失败时回调（如网络异常）
                 */
                @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    // 切换到主线程更新UI
                    runOnUiThread(() -> showToast("加载失败，请检查网络"));
                }

                /**
                 * 网络请求成功返回时回调
                 */
                @SuppressLint("NotifyDataSetChanged")
                @Override public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    // 判断响应是否成功且有返回内容
                    if (response.isSuccessful() && response.body() != null) {
                        // 解析服务器返回的JSON数据
                        String json = response.body().string();
                        // 定义集合类型（Gson反序列化集合时需要指定具体类型）
                        Type listType = new TypeToken<List<IdentityRequest>>(){}.getType();
                        // 将JSON转为List<IdentityRequest>对象
                        List<IdentityRequest> tmpList = gson.fromJson(json, listType);
                        // 切换到主线程更新UI
                        runOnUiThread(() -> {
                            // 清空原有数据并添加新数据
                            requestList.clear();
                            requestList.addAll(tmpList);
                            // 通知适配器数据已更新
                            adapter.notifyDataSetChanged();
                            // 根据数据是否为空更新空提示的显示状态
                            updateEmptyView();
                        });
                    } else {
                        // 服务器返回错误状态码（如404、500等）
                        runOnUiThread(() -> showToast("服务器错误：" + response.code()));
                    }
                }
            });
        } catch (Exception e) {
            // 构造请求过程中发生异常（如JSON序列化失败）
            showToast("构造请求失败");
        }
    }

    /**
     * 处理审批操作（同意或拒绝）
     * @param actionPath 接口路径：区分同意(/api/identity/approve)和拒绝(/api/identity/reject)
     * @param applicantId 申请人ID：需要审批的用户ID
     * @param position 列表位置：当前操作的item在列表中的索引，用于更新UI
     */
    public void handleApproval(String actionPath, String applicantId, int position) {
        // 校验管理员ID
        if (userId.isEmpty()) {
            showToast("未找到管理员ID，请重新登录");
            return;
        }

        try {
            // 构造审批请求体：包含管理员ID和申请人ID
            ApprovalBody approvalBody = new ApprovalBody(userId, applicantId);
            // 转为JSON字符串
            String jsonBody = gson.toJson(approvalBody);
            // 创建请求体
            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json; charset=utf-8"),
                    jsonBody
            );

            // 构建审批请求
            Request request = new Request.Builder()
                    .url(BASE_URL + actionPath) // 拼接完整接口地址
                    .post(body)
                    .build();

            // 发送异步请求
            Call call = client.newCall(request);
            activeCalls.add(call);

            call.enqueue(new Callback() {
                /**
                 * 审批请求失败回调
                 */
                @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    runOnUiThread(() -> showToast("操作失败"));
                }

                /**
                 * 审批请求成功返回回调
                 */
                @Override public void onResponse(@NonNull Call call, @NonNull Response response) {
                    runOnUiThread(() -> {
                        if (response.isSuccessful()) {
                            // 审批成功：显示对应提示
                            showToast(actionPath.contains("approve") ? "已同意申请" : "已拒绝申请");
                            // 从列表中移除该申请并更新UI
                            adapter.removeItemSafe(position);
                            // 更新空提示显示状态
                            updateEmptyView();
                        } else {
                            // 服务器处理失败
                            showToast("服务器处理失败：" + response.code());
                        }
                    });
                }
            });
        } catch (Exception e) {
            // 构造请求失败
            showToast("构造请求失败");
        }
    }

    /**
     * 根据列表数据是否为空，更新空提示的显示状态
     * 数据为空则显示，否则隐藏
     */
    private void updateEmptyView() {
        tvEmpty.setVisibility(requestList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /**
     * 显示短提示信息（Toast）
     * 全局使用一个Toast实例，避免多次点击导致的Toast叠加
     * @param msg 提示内容
     */
    private void showToast(String msg) {
        if (toast != null) toast.cancel(); // 取消上一个未显示完的Toast
        toast = Toast.makeText(this, msg, Toast.LENGTH_SHORT);
        toast.show();
    }

    /**
     * 页面销毁时调用
     * 取消所有未完成的网络请求，避免因Activity已销毁但请求仍持有引用导致的内存泄漏
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        // 遍历所有活跃请求并取消
        for (Call call : activeCalls) {
            if (!call.isCanceled()) call.cancel();
        }
    }

    // ================== 数据模型类 ==================

    /**
     * 获取申请列表接口的请求体模型
     * 用于向后端传递管理员ID
     */
    static class AdminRequest {
        private final String adminId; // 管理员ID
        // 构造方法：初始化管理员ID
        public AdminRequest(String adminId) {
            this.adminId = adminId;
        }
    }

    /**
     * 审批操作（同意/拒绝）的请求体模型
     * 用于向后端传递管理员ID和申请人ID
     */
    static class ApprovalBody {
        private final String adminId;     // 执行审批操作的管理员ID
        private final String applicantId; // 被审批的申请人ID
        // 构造方法：初始化管理员ID和申请人ID
        public ApprovalBody(String adminId, String applicantId) {
            this.adminId = adminId;
            this.applicantId = applicantId;
        }
    }

    /**
     * 身份申请数据模型
     * 用于解析后端返回的申请列表数据
     */
    public static class IdentityRequest {
        private String applicantId; // 申请人ID
        private String name;        // 申请人姓名
        private String role;        // 申请的角色
        // getter方法：提供外部访问私有字段的接口
        public String getApplicantId() { return applicantId; }
        public String getName() { return name; }
        public String getRole() { return role; }
    }

    // ================== RecyclerView 适配器 ==================

    /**
     * 身份申请列表的适配器
     * 静态内部类 + WeakReference持有Activity，避免因适配器持有Activity引用导致的内存泄漏
     */
    private static class IdentityRequestAdapter extends RecyclerView.Adapter<IdentityRequestAdapter.VH> {
        // 弱引用持有Activity：当Activity被销毁时，不会因适配器持有引用而阻止GC回收
        private final WeakReference<IdentityManageActivity> activityRef;
        // 数据源：待审批的申请列表
        private final List<IdentityRequest> requests;

        /**
         * 适配器构造方法
         * @param act 上下文Activity
         * @param data 数据源
         */
        IdentityRequestAdapter(IdentityManageActivity act, List<IdentityRequest> data) {
            this.activityRef = new WeakReference<>(act);
            this.requests = data;
        }

        /**
         * 创建ViewHolder（列表项视图容器）
         * 负责加载列表项布局并初始化控件
         */
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            // 加载列表项布局
            android.view.View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_identity_request, parent, false);
            return new VH(v);
        }

        /**
         * 绑定数据到ViewHolder
         * 将数据源中的数据绑定到列表项的控件上，并设置交互事件
         */
        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            // 获取当前位置的申请数据
            IdentityRequest req = requests.get(pos);
            // 设置列表序号（从1开始）
            h.tvIndex.setText(String.valueOf(pos + 1));
            // 设置申请人姓名
            h.tvApplicant.setText(req.getName());
            // 设置申请的角色
            h.tvApplyRole.setText(req.getRole());

            // 同意按钮点击事件
            h.btnAgree.setOnClickListener(v -> {
                // 通过弱引用获取Activity实例，避免内存泄漏
                IdentityManageActivity act = activityRef.get();
                if (act != null) {
                    // 调用Activity的审批方法，传入同意接口路径、申请人ID和当前位置
                    act.handleApproval("/api/identity/approve", req.getApplicantId(), pos);
                }
            });

            // 拒绝按钮点击事件
            h.btnReject.setOnClickListener(v -> {
                IdentityManageActivity act = activityRef.get();
                if (act != null) {
                    // 调用Activity的审批方法，传入拒绝接口路径、申请人ID和当前位置
                    act.handleApproval("/api/identity/reject", req.getApplicantId(), pos);
                }
            });
        }

        /**
         * 获取列表项数量
         * @return 数据源的大小
         */
        @Override
        public int getItemCount() {
            return requests.size();
        }

        /**
         * 安全移除列表项并更新UI
         * 先校验位置的有效性，避免数组越界异常
         * @param pos 要移除的列表项位置
         */
        void removeItemSafe(int pos) {
            if (pos >= 0 && pos < requests.size()) {
                // 从数据源中移除
                requests.remove(pos);
                // 通知适配器移除了指定位置的项
                notifyItemRemoved(pos);
                // 通知适配器从移除位置开始的项位置发生了变化
                notifyItemRangeChanged(pos, requests.size() - pos);
            }
        }

        /**
         * ViewHolder内部类
         * 用于缓存列表项中的控件，避免频繁调用findViewById影响性能
         */
        static class VH extends RecyclerView.ViewHolder {
            // 列表项中的控件
            TextView tvIndex, tvApplicant, tvApplyRole;
            android.widget.Button btnAgree, btnReject;

            /**
             * 初始化ViewHolder，绑定列表项中的控件
             */
            VH(@NonNull android.view.View itemView) {
                super(itemView);
                tvIndex = itemView.findViewById(R.id.tv_index);         // 序号文本
                tvApplicant = itemView.findViewById(R.id.tv_applicant); // 申请人姓名文本
                tvApplyRole = itemView.findViewById(R.id.tv_apply_role); // 申请角色文本
                btnAgree = itemView.findViewById(R.id.btn_agree);       // 同意按钮
                btnReject = itemView.findViewById(R.id.btn_reject);     // 拒绝按钮
            }
        }
    }
}