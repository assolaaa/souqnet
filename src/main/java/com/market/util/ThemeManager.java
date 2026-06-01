package com.market.util;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;

/**
 * ThemeManager — نظام الألوان الموحد
 *
 * Dark  → خلفية داكنة (#0f1117) مع accent أخضر زمردي (#00e5a0)
 * Light → خلفية فاتحة (#f8fafc) مع accent Indigo (#4338ca)
 */
public class ThemeManager {

    private static final BooleanProperty darkMode = new SimpleBooleanProperty(false);

    public static boolean isDark()           { return darkMode.get(); }
    public static void toggle()              { darkMode.set(!darkMode.get()); }
    public static BooleanProperty darkModeProperty() { return darkMode; }

    // ── خلفيات ───────────────────────────────────────────────
    public static String BG()     { return isDark() ? "#0f1117" : "#f8fafc"; }
    public static String BG2()    { return isDark() ? "#1a1d27" : "#ffffff"; }
    public static String BG3()    { return isDark() ? "#22263a" : "#f1f5f9"; }
    public static String BORDER() { return isDark() ? "#1e2130" : "#e2e8f0"; }

    // ── نصوص ─────────────────────────────────────────────────
    public static String TEXT1()  { return isDark() ? "#e8eaf0" : "#1e293b"; }
    public static String TEXT2()  { return isDark() ? "#8b90a7" : "#64748b"; }
    public static String TEXT3()  { return isDark() ? "#555b73" : "#64748b"; }

    // ── Accent ─ يتغير حسب الثيم ─────────────────────────────
    /** اللون الرئيسي للثيم الحالي */
    public static String PRIMARY()  { return isDark() ? "#00e5a0" : "#4338ca"; }
    /** لون خفيف للخلفية */
    public static String PRIMARY_BG() { return isDark() ? "#00e5a015" : "#eef2ff"; }
    /** لون الحدود */
    public static String PRIMARY_BORDER() { return isDark() ? "#00e5a033" : "#c7d2fe"; }

    // ── ألوان ثابتة ───────────────────────────────────────────
    public static String SUCCESS()   { return isDark() ? "#00e5a0" : "#10b981"; }
    public static String SUCCESS_BG(){ return isDark() ? "#00e5a015" : "#ecfdf5"; }
    public static String DANGER()    { return "#f43f5e"; }
    public static String DANGER_BG() { return isDark() ? "#f43f5e18" : "#fff1f2"; }
    public static String WARNING()   { return "#fb923c"; }
    public static String WARNING_BG(){ return isDark() ? "#fb923c18" : "#fff7ed"; }
    public static String INFO()      { return "#4d9fff"; }
    public static String INFO_BG()   { return isDark() ? "#4d9fff15" : "#eff6ff"; }

    // ── Status pills ──────────────────────────────────────────
    public static String STATUS_DONE_BG()     { return isDark() ? "#00e5a018" : "#ecfdf5"; }
    public static String STATUS_DONE_TEXT()   { return isDark() ? "#00e5a0"   : "#059669"; }
    public static String STATUS_PENDING_BG()  { return isDark() ? "#fb923c18" : "#fffbeb"; }
    public static String STATUS_PENDING_TEXT(){ return isDark() ? "#fb923c"   : "#d97706"; }
    public static String STATUS_CANCEL_BG()   { return isDark() ? "#f43f5e18" : "#fff1f2"; }
    public static String STATUS_CANCEL_TEXT() { return isDark() ? "#f43f5e"   : "#f43f5e"; }

    // ══════════════════════════════════════════════════════════
    //  أنماط CSS مركّبة
    // ══════════════════════════════════════════════════════════

    // ── خط Tajawal ─────────────────────────────────────────────
    /** اسم الخط العربي الحديث */
    public static final String FONT = "Tajawal";

    /** CSS لتطبيق الخط على كل عنصر */
    public static String fontStyle(int size, boolean bold) {
        return "-fx-font-family:'" + FONT + "';"
             + "-fx-font-size:" + size + "px;"
             + (bold ? "-fx-font-weight:bold;" : "");
    }

    public static String rootStyle() {
        return "-fx-background-color:" + BG() + ";"
             + "-fx-font-family:'" + FONT + "';"
             + "-fx-font-size:14px;";
    }

    public static String topbarStyle() {
        return "-fx-background-color:" + BG2() + ";"
             + "-fx-border-color:" + BORDER() + ";"
             + "-fx-border-width:0 0 1 0;";
    }

    public static String sidebarStyle() {
        return "-fx-background-color:" + BG2() + ";"
             + "-fx-border-color:" + BORDER() + ";"
             + "-fx-border-width:0 0 0 1;";
    }

    /** كارد عادي (بدون ظل للأداء) */
    public static String cardStyle() {
        return "-fx-background-color:" + BG2() + ";"
             + "-fx-background-radius:14;"
             + "-fx-border-color:" + BORDER() + ";"
             + "-fx-border-radius:14;"
             + "-fx-border-width:1;";
    }

