package com.cdut;

import javax.swing.*;
import java.awt.*;

/**
 * 带背景图片的自定义面板
 *
 * <p>继承 {@link JPanel}，在绘制组件时先绘制背景图片，再绘制子组件。
 * 背景图片会被拉伸以填满整个面板区域。</p>
 *
 * <p>使用方式：</p>
 * <pre>{@code
 * java.net.URL url = MainUI.class.getResource("/icons/AI_BG.png");
 * Image bgImage = new ImageIcon(url).getImage();
 * BGPanel panel = new BGPanel(bgImage);
 * frame.setContentPane(panel);
 * }</pre>
 *
 * @version 2.0
 */
public class BGPanel extends JPanel {

    /** 背景图片（为 null 时不绘制背景） */
    private Image bgImage;

    /**
     * 构造一个带背景图片的面板
     *
     * @param bgImage 背景图片对象，可以为 null（此时不显示背景）
     */
    public BGPanel(Image bgImage) {
        this.bgImage = bgImage;
    }

    /**
     * 更新背景图片（可在运行时动态更换）
     *
     * @param bgImage 新的背景图片
     */
    public void setBgImage(Image bgImage) {
        this.bgImage = bgImage;
        repaint();
    }

    /**
     * 绘制组件
     *
     * <p>先调用父类 {@link JPanel#paintComponent(Graphics)} 绘制默认背景，
     * 然后将背景图片拉伸至整个面板尺寸绘制。</p>
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (bgImage != null) {
            // 将图片拉伸填满整个面板（忽略原图宽高比）
            g.drawImage(bgImage, 0, 0, getWidth(), getHeight(), this);
        }
    }
}