package com.cdut;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.List;
import javax.swing.*;
import java.awt.*;

/**
 * Java课堂AI测试系统 - 主界面
 *
 * <p>支持多题分页模式：AI 返回 JSON 数组格式的多道选择题，
 * UI 以分页方式逐题展示，支持题号导航、确认答案、下一题、返回首页。</p>
 */
public class MainUI {

    // ==================== 数据模型 ====================

    /**
     * 单道题目的数据结构，与 AI 返回的 JSON 字段对应
     */
    static class Question {
        String title;
        List<String> options;
        String answer;
        String explanation;
    }

    /** 当前加载的全部题目（由 API 返回解析得到） */
    private static List<Question> questions;
    /** 当前正在展示的题号（0-based） */
    private static int currentIndex = 0;
    /** 每道题是否已确认答案 */
    private static boolean[] answered;
    /** 每道题是否回答正确（仅在 answered[i] 为 true 时有效） */
    private static boolean[] correctFlags;
    /** 每道题用户选择的选项文本（null 表示未答） */
    private static String[] userSelections;

    // ==================== 主入口 ====================

    public static void main(String[] args) {
        final int Width = 800;
        final int Height = 600;

        // 创建窗体
        JFrame frame = new JFrame("Java课堂AI测试系统");
        int x = (Toolkit.getDefaultToolkit().getScreenSize().width - Width) / 2;
        int y = (Toolkit.getDefaultToolkit().getScreenSize().height - Height) / 2;
        frame.setBounds(x, y, Width, Height);
        frame.setResizable(false);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 窗口图标
        java.net.URL iconUrl = MainUI.class.getResource("/icons/Logo.png");
        if (iconUrl != null) frame.setIconImage(new ImageIcon(iconUrl).getImage());

        // 背景面板
        java.net.URL bgUrl = MainUI.class.getResource("/icons/AI_BG.png");
        Image bgImage = (bgUrl != null) ? new ImageIcon(bgUrl).getImage() : null;
        final BGPanel bgPanel = new BGPanel(bgImage);

        frame.setLayout(new BorderLayout());
        frame.add(bgPanel, BorderLayout.CENTER);
        frame.setVisible(true);

        // 显示输入界面
        showInputPanel(bgPanel, frame);
    }

    // ============================================================
    //  输入界面
    // ============================================================