    /** كارد KPI مع ظل خفيف */
    public static String kpiCardStyle(String accentColor) {
        return "-fx-background-color:" + BG2() + ";"
             + "-fx-background-radius:14;"
             + "-fx-border-color:" + BORDER() + ";"
             + "-fx-border-radius:14;"
             + "-fx-border-width:1 1 1 3;"
             + "-fx-border-left-color:" + accentColor + ";";
    }

    public static String tableStyle() {
        return "-fx-background-color:" + BG2() + ";"
             + "-fx-border-color:" + BORDER() + ";"
             + "-fx-border-radius:10;"
             + "-fx-background-radius:10;"
             + "-fx-font-family:'" + FONT + "';"
             + "-fx-font-size:13px;";
    }

    public static String fieldStyle() {
        return "-fx-background-color:" + BG3() + ";"
             + "-fx-background-radius:10;"
             + "-fx-border-color:" + BORDER() + ";"
             + "-fx-border-radius:10;"
             + "-fx-font-family:'" + FONT + "';"
             + "-fx-font-size:14px;"
             + "-fx-text-fill:" + TEXT1() + ";"
             + "-fx-prompt-text-fill:" + TEXT3() + ";";
    }

    /** أسلوب زر رئيسي */
    public static String primaryBtnStyle(String accent) {
        return "-fx-background-color:" + accent + ";"
             + "-fx-text-fill:" + (isDark() ? "#0f1117" : "#ffffff") + ";"
             + "-fx-font-family:'" + FONT + "';"
             + "-fx-font-size:14px;-fx-font-weight:bold;"
             + "-fx-background-radius:10;-fx-cursor:hand;";
    }

    /** أسلوب زر ثانوي (outlined) */
    public static String outlineBtnStyle(String accent) {
        return "-fx-background-color:" + accent + "18;"
             + "-fx-text-fill:" + accent + ";"
             + "-fx-font-size:12px;-fx-font-weight:bold;"
             + "-fx-background-radius:10;-fx-cursor:hand;"
             + "-fx-border-color:" + accent + "44;"
             + "-fx-border-radius:10;-fx-border-width:1;";
    }


    /** نمط صفوف الجدول (مناوبة) */
    public static String tableRowStyle(boolean alternate) {
        if (alternate)
            return "-fx-background-color:" + BG3() + ";-fx-border-color:transparent;";
        return "-fx-background-color:" + BG2() + ";-fx-border-color:transparent;";
    }

    /** نمط رأس الجدول */
    public static String tableHeaderStyle() {
        return "-fx-background-color:" + BG3() + ";"
             + "-fx-text-fill:" + TEXT1() + ";"
             + "-fx-font-family:'" + FONT + "';"
             + "-fx-font-size:13px;"
             + "-fx-font-weight:bold;"
             + "-fx-padding:8 12;"
             + "-fx-border-color:" + BORDER() + ";"
             + "-fx-border-width:0 0 2 0;";
    }

