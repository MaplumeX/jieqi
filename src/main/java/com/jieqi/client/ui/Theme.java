package com.jieqi.client.ui;

import java.awt.Color;
import java.awt.Font;

/**
 * 揭棋客户端主题颜色与字体常量。
 */
final class Theme {

    private Theme() {}

    static final Color BG_APP          = new Color(0xF5, 0xF1, 0xE6);
    static final Color BG_TOP          = new Color(0xE7, 0xDF, 0xCF);
    static final Color BG_STATUS       = new Color(0x2B, 0x2B, 0x2B);
    static final Color FG_STATUS       = new Color(0xF0, 0xE6, 0xD2);
    static final Color FG_STATUS_ERROR = new Color(0xFF, 0xA9, 0x9A);
    static final Color FG_STATUS_INFO  = new Color(0xBF, 0xD6, 0xFF);

    static final Color BOARD_WOOD      = new Color(0xE8, 0xC8, 0x8A);
    static final Color BOARD_WOOD_DK   = new Color(0xC9, 0x9B, 0x5B);
    static final Color BOARD_LINE      = new Color(0x4B, 0x32, 0x1B);
    static final Color BOARD_RIVER     = new Color(0x6B, 0x4A, 0x2A);

    static final Color PIECE_RED       = new Color(0xC0, 0x39, 0x2B);
    static final Color PIECE_BLACK     = new Color(0x1A, 0x1A, 0x1A);
    static final Color PIECE_FACE      = new Color(0xF3, 0xE6, 0xC4);
    static final Color PIECE_FACE_DK   = new Color(0xD9, 0xC4, 0x8E);
    static final Color PIECE_BACK      = new Color(0xC4, 0x9A, 0x5B);
    static final Color PIECE_BACK_DK   = new Color(0x8A, 0x66, 0x35);

    static final Color HIGHLIGHT_SELECT = new Color(0xFF, 0xD5, 0x4D, 0xB0);
    static final Color HIGHLIGHT_LAST  = new Color(0x2F, 0x8F, 0x4F, 0xC0);

    static final Color BTN_BG          = new Color(0xFC, 0xCF, 0x7F);
    static final Color BTN_BG_ROLLOVER = new Color(0xFF, 0xDD, 0x95);
    static final Color BTN_FG          = new Color(0x4B, 0x32, 0x1B);

    static final String FONT_NAME_CJK = findCjkFont();

    static final Font FONT_TITLE       = new Font(FONT_NAME_CJK, Font.BOLD, 18);
    static final Font FONT_STATUS      = new Font(FONT_NAME_CJK, Font.PLAIN, 13);
    static final Font FONT_STATUS_BOLD = new Font(FONT_NAME_CJK, Font.BOLD, 13);
    static final Font FONT_BTN          = new Font(FONT_NAME_CJK, Font.BOLD, 13);
    static final Font FONT_PIECE        = new Font(FONT_NAME_CJK, Font.BOLD, 22);
    static final Font FONT_PIECE_BACK   = new Font(FONT_NAME_CJK, Font.BOLD, 20);
    static final Font FONT_COORD        = new Font(Font.MONOSPACED, Font.PLAIN, 11);
    static final Font FONT_RIVER        = new Font(FONT_NAME_CJK, Font.BOLD, 20);
    static final Font FONT_LABEL        = new Font(FONT_NAME_CJK, Font.PLAIN, 13);
    static final Font FONT_INPUT        = new Font(FONT_NAME_CJK, Font.PLAIN, 14);

    private static String findCjkFont() {
        String[] prefs = {
                "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC",
                "Source Han Sans SC", "SimHei", Font.SANS_SERIF
        };
        String[] available = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        java.util.Set<String> set = new java.util.HashSet<>(java.util.Arrays.asList(available));
        for (String n : prefs) {
            if (set.contains(n)) return n;
        }
        return Font.SANS_SERIF;
    }
}
