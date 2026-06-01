package com.market.util;

import org.kordamp.ikonli.javafx.FontIcon;
import javafx.scene.paint.Color;

/**
 * مساعد الأيقونات — يحوّل كل emoji في المشروع إلى FontIcon من Ikonli (Font Awesome 5)
 *
 * الاستخدام:
 *   FontIcon icon = IkonHelper.icon("fas-home", 18, "#00e5a0");
 *   FontIcon icon = IkonHelper.icon("fas-home", 18);
 */
public class IkonHelper {

    // ─── مصنع عام ────────────────────────────────────────────
    public static FontIcon icon(String ikonCode, int size, String hexColor) {
        FontIcon fi = new FontIcon(ikonCode);
        fi.setIconSize(size);
        fi.setIconColor(Color.web(hexColor));
        return fi;
    }

    public static FontIcon icon(String ikonCode, int size) {
        FontIcon fi = new FontIcon(ikonCode);
        fi.setIconSize(size);
        return fi;
    }

    // ─── أيقونات ثابتة متكررة في المشروع ────────────────────

    // Sidebar / Navigation
    public static FontIcon dashboard(int size, String color)   { return icon("fas-chart-line",      size, color); }
    public static FontIcon products(int size, String color)    { return icon("fas-box-open",         size, color); }
    public static FontIcon orders(int size, String color)      { return icon("fas-clipboard-list",   size, color); }
    public static FontIcon invoices(int size, String color)    { return icon("fas-file-invoice",     size, color); }
    public static FontIcon shipments(int size, String color)   { return icon("fas-truck",            size, color); }
    public static FontIcon users(int size, String color)       { return icon("fas-users",            size, color); }
    public static FontIcon settings(int size, String color)    { return icon("fas-cog",              size, color); }
    public static FontIcon reports(int size, String color)     { return icon("fas-chart-bar",        size, color); }
    public static FontIcon store(int size, String color)       { return icon("fas-store",            size, color); }
    public static FontIcon shop(int size, String color)        { return icon("fas-shopping-cart",    size, color); }
    public static FontIcon inventory(int size, String color)   { return icon("fas-warehouse",        size, color); }
    public static FontIcon price(int size, String color)       { return icon("fas-tag",              size, color); }
    public static FontIcon browse(int size, String color)      { return icon("fas-th-large",         size, color); }

    // Roles
    public static FontIcon manager(int size, String color)     { return icon("fas-user-tie",         size, color); }
    public static FontIcon wholesaler(int size, String color)  { return icon("fas-store-alt",        size, color); }
    public static FontIcon retailer(int size, String color)    { return icon("fas-shopping-bag",     size, color); }
    public static FontIcon driver(int size, String color)      { return icon("fas-truck-moving",     size, color); }
    public static FontIcon user(int size, String color)        { return icon("fas-user",             size, color); }

    // Actions
    public static FontIcon logout(int size, String color)      { return icon("fas-sign-out-alt",     size, color); }
    public static FontIcon search(int size, String color)      { return icon("fas-search",           size, color); }
    public static FontIcon bell(int size, String color)        { return icon("fas-bell",             size, color); }
    public static FontIcon save(int size, String color)        { return icon("fas-save",             size, color); }
    public static FontIcon trash(int size, String color)       { return icon("fas-trash-alt",        size, color); }
    public static FontIcon close(int size, String color)       { return icon("fas-times",            size, color); }
    public static FontIcon check(int size, String color)       { return icon("fas-check",            size, color); }
    public static FontIcon back(int size, String color)        { return icon("fas-arrow-left",       size, color); }
    public static FontIcon edit(int size, String color)        { return icon("fas-pen",              size, color); }
    public static FontIcon add(int size, String color)         { return icon("fas-plus",             size, color); }
    public static FontIcon eye(int size, String color)         { return icon("fas-eye",              size, color); }
    public static FontIcon menu(int size, String color)        { return icon("fas-bars",             size, color); }
    public static FontIcon hint(int size, String color)        { return icon("fas-lightbulb",        size, color); }
    public static FontIcon time(int size, String color)        { return icon("fas-clock",            size, color); }

    // Status
    public static FontIcon success(int size, String color)     { return icon("fas-check-circle",     size, color); }
    public static FontIcon warning(int size, String color)     { return icon("fas-exclamation-triangle", size, color); }
    public static FontIcon error(int size, String color)       { return icon("fas-times-circle",     size, color); }
    public static FontIcon info(int size, String color)        { return icon("fas-info-circle",      size, color); }

    // Misc
    public static FontIcon sun(int size, String color)         { return icon("fas-sun",              size, color); }
    public static FontIcon moon(int size, String color)        { return icon("fas-moon",             size, color); }
    public static FontIcon money(int size, String color)       { return icon("fas-dollar-sign",      size, color); }
    public static FontIcon fruit(int size, String color)       { return icon("fas-apple-alt",        size, color); }
    public static FontIcon vegetable(int size, String color)   { return icon("fas-leaf",             size, color); }
    public static FontIcon box(int size, String color)         { return icon("fas-boxes",            size, color); }
    public static FontIcon readAll(int size, String color)     { return icon("fas-check-double",     size, color); }
}
