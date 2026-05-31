# Java课堂AI测试系统

一个基于 **Java Swing** + **DeepSeek API** 的课堂AI出题与答题桌面应用。

用户输入关键词，AI 自动生成选择题，支持多题分页导航、在线作答、即时判卷、答题高亮、成绩汇总与再来一组。

---

## 功能特性

- **AI 智能出题** — 调用 DeepSeek API，根据关键词自动生成选择题（JSON 数组格式）
- **多题分页** — 一次生成多道题目，支持「上一题 / 下一题」导航与题号显示
- **即时判卷** — 选择答案后确认，立即显示对错与详细解析（可滚动文本框）
- **答题高亮** — 提交后保留选择，正确答案标绿，错误选项标红，禁用选项防修改
- **重做本题** — 已答题可重置当前题目重新作答
- **成绩汇总** — 全部答完后自动弹出得分率、进度条、每题详情
- **再来一组** — 回到输入界面，可重新输入关键词再次出题
- **加载反馈** — API 请求期间显示模态加载对话框（可取消）
- **长文本支持** — 标题、选项、解析均支持自动换行与滚动查看
- **固定窗口** — 800x600 固定大小，内容可滚动

## 项目结构

```
java-gui-demo/
├── pom.xml                          # Maven 构建配置 (JDK 17, Gson)
├── README.md
├── src/
│   ├── main/
│   │   ├── java/com/cdut/
│   │   │   ├── MainUI.java          # 主界面入口 + 多题分页 + 成绩汇总
│   │   │   ├── MyRequest.java       # DeepSeek API 请求封装
│   │   │   └── BGPanel.java         # 背景图片面板
│   │   └── resources/icons/
│   │       ├── Logo.png             # 窗口图标
│   │       ├── AI_BG.png            # 背景图片
│   │       └── finger.png           # 按钮图标
│   └── test/
└── target/                          # 编译输出
```

## 快速开始

### 环境要求

- **JDK 17+**
- **Maven 3.6+**
- **DeepSeek API Key**

### 1. 设置 API Key

```bash
# Windows CMD
set DEEPSEEK=sk-你的密钥

# Windows PowerShell
$env:DEEPSEEK="sk-你的密钥"

# Linux / macOS / Git Bash
export DEEPSEEK=sk-你的密钥
```

或在 **IntelliJ IDEA** 中：`Run` → `Edit Configurations` → `Environment variables` → 添加 `DEEPSEEK=sk-你的密钥`

### 2. 编译运行

```bash
# 编译
mvn clean package

# 运行（需先设置 DEEPSEEK 环境变量）
java -jar target/java-gui-demo-1.0-SNAPSHOT.jar
```

或在 IDEA 中直接运行 `com.cdut.MainUI`。

### 3. 使用

1. 在输入框中输入试题关键词，例如：
   - `请出3道Java继承相关的单选题`
   - `生成2道关于数据库范式的选择题`
2. 点击「开始咨询AI」按钮，等待 AI 生成题目
3. 逐题作答，点击「确认答案」查看对错与解析
4. 已答题自动高亮（绿对红错），可使用「重做本题」重置
5. 通过「上一题 / 下一题」切换题目
6. 全部答完后自动弹出成绩汇总
7. 点击「再来一组」或「返回首页」重新出题

## 核心类说明

### `MainUI.java`
程序入口与主界面。负责窗口创建、输入界面与答题界面切换、AI 调用与响应解析、多题分页状态管理、成绩汇总。

核心数据流：
```
用户输入关键词 → showInputPanel()
    → 模态加载对话框 → 后台线程调 DeepSeek API
    → 解析 JSON 数组 → 存为全局状态 (questions, currentIndex, answered, correctFlags, userSelections)
    → showQuestion() 渲染题目
    → 用户作答 → 确认答案 → 高亮 + 记录 → 下一题
    → 全部答完 → showSummary() 自动弹出
```

**内部数据模型（Question）：**
```java
static class Question {
    String title;              // 题目文本
    List<String> options;      // 四个选项 (如 ["A.xxx", "B.xxx", ...])
    String answer;             // 正确答案标识 (如 "A")
    String explanation;        // 答案解析
}
```

**AI 响应格式（JSON 数组）：**
```json
[
  {
    "title": "题目1",
    "options": ["A.选项1", "B.选项2", "C.选项3", "D.选项4"],
    "answer": "B",
    "explanation": "解析内容"
  }
]
```

### `MyRequest.java`
DeepSeek API 的 HTTP 请求封装：
- 从环境变量 `DEEPSEEK` 读取 API Key
- 复用 HttpClient 连接池，连接超时 10s，读取超时 30s
- 分类处理 HTTP 错误（401 认证失败、429 频率限制、500 服务端异常）

### `BGPanel.java`
带背景图片的自定义 JPanel，图片自动拉伸填满面板。

## 技术栈

| 技术 | 用途 |
|------|------|
| Java 17+ | 语言版本 |
| Swing | 图形用户界面 |
| Maven | 构建与依赖管理 |
| Gson 2.10.1 | JSON 解析 |
| java.net.http | HTTP 客户端（JDK 11+ 内置） |
| DeepSeek API | AI 出题接口 |

## 常见问题

### API Key 无效 (401)
- 检查环境变量 `DEEPSEEK` 是否正确设置
- 登录 [DeepSeek 平台](https://platform.deepseek.com) 确认 Key 有效且账户有余额

### AI 返回格式错误
- 检查网络连接是否正常
- AI 可能返回了非 JSON 内容，可在控制台查看原始输出

### 窗口内容显示不全
- 窗口固定 800x600，内容区域可垂直滚动
- 标题或选项过长时会自动换行
