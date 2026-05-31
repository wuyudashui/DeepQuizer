package com.cdut;

import com.google.gson.Gson;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * DeepSeek API 请求封装类
 *
 * <p>负责与 DeepSeek API 通信，发送用户问题并获取 AI 回复。
 * API Key 从环境变量 {@code DEEPSEEK} 读取，禁止硬编码在代码中。</p>
 *
 * <p>使用 Java 11+ 内置的 {@link java.net.http.HttpClient} 发送 HTTP 请求，
 * 使用 Gson 解析 JSON 响应。</p>
 *
 * <h3>API 信息</h3>
 * <ul>
 *   <li>URL: https://api.deepseek.com/chat/completions</li>
 *   <li>Model: deepseek-chat</li>
 *   <li>Method: POST</li>
 * </ul>
 *
 * @version 2.0
 */
public class MyRequest {

    // ==================== API 常量 ====================
    /** DeepSeek API 端点 */
    private static final String API_URL = "https://api.deepseek.com/chat/completions";
    /** 使用的模型名称 */
    private static final String MODEL_NAME = "deepseek-chat";
    /** 默认生成温度（0~2，越低越确定，越高越有创意） */
    private static final double DEFAULT_TEMPERATURE = 0.7;
    /** 最大输出 token 数 */
    private static final int DEFAULT_MAX_TOKENS = 1000;

    // ==================== 超时常量 ====================
    /** 建立连接超时时间 */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    /** 读取响应超时时间 */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);

    // ==================== API Key（从环境变量读取，禁止硬编码） ====================
    private static final String API_KEY = System.getenv("DEEPSEEK");

    // ==================== 可复用实例 ====================
    private final HttpClient httpClient;
    private final Gson gson;

    /**
     * 构造方法：初始化 HttpClient 和 Gson 实例
     *
     * <p>HttpClient 在整个对象生命周期内复用，以利用连接池提高性能。
     * 同时设置连接超时和读取超时，避免请求卡死。</p>
     */
    public MyRequest() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        this.gson = new Gson();
    }

    /**
     * 发送请求并返回 AI 的回复内容
     *
     * @param userQuestion 用户输入的问题
     * @return AI 回答的文本内容
     * @throws IllegalStateException 如果 API Key 未设置
     * @throws RuntimeException      如果请求失败（网络错误、API 错误等）
     */
    public String ask(String userQuestion) {
        // 1. 校验 API Key 是否已设置
        if (API_KEY == null || API_KEY.isBlank()) {
            throw new IllegalStateException("未设置环境变量 DEEPSEEK，请在运行配置中添加");
        }

        // 2. 构造消息列表
        List<Message> messages = new ArrayList<>();
        messages.add(new Message("user", userQuestion));

        // 3. 构造请求体并序列化为 JSON
        ChatRequest requestBody = new ChatRequest(
                MODEL_NAME, messages, DEFAULT_TEMPERATURE, DEFAULT_MAX_TOKENS
        );
        String requestBodyJson = gson.toJson(requestBody);
        System.out.println(">>> 请求体: " + requestBodyJson);

        try {
            // 4. 构造 HTTP 请求（含读取超时）
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + API_KEY)
                    .timeout(READ_TIMEOUT)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBodyJson))
                    .build();

            System.out.println(">>> 准备发送请求...");

            // 5. 发送请求并获取响应
            HttpResponse<String> httpResponse = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString()
            );

            // 6. 根据状态码处理响应
            int statusCode = httpResponse.statusCode();
            String responseBody = httpResponse.body();

            if (statusCode == 200) {
                System.out.println(">>> 响应成功");
                ChatResponse chatResponse = gson.fromJson(responseBody, ChatResponse.class);
                String content = chatResponse.getChoices().get(0).getMessage().getContent();
                return content != null ? content : "";
            } else {
                // 构建带分类信息的错误消息
                String errorMsg = buildErrorMessage(statusCode, responseBody);
                throw new RuntimeException(errorMsg);
            }

        } catch (java.net.http.HttpConnectTimeoutException e) {
            throw new RuntimeException("连接超时：无法连接到 DeepSeek API，请检查网络", e);
        } catch (java.net.http.HttpTimeoutException e) {
            throw new RuntimeException("读取超时：AI 响应时间过长，请稍后重试", e);
        } catch (java.net.ConnectException e) {
            throw new RuntimeException("网络连接失败：请检查网络连接", e);
        } catch (RuntimeException e) {
            // 已经封装过的异常直接抛出
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("请求异常：" + e.getMessage(), e);
        }
    }

    /**
     * 根据 HTTP 状态码构建用户友好的错误消息
     *
     * @param statusCode  HTTP 状态码
     * @param responseBody 响应体内容（可能为 null）
     * @return 格式化后的中文错误描述
     */
    private String buildErrorMessage(int statusCode, String responseBody) {
        String detail = (responseBody != null && responseBody.length() > 200)
                ? responseBody.substring(0, 200) + "..."
                : responseBody;

        switch (statusCode) {
            case 400:
                return "请求参数错误（400）：" + detail;
            case 401:
                return "认证失败（401）：API Key 无效或未授权，请检查 DEEPSEEK 环境变量";
            case 429:
                return "请求过于频繁（429）：已达到 API 频率限制，请稍后重试";
            case 500:
                return "服务器内部错误（500）：DeepSeek 服务端异常，请稍后重试";
            case 503:
                return "服务不可用（503）：DeepSeek 服务暂时不可用，请稍后重试";
            default:
                return "请求失败，状态码：" + statusCode + "\n响应：" + (detail != null ? detail : "无");
        }
    }

    // ==================== 内部数据结构 ====================
    //
    // 严格按照 DeepSeek API 文档定义的数据结构。
    // 注意：必须为 Gson 反序列化提供 getter 方法，否则会解析失败。

    /**
     * 消息体（角色 + 内容）
     */
    static class Message {
        private String role;
        private String content;

        public Message(String role, String content) {
            this.role = role;
            this.content = content;
        }

        /** Gson 反序列化需要此 getter */
        public String getContent() {
            return content;
        }
    }

    /**
     * Chat 请求体
     */
    static class ChatRequest {
        private String model;
        private List<Message> messages;
        private double temperature;
        private int max_tokens;

        public ChatRequest(String model, List<Message> messages, double temperature, int max_tokens) {
            this.model = model;
            this.messages = messages;
            this.temperature = temperature;
            this.max_tokens = max_tokens;
        }
    }

    /**
     * Chat 响应体
     */
    static class ChatResponse {
        private List<Choice> choices;

        public List<Choice> getChoices() {
            return choices;
        }

        static class Choice {
            private Message message;

            public Message getMessage() {
                return message;
            }
        }
    }
}