    /** CSS كامل للجدول يشمل الصفوف والرأس — تصميم مطابق للصور */
    public static String fullTableCSS() {
        String hdrBg   = BG3();
        String rowBg   = BG2();
        String altBg   = isDark() ? "#181b28" : "#f8fafc";
        String selBg   = "#1a56db";
        String selText = "#ffffff";
        String border  = BORDER();
        String text1   = TEXT1();
        String font    = FONT;

        StringBuilder sb = new StringBuilder();
        String cellBorder = isDark() ? "transparent" : border;
        sb.append(".table-view { -fx-background-color:" + rowBg + "; -fx-border-color:" + border + "; -fx-border-radius:10; -fx-background-radius:10; -fx-table-cell-border-color:" + cellBorder + "; }\n");
        sb.append(".table-view .virtual-flow { -fx-background-color:" + rowBg + "; }\n");
        sb.append(".table-view .column-header-background { -fx-background-color:" + hdrBg + "; -fx-background-radius:10 10 0 0; }\n");
        String darkBorder = isDark() ? "transparent" : border;
        sb.append(".table-view .column-header { -fx-background-color:transparent; -fx-border-color:transparent " + darkBorder + " " + border + " transparent; -fx-border-width:0 1 1 0; -fx-size:44px; }\n");
        sb.append(".table-view .column-header .label { -fx-text-fill:" + text1 + "; -fx-font-family:'" + font + "'; -fx-font-size:13px; -fx-font-weight:bold; -fx-alignment:CENTER_RIGHT; -fx-padding:12 14; }\n");
        sb.append(".table-view .column-header:last-visible { -fx-border-color:transparent; }\n");
        String rowBorderColor = isDark() ? "transparent" : border;
        sb.append(".table-row-cell { -fx-background-color:" + rowBg + "; -fx-border-color:" + rowBorderColor + "; -fx-border-width:0 0 1 0; -fx-cell-size:44px; }\n");
        sb.append(".table-row-cell:odd { -fx-background-color:" + altBg + "; }\n");
        sb.append(".table-row-cell:empty { -fx-background-color:" + rowBg + "; -fx-border-color:transparent; }\n");
        sb.append(".table-row-cell:empty:odd { -fx-background-color:" + rowBg + "; }\n");
        sb.append(".table-row-cell:hover { -fx-background-color:" + (isDark() ? "#ffffff08" : "#00000008") + "; }\n");
        sb.append(".table-row-cell:selected { -fx-background-color:" + selBg + "; }\n");
        sb.append(".table-row-cell:focused:selected { -fx-background-color:" + selBg + "; }\n");
        sb.append(".table-row-cell .table-cell { -fx-text-fill:" + text1 + "; -fx-font-family:'" + font + "'; -fx-font-size:13px; -fx-alignment:CENTER_RIGHT; -fx-padding:4 14; }\n");
        sb.append(".table-row-cell:selected .table-cell { -fx-text-fill:" + selText + "; }\n");
        sb.append(".table-row-cell:focused:selected .table-cell { -fx-text-fill:" + selText + "; }\n");
        sb.append(".table-view .scroll-bar:vertical { -fx-background-color:transparent; -fx-pref-width:6; }\n");
        sb.append(".table-view .scroll-bar:horizontal { -fx-background-color:transparent; -fx-pref-height:6; }\n");
        sb.append(".table-view .scroll-bar .thumb { -fx-background-color:" + border + "; -fx-background-radius:3; }\n");
        sb.append(".table-view .scroll-bar .track { -fx-background-color:transparent; }\n");
        sb.append(".table-view .filler { -fx-background-color:" + hdrBg + "; }\n");
        sb.append(".table-view .column-resize-line { -fx-background-color:" + cellBorder + "; }\n");
        sb.append(".table-view .nested-column-header { -fx-border-color:transparent; }\n");
        if (isDark()) sb.append(".table-view .table-cell { -fx-border-color:transparent; }\n");
        sb.append(".table-view .corner { -fx-background-color:" + hdrBg + "; }\n");
        sb.append(".label { -fx-font-family:'" + font + "'; }\n");
        sb.append(".button { -fx-font-family:'" + font + "'; }\n");
        sb.append(".text-field { -fx-font-family:'" + font + "'; }\n");
        sb.append(".password-field { -fx-font-family:'" + font + "'; }\n");
        sb.append(".combo-box { -fx-font-family:'" + font + "'; }\n");
        sb.append(".check-box { -fx-font-family:'" + font + "'; }\n");
        sb.append(".toggle-button { -fx-font-family:'" + font + "'; }\n");
        sb.append(".scroll-pane { -fx-background-color:transparent; -fx-background:transparent; }\n");
        sb.append(".scroll-pane > .viewport { -fx-background-color:transparent; }\n");
        sb.append(".scroll-bar:vertical .thumb { -fx-background-color:" + border + "; -fx-background-radius:3; }\n");
        sb.append(".scroll-bar:horizontal .thumb { -fx-background-color:" + border + "; -fx-background-radius:3; }\n");
        sb.append(".scroll-bar .track { -fx-background-color:transparent; -fx-border-color:transparent; }\n");
        sb.append(".scroll-bar .increment-button, .scroll-bar .decrement-button { -fx-background-color:transparent; -fx-background-radius:0; }\n");
        return sb.toString();
    }

        /** Badge الحالة */
    public static String statusBadgeStyle(String bg, String text) {
        return "-fx-background-color:" + bg + ";"
             + "-fx-text-fill:" + text + ";"
             + "-fx-font-size:11px;-fx-font-weight:bold;"
             + "-fx-padding:3 10;-fx-background-radius:20;";
    }

    /**
     * تطبيق CSS كامل على الـ Scene (جداول + خط Tajawal + ألوان الثيم).
     * استدعِها مرة واحدة بعد إنشاء الـ Scene.
     */
    public static void applyCSS(javafx.scene.Scene scene) {
        if (scene == null) return;
        try {
            java.io.File tmp = java.io.File.createTempFile("market_theme_", ".css");
            tmp.deleteOnExit();
            try (java.io.PrintWriter pw = new java.io.PrintWriter(tmp, "UTF-8")) {
                pw.print(fullTableCSS());
            }
            scene.getStylesheets().setAll(tmp.toURI().toString());
            scene.getRoot().setStyle(rootStyle());
            // تحديث لون خلفية الـ Scene لإزالة الإطار الأبيض
            scene.setFill(javafx.scene.paint.Color.web(BG()));
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    /**
     * تحديث CSS بدون إعادة تحميل الصفحة (للـ Dark Mode toggle).
     * استدعِها بعد ThemeManager.toggle().
     */
    public static void refreshCSS(javafx.scene.Scene scene) {
        applyCSS(scene);
        // تحديث لون خلفية الـ Scene لإزالة الإطار الأبيض
        scene.setFill(javafx.scene.paint.Color.web(BG()));
    }
}
