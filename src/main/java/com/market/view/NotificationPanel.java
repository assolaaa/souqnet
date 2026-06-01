package com.market.view;

import com.market.util.IkonHelper;
import com.market.util.NotificationManager;
import com.market.util.ThemeManager;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.*;
import org.kordamp.ikonli.javafx.FontIcon;

public class NotificationPanel {

    public static void show(Stage owner, javafx.scene.Node anchor, Label badge) {
        Stage popup = new Stage();
        popup.initOwner(owner);
        popup.initStyle(StageStyle.TRANSPARENT);
        popup.initModality(Modality.NONE);

        StackPane overlay = new StackPane();
        overlay.setStyle("-fx-background-color:rgba(0,0,0,0.35);");
        overlay.setOnMouseClicked(e -> { if (e.getTarget() == overlay) popup.close(); });

        VBox card = new VBox(0);
        card.setPrefWidth(540); card.setMinWidth(540); card.setMaxWidth(540);
        card.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";"
                    + "-fx-background-radius:14;"
                    + "-fx-border-color:" + ThemeManager.BORDER() + ";"
                    + "-fx-border-radius:14;-fx-border-width:1;"
                    + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.32),22,0,0,7);");

        // ── رأس ──
        HBox header = new HBox(10);
        header.setPadding(new Insets(13, 16, 13, 16));
        header.setAlignment(Pos.CENTER_LEFT);
        header.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;"
                      + "-fx-background-color:" + ThemeManager.BG3() + ";"
                      + "-fx-background-radius:14 14 0 0;");
        header.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        FontIcon bellIcon = IkonHelper.bell(16, ThemeManager.TEXT1());
        Label titleText = new Label("  الإشعارات");
        titleText.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + ThemeManager.TEXT1() + ";");
        HBox titleBox = new HBox(4, bellIcon, titleText);
        titleBox.setAlignment(Pos.CENTER_RIGHT);

        String currentUser0 = com.market.util.Session.get() != null ? com.market.util.Session.get().username : "";
        long unread = NotificationManager.unreadCountForUser(currentUser0);
        Label countBadge = new Label(String.valueOf(unread));
        countBadge.setStyle("-fx-background-color:#ff4444;-fx-text-fill:white;-fx-font-size:11px;"
                          + "-fx-font-weight:bold;-fx-padding:1 6;-fx-background-radius:9;");
        countBadge.setVisible(unread > 0);

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);

        Button closeBtn = new Button("✕");
        closeBtn.setStyle("-fx-background-color:transparent;-fx-text-fill:" + ThemeManager.TEXT2()
                        + ";-fx-font-size:13px;-fx-cursor:hand;-fx-padding:2 6;");
        closeBtn.setOnAction(e -> popup.close());
        header.getChildren().addAll(titleBox, countBadge, sp, closeBtn);

        // ── قائمة الإشعارات مرتبة تنازلياً ──
        VBox list = new VBox(0);
        list.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        String currentUser = currentUser0;
        String currentRole = com.market.util.Session.get() != null ? com.market.util.Session.get().role : "";

        java.util.List<NotificationManager.Notification> allNotifs =
            new java.util.ArrayList<>(NotificationManager.getForUser(currentUser));
        allNotifs.sort((a, b) -> {
            try {
                String da = (a.date != null ? a.date : "01/01/2000") + " " + (a.time != null ? a.time : "00:00");
                String db = (b.date != null ? b.date : "01/01/2000") + " " + (b.time != null ? b.time : "00:00");
                java.time.LocalDateTime ta = java.time.LocalDateTime.parse(da,
                    java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
                java.time.LocalDateTime tb = java.time.LocalDateTime.parse(db,
                    java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
                return tb.compareTo(ta);
            } catch (Exception ex) { return 0; }
        });

        if (allNotifs.isEmpty()) {
            VBox empty = new VBox(10);
            empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(34));
            FontIcon emptyBell = IkonHelper.bell(30, ThemeManager.TEXT2());
            emptyBell.setOpacity(0.25);
            Label emptyTxt = new Label("لا توجد إشعارات");
            emptyTxt.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:13px;");
            empty.getChildren().addAll(emptyBell, emptyTxt);
            list.getChildren().add(empty);
        } else {
            for (NotificationManager.Notification n : allNotifs) {
                HBox row = new HBox(11);
                row.setPadding(new Insets(11, 15, 11, 15));
                row.setAlignment(Pos.CENTER_RIGHT);
                row.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;"
                           + (!n.read ? "-fx-background-color:" + ThemeManager.BG3() + ";" : ""));

                String color = n.type.equals("success") ? "#00e5a0"
                             : n.type.equals("warning")  ? "#fb923c" : "#4d9fff";
                FontIcon statusIcon;
                if      (n.type.equals("success")) statusIcon = IkonHelper.success(14, color);
                else if (n.type.equals("warning"))  statusIcon = IkonHelper.warning(14, color);
                else                                statusIcon = IkonHelper.info(14, color);

                StackPane iconBox = new StackPane();
                Rectangle ir = new Rectangle(32, 32);
                ir.setArcWidth(8); ir.setArcHeight(8);
                ir.setFill(Color.web(color + "22"));
                iconBox.getChildren().addAll(ir, statusIcon);

                VBox info = new VBox(3); HBox.setHgrow(info, Priority.ALWAYS);
                Label ntitle = new Label(n.title);
                ntitle.setStyle("-fx-text-fill:" + ThemeManager.TEXT1() + ";-fx-font-size:13px;-fx-font-weight:bold;");
                Label nmsg = new Label(n.message);
                nmsg.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
                nmsg.setWrapText(true);

                FontIcon clockIcon = IkonHelper.time(10, ThemeManager.TEXT2());
                String timeStr = n.date != null ? n.date + "  " + n.time : n.time;
                Label ntime = new Label(" " + timeStr);
                ntime.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:11px;-fx-opacity:0.75;");
                HBox timeRow = new HBox(3, clockIcon, ntime);
                timeRow.setAlignment(Pos.CENTER_RIGHT);

                info.getChildren().addAll(ntitle, nmsg, timeRow);

                if (!n.read) {
                    javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(4);
                    dot.setFill(Color.web(color));
                    row.getChildren().addAll(iconBox, info, dot);
                } else {
                    row.getChildren().addAll(iconBox, info);
                }

                String targetPage = n.targetPage;
                if (targetPage != null || (n.title != null && n.title.contains("انضمام"))) {
                    String navTarget = targetPage != null ? targetPage :
                        ("manager".equals(currentRole) ? "join_requests" : null);
                    if (navTarget != null) {
                        row.setCursor(javafx.scene.Cursor.HAND);
                        final String finalTarget = navTarget;
                        row.setOnMouseClicked(ev -> { n.read = true; popup.close(); navigateTo(finalTarget, currentRole); });
                        row.setOnMouseEntered(ev ->
                            row.setStyle(row.getStyle() + "-fx-background-color:" + ThemeManager.BG3() + ";"));
                        row.setOnMouseExited(ev -> row.setStyle(
                            "-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:0 0 1 0;" +
                            (!n.read ? "-fx-background-color:" + ThemeManager.BG3() + ";" : "")));
                    }
                }
                list.getChildren().add(row);
            }
        }

        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setMaxHeight(340);
        scroll.setMinHeight(80);
        scroll.setStyle("-fx-background-color:transparent;-fx-background:transparent;");

        // ── أسفل ──
        HBox footer = new HBox(10);
        footer.setPadding(new Insets(10, 14, 10, 14));
        footer.setAlignment(Pos.CENTER);
        footer.setStyle("-fx-border-color:" + ThemeManager.BORDER() + ";-fx-border-width:1 0 0 0;"
                      + "-fx-background-color:" + ThemeManager.BG3() + ";"
                      + "-fx-background-radius:0 0 14 14;");

        FontIcon trashIcon = IkonHelper.trash(12, ThemeManager.TEXT2());
        Label clearLbl = new Label("  حذف الكل");
        clearLbl.setStyle("-fx-text-fill:" + ThemeManager.TEXT2() + ";-fx-font-size:12px;");
        HBox clearContent = new HBox(5, trashIcon, clearLbl);
        clearContent.setAlignment(Pos.CENTER);
        Button clearAll = new Button();
        clearAll.setGraphic(clearContent);
        clearAll.setPrefWidth(200); clearAll.setPrefHeight(33);
        clearAll.setStyle("-fx-background-color:" + ThemeManager.BG2() + ";-fx-background-radius:8;"
                        + "-fx-cursor:hand;-fx-border-color:" + ThemeManager.BORDER()
                        + ";-fx-border-radius:8;-fx-border-width:1;");

        FontIcon readIcon = IkonHelper.readAll(12, "#00e5a0");
        Label readLbl = new Label("  قراءة الكل");
        readLbl.setStyle("-fx-text-fill:#00e5a0;-fx-font-size:12px;-fx-font-weight:bold;");
        HBox readContent = new HBox(5, readIcon, readLbl);
        readContent.setAlignment(Pos.CENTER);
        Button readAll = new Button();
        readAll.setGraphic(readContent);
        readAll.setPrefWidth(200); readAll.setPrefHeight(33);
        readAll.setStyle("-fx-background-color:#00e5a018;-fx-background-radius:8;-fx-cursor:hand;"
                       + "-fx-border-color:#00e5a040;-fx-border-radius:8;-fx-border-width:1;");

        clearAll.setOnAction(e -> { NotificationManager.getForUser(currentUser).clear(); badge.setVisible(false); popup.close(); });
        readAll.setOnAction(e  -> { NotificationManager.markAllReadForUser(currentUser); badge.setVisible(false); countBadge.setVisible(false); popup.close(); });
        footer.getChildren().addAll(clearAll, readAll);

        card.getChildren().addAll(header, scroll, footer);
        overlay.getChildren().add(card);
        overlay.setAlignment(Pos.CENTER);

        Scene scene = new Scene(overlay, Color.TRANSPARENT);
        popup.setScene(scene);
        popup.setX(owner.getX());
        popup.setY(owner.getY());
        popup.setWidth(owner.getWidth());
        popup.setHeight(owner.getHeight());
        popup.show();

        NotificationManager.markAllReadForUser(currentUser);
        badge.setVisible(false);
    }

    private static void navigateTo(String target, String role) {
        switch (target) {
            case "join_requests" -> { if ("manager".equals(role)) ManagerView.navigateToJoinRequests(); }
            default -> {}
        }
    }
}