    /**
     * 显示关键词输入界面
     */
    private static void showInputPanel(BGPanel bgPanel, JFrame frame) {
        bgPanel.removeAll();

        Box vBox = Box.createVerticalBox();

        // 标题行
        Box box1 = Box.createHorizontalBox();
        JLabel lbl_appTitle = new JLabel("Java课堂AI测试系统");
        lbl_appTitle.setFont(new Font("微软雅黑", Font.BOLD, 36));
        box1.add(lbl_appTitle);

        // 提示行
        Box box2 = Box.createHorizontalBox();
        JLabel lbl_tips = new JLabel("请输入试题的关键词：");
        lbl_tips.setFont(new Font("微软雅黑", Font.PLAIN, 18));
        JTextField tf_tips = new JTextField(30);
        tf_tips.setText("例如：请出3道Java语言中继承相关的单选题");
        box2.add(lbl_tips);
        box2.add(Box.createHorizontalStrut(20));
        box2.add(tf_tips);

        // 按钮行
        Box box3 = Box.createHorizontalBox();
        java.net.URL fingerUrl = MainUI.class.getResource("/icons/finger.png");
        ImageIcon fingerIcon = (fingerUrl != null) ? new ImageIcon(fingerUrl) : null;
        JButton btn_ok = new JButton("开始咨询AI", fingerIcon);
        box3.add(btn_ok);

        vBox.add(Box.createVerticalStrut(80));
        vBox.add(box1);
        vBox.add(Box.createVerticalStrut(60));
        vBox.add(box2);
        vBox.add(Box.createVerticalStrut(60));
        vBox.add(box3);

        bgPanel.add(vBox);
        bgPanel.revalidate();
        bgPanel.repaint();

        // ---- 按钮点击：调用 AI 出题 ----
        btn_ok.addActionListener(e -> {
            String tips = tf_tips.getText().trim();
            if (tips.isEmpty() || tips.equals("例如：请出3道Java语言中继承相关的单选题")) {
                JOptionPane.showMessageDialog(frame, "请输入有效的提示词");
                return;
            }

            // 模态加载对话框（带取消按钮）
            JDialog loadingDialog = new JDialog(frame, "请稍候", true);
            loadingDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
            loadingDialog.setLayout(new BorderLayout(10, 10));
            JLabel lblLoading = new JLabel("<html>⏳ AI 出题中，请稍候...</html>");
            lblLoading.setFont(new Font("微软雅黑", Font.PLAIN, 16));
            lblLoading.setHorizontalAlignment(SwingConstants.CENTER);
            JButton btnCancel = new JButton("取消");
            btnCancel.setFont(new Font("微软雅黑", Font.PLAIN, 14));
            JPanel bottomPanel = new JPanel();
            bottomPanel.add(btnCancel);
            loadingDialog.add(lblLoading, BorderLayout.CENTER);
            loadingDialog.add(bottomPanel, BorderLayout.SOUTH);
            loadingDialog.setSize(350, 150);
            loadingDialog.setLocationRelativeTo(frame);

            // 标记线程是否被取消（用数组绕过 effectively final 限制）
            final boolean[] cancelled = {false};
            btnCancel.addActionListener(ev -> {
                cancelled[0] = true;
                loadingDialog.dispose();
            });

            Thread workerThread = new Thread(() -> {
                try {
                    // 每次循环检查是否被取消
                    if (cancelled[0]) return;
                    MyRequest myRequest = new MyRequest();
                    // 要求 AI 返回 JSON 数组格式的多道题
                    String fullPrompt = tips
                            + "\n请严格按照JSON数组格式返回多道选择题，每个元素包含以下字段：\n"
                            + "  - title: 题目文本\n"
                            + "  - options: 长度为4的字符串数组，如 [\"A.选项1\",\"B.选项2\",\"C.选项3\",\"D.选项4\"]\n"
                            + "  - answer: 正确答案标识，如 \"A\"\n"
                            + "  - explanation: 答案解析\n"
                            + "示例：\n"
                            + "[{\"title\":\"题目1\",\"options\":[\"A.选项1\",\"B.选项2\",\"C.选项3\",\"D.选项4\"],\"answer\":\"B\",\"explanation\":\"解析1\"}]\n"
                            + "只返回JSON数组，不要包含任何额外文字或代码块标记。";
                    String response = myRequest.ask(fullPrompt);
                    System.out.println("AI 原始返回：\n" + response);

                    SwingUtilities.invokeLater(loadingDialog::dispose);

                    // 解析 JSON 数组为题目列表
                    Gson gson = new Gson();
                    Type listType = new TypeToken<List<Question>>() {}.getType();
                    List<Question> parsed = gson.fromJson(response, listType);

                    if (parsed == null || parsed.isEmpty()) {
                        SwingUtilities.invokeLater(() -> {
                            JOptionPane.showMessageDialog(frame, "AI 返回格式错误，未解析到有效题目\n请检查关键词后重试。\n\n原始内容：\n" + response);
                            // 确保输入界面可见，用户可重新操作
                            vBox.setVisible(true);
                            bgPanel.revalidate();
                            bgPanel.repaint();
                        });
                        return;
                    }

                    // 存为全局状态
                    questions = parsed;
                    currentIndex = 0;
                    answered = new boolean[questions.size()];
                    correctFlags = new boolean[questions.size()];
                    userSelections = new String[questions.size()];

                    SwingUtilities.invokeLater(() -> {
                        vBox.setVisible(false);
                        showQuestion(bgPanel, frame);
                        bgPanel.revalidate();
                        bgPanel.repaint();
                    });

                } catch (Exception ex) {
                    if (!cancelled[0]) {
                        SwingUtilities.invokeLater(loadingDialog::dispose);
                        SwingUtilities.invokeLater(() ->
                                JOptionPane.showMessageDialog(frame, "请求出错：" + ex.getMessage()));
                    }
                }
            });
            workerThread.start();

            SwingUtilities.invokeLater(() -> loadingDialog.setVisible(true));
        });
    }

    // ============================================================
    //  答题界面（多题分页）
    // ============================================================

    /** 高亮颜色：正确选项 */
    private static final Color COLOR_CORRECT = new Color(0, 150, 0);
    /** 高亮颜色：用户选错 */
    private static final Color COLOR_WRONG = new Color(200, 0, 0);

