package com.market.view;

import com.market.util.Session;
import com.market.util.ThemeManager;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.*;

public class UserInfoPanel {

    public static void show(Stage owner, javafx.scene.Node anchor, String accent) {
        Stage popup = new Stage();
        popup.initOwner(owner);
        popup.initStyle(StageStyle.TRANSPARENT);
        popup.initModality(Modality.NONE);

        StackPane overlay = new StackPane();
        overlay.setStyle("-fx-background-color:rgba(0,0,0,0.3);");
        overlay.setOnMouseClicked(e -> { if (e.getTarget() == overlay) popup.close(); });

        VBox card = new VBox(0);
        card.setMaxWidth(380); card.setMinWidth(380);
        // ارتفاع ثابت — يمنع المساحة الفارغة
        card.setMaxHeight(Region.USE_PREF_SIZE);
        card.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";"
                    + "-fx-background-radius:14;"
                    + "-fx-border-color:" + ThemeManager.BORDER() + ";"
                    + "-fx-border-radius:14;-fx-border-width:1;"
                    + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.28),18,0,0,5);");
        card.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        // ── رأس: اسم + دور فقط (بدون أيقونة) ──
        VBox cardHeader = new VBox(7);
        cardHeader.setPadding(new Insets(16, 22, 14, 22));
        cardHeader.setAlignment(Pos.CENTER);
        cardHeader.setStyle("-fx-background-color:" + accent + "13;"
                          + "-fx-background-radius:14 14 0 0;"
                          + "-fx-border-color:" + ThemeManager.BORDER()
                          + ";-fx-border-width:0 0 1 0;");

        String name = Session.getName();
        Label nameLbl = new Label(name);
        nameLbl.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:"
                        + ThemeManager.TEXT1() + ";");

        String roleText = switch (Session.get().role) {
            case "manager"    -> "👨‍💼  مدير السوق";
            case "wholesaler" -> "🏪  تاجر الجملة";
            case "retailer"   -> "🛒  تاجر التجزئة";
            case "driver"     -> "🚚  ناقل البضائع";
            default -> Session.get().role;
        };
        Label roleLbl = new Label(roleText);
        roleLbl.setStyle("-fx-font-size:11px;-fx-text-fill:" + accent
                       + ";-fx-background-color:" + accent + "20;"
                       + "-fx-padding:3 10;-fx-background-radius:18;");

        cardHeader.getChildren().addAll(nameLbl, roleLbl);

        // ── تفاصيل الحساب ──
        VBox details = new VBox(0);
        String[][] info = {
            {"👤", "اسم المستخدم", Session.get().username},
            {"🏷",  "الدور",        roleText},
            {"🔐", "الحساب",       "نشط ●"},
        };
        for (String[] row : info) {
            HBox r = new HBox(10);
            r.setPadding(new Insets(10, 18, 10, 18));
            r.setAlignment(Pos.CENTER_RIGHT);
            r.setStyle("-fx-border-color:" + ThemeManager.BORDER()
                      + ";-fx-border-width:0 0 1 0;");
            Label ic = new Label(row[0]);
            ic.setStyle("-fx-font-size:14px;");
            VBox t = new VBox(2);
            Label lbl = new Label(row[1]);
            lbl.setStyle("-fx-font-size:11px;-fx-text-fill:" + ThemeManager.TEXT2() + ";");
            String valColor = row[2].contains("نشط") ? "#00e5a0" : ThemeManager.TEXT1();
            Label val = new Label(row[2]);
            val.setStyle("-fx-font-size:13px;-fx-font-weight:bold;-fx-text-fill:" + valColor + ";");
            t.getChildren().addAll(lbl, val);
            HBox.setHgrow(t, Priority.ALWAYS);
            r.getChildren().addAll(ic, t);
            details.getChildren().add(r);
        }

        // ── زر تسجيل الخروج ──
        Button logoutBtn = new Button("←  تسجيل الخروج");
        logoutBtn.setPrefWidth(Double.MAX_VALUE);
        logoutBtn.setPrefHeight(38);
        logoutBtn.setStyle("-fx-background-color:#ff6b6b20;-fx-text-fill:#ff6b6b;"
                         + "-fx-font-size:13px;-fx-font-weight:bold;"
                         + "-fx-background-radius:0 0 14 14;-fx-cursor:hand;"
                         + "-fx-border-color:#ff6b6b40;"
                         + "-fx-border-radius:0 0 14 14;-fx-border-width:1 0 0 0;");
        logoutBtn.setOnAction(e -> {
            popup.close();
            Session.clear();
            SelectionView.show();
        });

        card.getChildren().addAll(cardHeader, details, logoutBtn);
        overlay.getChildren().add(card);
        overlay.setAlignment(Pos.CENTER);

        Scene scene = new Scene(overlay, Color.TRANSPARENT);
        popup.setScene(scene);
        popup.setX(owner.getX());
        popup.setY(owner.getY());
        popup.setWidth(owner.getWidth());
        popup.setHeight(owner.getHeight());
        popup.show();
    }
}