    /**
     * 根据 currentIndex 刷新当前题目界面
     */
    private static void showQuestion(BGPanel bgPanel, JFrame frame) {
        if (questions == null || questions.isEmpty()) return;
        if (currentIndex < 0) currentIndex = 0;
        if (currentIndex >= questions.size()) currentIndex = questions.size() - 1;

        Question q = questions.get(currentIndex);
        boolean alreadyAnswered = answered[currentIndex];

        bgPanel.removeAll();

        Box vBox = Box.createVerticalBox();

        // ===== 题号标签 =====
        JLabel lblIndex = new JLabel("第 " + (currentIndex + 1) + " / " + questions.size() + " 题");
        lblIndex.setFont(new Font("微软雅黑", Font.BOLD, 18));
        lblIndex.setAlignmentX(Component.CENTER_ALIGNMENT);
        vBox.add(Box.createVerticalStrut(20));
        vBox.add(lblIndex);
        vBox.add(Box.createVerticalStrut(15));

        // ===== 题目标题（等宽字体，支持代码显示 + 水平滚动） =====
        JTextArea taTitle = new JTextArea(q.title);
        taTitle.setFont(new Font("微软雅黑", Font.BOLD, 22));
        taTitle.setEditable(false);
        taTitle.setLineWrap(true);
        taTitle.setWrapStyleWord(true);
        taTitle.setOpaque(false);
        taTitle.setBorder(BorderFactory.createEmptyBorder());
        taTitle.setRows(4);
        JScrollPane titleScroll = new JScrollPane(taTitle);
        titleScroll.setBorder(null);
        titleScroll.setOpaque(false);
        titleScroll.getViewport().setOpaque(false);
        titleScroll.setMaximumSize(new Dimension(750, 120));
        titleScroll.setPreferredSize(new Dimension(750, 80));
        titleScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        vBox.add(titleScroll);
        vBox.add(Box.createVerticalStrut(20));

        // ===== 选项区 =====
        ButtonGroup group = new ButtonGroup();
        JRadioButton[] radioRefs = new JRadioButton[4];
        String[] optionTexts = new String[4];
        JTextArea[] optionTextAreas = new JTextArea[4];

        for (int i = 0; i < 4 && i < q.options.size(); i++) {
            optionTexts[i] = q.options.get(i);
            JRadioButton rb = new JRadioButton();
            rb.setOpaque(false);
            group.add(rb);
            radioRefs[i] = rb;

            JTextArea taOpt = new JTextArea(q.options.get(i));
            taOpt.setFont(new Font("微软雅黑", Font.PLAIN, 18));
            taOpt.setEditable(false);
            taOpt.setLineWrap(true);
            taOpt.setWrapStyleWord(true);
            taOpt.setOpaque(false);
            taOpt.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
            taOpt.setColumns(35);
            optionTextAreas[i] = taOpt;

            // 仅未答题时才可点击选中
            if (!alreadyAnswered) {
                taOpt.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        rb.setSelected(true);
                    }
                });
                taOpt.setCursor(new Cursor(Cursor.HAND_CURSOR));
            }

            JPanel optPanel = new JPanel(new BorderLayout(8, 0));
            optPanel.setOpaque(false);
            optPanel.add(rb, BorderLayout.WEST);
            optPanel.add(taOpt, BorderLayout.CENTER);
            if (!alreadyAnswered) {
                optPanel.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        rb.setSelected(true);
                    }
                });
            }

            vBox.add(optPanel);
            vBox.add(Box.createVerticalStrut(10));
        }

        // ===== 如果已答题：恢复选择 + 高亮 =====
        if (alreadyAnswered) {
            String userChoice = userSelections[currentIndex];
            for (int i = 0; i < radioRefs.length; i++) {
                if (radioRefs[i] == null) continue;
                radioRefs[i].setEnabled(false);

                boolean isCorrectAnswer = optionTexts[i].startsWith(q.answer + ".");
                boolean isUserSelection = optionTexts[i].equals(userChoice);

                if (isCorrectAnswer) {
                    optionTextAreas[i].setForeground(COLOR_CORRECT);
                    optionTextAreas[i].setText("✔ " + optionTexts[i]);
                } else if (isUserSelection && !correctFlags[currentIndex]) {
                    optionTextAreas[i].setForeground(COLOR_WRONG);
                    optionTextAreas[i].setText("✘ " + optionTexts[i]);
                }

                // 恢复用户选择
                if (isUserSelection) {
                    radioRefs[i].setSelected(true);
                }
            }
        }

        vBox.add(Box.createVerticalStrut(15));

        // ===== 按钮行（分两行，避免拥挤） =====
        // 第一行：导航 + 确认
        Box btnRow1 = Box.createHorizontalBox();
        btnRow1.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton prevBtn = new JButton("<html>◀ 上一题</html>");
        prevBtn.setFont(new Font("微软雅黑", Font.PLAIN, 15));
        prevBtn.setEnabled(currentIndex > 0);
        btnRow1.add(prevBtn);
        btnRow1.add(Box.createHorizontalStrut(10));

        JButton confirmBtn = new JButton("确认答案");
        confirmBtn.setFont(new Font("微软雅黑", Font.BOLD, 15));
        confirmBtn.setEnabled(!alreadyAnswered);
        btnRow1.add(confirmBtn);
        btnRow1.add(Box.createHorizontalStrut(10));

        JButton nextBtn = new JButton("<html>下一题 ▶</html>");
        nextBtn.setFont(new Font("微软雅黑", Font.PLAIN, 15));
        nextBtn.setEnabled(currentIndex < questions.size() - 1);
        btnRow1.add(nextBtn);

        vBox.add(btnRow1);
        vBox.add(Box.createVerticalStrut(10));

        // 第二行：重做 + 返回
        Box btnRow2 = Box.createHorizontalBox();
        btnRow2.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton redoBtn = new JButton("重做本题");
        redoBtn.setFont(new Font("微软雅黑", Font.PLAIN, 15));
        redoBtn.setEnabled(alreadyAnswered);
        btnRow2.add(redoBtn);
        btnRow2.add(Box.createHorizontalStrut(10));

        JButton backBtn = new JButton("返回首页");
        backBtn.setFont(new Font("微软雅黑", Font.PLAIN, 15));
        btnRow2.add(backBtn);

        vBox.add(btnRow2);
        vBox.add(Box.createVerticalStrut(30));

        // ===== 全部答完后的汇总按钮 =====
        final JButton[] summaryBtnHolder = new JButton[1];
        boolean allDone = true;
        for (boolean a : answered) { if (!a) { allDone = false; break; } }
        if (allDone) {
            summaryBtnHolder[0] = new JButton("<html>📊 查看成绩汇总</html>");
            summaryBtnHolder[0].setFont(new Font("微软雅黑", Font.BOLD, 15));
            summaryBtnHolder[0].setAlignmentX(Component.CENTER_ALIGNMENT);
            vBox.add(summaryBtnHolder[0]);
            vBox.add(Box.createVerticalStrut(15));

            summaryBtnHolder[0].addActionListener(ev -> showSummary(bgPanel, frame));
        }

        vBox.add(Box.createVerticalStrut(20));

        // ===== 外套滚动面板 =====
        JScrollPane outerScroll = new JScrollPane(vBox);
        outerScroll.setBorder(null);
        outerScroll.getVerticalScrollBar().setUnitIncrement(16);
        outerScroll.setOpaque(false);
        outerScroll.getViewport().setOpaque(false);

        bgPanel.add(outerScroll);
        bgPanel.revalidate();
        bgPanel.repaint();

        // ============================================================
        //  事件绑定
        // ============================================================

        // 确认答案
        confirmBtn.addActionListener(ev -> {
            String selectedText = null;
            for (int i = 0; i < radioRefs.length; i++) {
                if (radioRefs[i] != null && radioRefs[i].isSelected()) {
                    selectedText = optionTexts[i];
                    break;
                }
            }
            if (selectedText == null) {
                JOptionPane.showMessageDialog(bgPanel, "请先选择一个答案");
                return;
            }

            boolean isCorrect = selectedText.startsWith(q.answer);
            answered[currentIndex] = true;
            correctFlags[currentIndex] = isCorrect;
            userSelections[currentIndex] = selectedText;

            String msg = isCorrect
                    ? "✅ 回答正确！\n\n📖 " + q.explanation
                    : "❌ 回答错误\n\n正确答案：" + q.answer + "\n\n📖 " + q.explanation;
            showLongTextDialog(bgPanel, msg);

            // ---- 直接高亮现有组件，不重新渲染 ----
            for (int i = 0; i < radioRefs.length; i++) {
                if (radioRefs[i] == null) continue;
                radioRefs[i].setEnabled(false);

                boolean isCorrectAnswer = optionTexts[i].startsWith(q.answer + ".");
                boolean isUserSelection = optionTexts[i].equals(selectedText);

                if (isCorrectAnswer) {
                    optionTextAreas[i].setForeground(COLOR_CORRECT);
                    optionTextAreas[i].setText("✔ " + optionTexts[i]);
                } else if (isUserSelection && !isCorrect) {
                    optionTextAreas[i].setForeground(COLOR_WRONG);
                    optionTextAreas[i].setText("✘ " + optionTexts[i]);
                }
            }

            // 禁用确认按钮，启用重做按钮
            confirmBtn.setEnabled(false);
            redoBtn.setEnabled(true);
        });

        // 上一题
        prevBtn.addActionListener(ev -> {
            currentIndex--;
            showQuestion(bgPanel, frame);
        });

        // 下一题
        nextBtn.addActionListener(ev -> {
            currentIndex++;
            showQuestion(bgPanel, frame);
        });

        // 重做本题
        redoBtn.addActionListener(ev -> {
            answered[currentIndex] = false;
            correctFlags[currentIndex] = false;
            userSelections[currentIndex] = null;
            showQuestion(bgPanel, frame);
        });

        // 返回首页
        backBtn.addActionListener(ev -> {
            questions = null;
            currentIndex = 0;
            answered = null;
            correctFlags = null;
            userSelections = null;
            showInputPanel(bgPanel, frame);
        });
    }

    // ============================================================
    //  成绩汇总界面
    // ============================================================

    /**
     * 显示全部题目的答题汇总（含得分率 + 再来一组）
     */
    private static void showSummary(BGPanel bgPanel, JFrame frame) {
        if (questions == null || questions.isEmpty()) return;

        int answeredCount = 0;
        int correctCount = 0;
        int wrongCount = 0;
        for (int i = 0; i < questions.size(); i++) {
            if (answered[i]) {
                answeredCount++;
                if (correctFlags[i]) correctCount++;
                else wrongCount++;
            }
        }
        int unanswered = questions.size() - answeredCount;
        int total = questions.size();
        int scorePercent = (int) Math.round((double) correctCount / total * 100);

        // 得分率等级
        String scoreLevel;
        Color scoreColor;
        if (scorePercent >= 90) {
            scoreLevel = "优秀 🏆";
            scoreColor = COLOR_CORRECT;
        } else if (scorePercent >= 70) {
            scoreLevel = "良好 👍";
            scoreColor = COLOR_CORRECT;
        } else if (scorePercent >= 60) {
            scoreLevel = "及格 👌";
            scoreColor = new Color(180, 140, 0); // 暗金
        } else {
            scoreLevel = "需努力 💪";
            scoreColor = COLOR_WRONG;
        }

        // ASCII 进度条（10 格）
        int barTotal = 10;
        int filled = (int) Math.round((double) correctCount / total * barTotal);
        StringBuilder bar = new StringBuilder("[");
        for (int i = 0; i < barTotal; i++) {
            bar.append(i < filled ? "█" : "░");
        }
        bar.append("] ").append(scorePercent).append("%");

        bgPanel.removeAll();
        Box vBox = Box.createVerticalBox();

        JLabel lblTitle = new JLabel("<html><div style='text-align:center;white-space:nowrap'>📊 成绩汇总</div></html>");
        lblTitle.setFont(new Font("微软雅黑", Font.BOLD, 24));
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        vBox.add(Box.createVerticalStrut(50));
        vBox.add(lblTitle);
        vBox.add(Box.createVerticalStrut(15));

        // ---- 得分率（分数 + 等级合并为一行） ----
        JLabel lblScore = new JLabel("<html><span style='font-size:56px'>" + scorePercent + "分</span>"
                + "&nbsp;&nbsp;<span style='font-size:24px'>" + scoreLevel + "</span></html>");
        lblScore.setForeground(scoreColor);
        lblScore.setAlignmentX(Component.CENTER_ALIGNMENT);
        vBox.add(lblScore);
        vBox.add(Box.createVerticalStrut(15));

        // ---- 进度条 ----
        JLabel lblBar = new JLabel("<html>" + bar + "</html>");
        lblBar.setFont(new Font("Consolas", Font.PLAIN, 20));
        lblBar.setAlignmentX(Component.CENTER_ALIGNMENT);
        vBox.add(lblBar);
        vBox.add(Box.createVerticalStrut(20));

        // ---- 统计详情 ----
        JTextArea ta = new JTextArea();
        ta.setFont(new Font("微软雅黑", Font.PLAIN, 17));
        ta.setEditable(false);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setOpaque(false);
        String stats = "总题数：" + total + " 题"
                + "    已答：" + answeredCount + " 题\n"
                + "✅ 正确：" + correctCount + " 题"
                + "    ❌ 错误：" + wrongCount + " 题"
                + "    ⬜ 未答：" + unanswered + " 题";
        ta.setText(stats);
        ta.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        vBox.add(ta);
        vBox.add(Box.createVerticalStrut(15));

        // ---- 每题详情（含用户选项 vs 正确答案） ----
        StringBuilder detail = new StringBuilder("📋 各题情况：\n");
        for (int i = 0; i < total; i++) {
            detail.append("  第 ").append(i + 1).append(" 题：");
            if (!answered[i]) {
                detail.append("⬜ 未作答\n");
            } else {
                String userChosen = userSelections[i] != null ? userSelections[i] : "（未记录）";
                Question q = questions.get(i);
                String correctAns = q.answer;
                // 找到完整正确答案文本
                String correctFull = "";
                for (String opt : q.options) {
                    if (opt.startsWith(correctAns + ".")) {
                        correctFull = opt;
                        break;
                    }
                }
                if (correctFlags[i]) {
                    detail.append("✅ 正确\n     用户选：").append(userChosen).append("\n");
                } else {
                    detail.append("❌ 错误\n     用户选：").append(userChosen)
                            .append("\n     正确答案：").append(correctFull.isEmpty() ? correctAns : correctFull).append("\n");
                }
            }
        }
        JTextArea taDetail = new JTextArea(detail.toString());
        taDetail.setFont(new Font("微软雅黑", Font.PLAIN, 15));
        taDetail.setEditable(false);
        taDetail.setLineWrap(true);
        taDetail.setWrapStyleWord(true);
        taDetail.setOpaque(false);
        taDetail.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
        taDetail.setRows(4);
        vBox.add(taDetail);

        vBox.add(Box.createVerticalStrut(25));

        // ---- 按钮行 ----
        Box btnRow = Box.createHorizontalBox();
        btnRow.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton againBtn = new JButton("<html>🔄 再来一组</html>");
        againBtn.setFont(new Font("微软雅黑", Font.BOLD, 15));
        btnRow.add(againBtn);

        btnRow.add(Box.createHorizontalStrut(15));

        JButton backBtn = new JButton("返回首页");
        backBtn.setFont(new Font("微软雅黑", Font.BOLD, 15));
        btnRow.add(backBtn);

        vBox.add(btnRow);
        vBox.add(Box.createVerticalStrut(40));

        // 外套滚动面板，支持长内容滚动
        JScrollPane summaryScroll = new JScrollPane(vBox);
        summaryScroll.setBorder(null);
        summaryScroll.getVerticalScrollBar().setUnitIncrement(16);
        summaryScroll.setOpaque(false);
        summaryScroll.getViewport().setOpaque(false);

        bgPanel.add(summaryScroll);
        bgPanel.revalidate();
        bgPanel.repaint();

        // ---- 再来一组：清空状态回到输入界面 ----
        againBtn.addActionListener(ev -> {
            questions = null;
            currentIndex = 0;
            answered = null;
            correctFlags = null;
            userSelections = null;
            showInputPanel(bgPanel, frame);
        });

        // ---- 返回首页 ----
        backBtn.addActionListener(ev -> {
            questions = null;
            currentIndex = 0;
            answered = null;
            correctFlags = null;
            userSelections = null;
            showInputPanel(bgPanel, frame);
        });
    }

    // ============================================================
    //  工具方法
    // ============================================================

    /**
     * 显示长文本弹窗（可滚动）
     */
    private static void showLongTextDialog(Component parent, String text) {
        JTextArea textArea = new JTextArea(text);
        textArea.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        textArea.setEditable(false);
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        textArea.setRows(10);
        textArea.setColumns(40);
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setPreferredSize(new Dimension(500, 300));
        JOptionPane.showMessageDialog(parent, scrollPane, "答题结果", JOptionPane.INFORMATION_MESSAGE);
    }
}
