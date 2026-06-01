package com.market.view;

import com.market.sync.SyncService;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * SyncStatusBar — شريط حالة المزامنة
 *
 * يعرض:
 *  - 🟢 متصل / 🔴 غير متصل
 *  - حالة المزامنة: جارية / مكتملة / فشل
 *
 * الاستخدام: أضفه في أسفل أي واجهة
 *   SyncStatusBar bar = new SyncStatusBar();
 *   bar.start();
 *   // عند إغلاق الواجهة:
 *   bar.stop();
 */
public class SyncStatusBar extends HBox {

    private final Circle  dot     = new Circle(5);
    private final Label   statusLbl = new Label();
    private final Label   syncLbl   = new Label();
    private FadeTransition pulse;

    private final SyncService.SyncStatusListener syncListener;

    public SyncStatusBar() {
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(8);
        setPadding(new Insets(4, 12, 4, 12));
        setStyle("-fx-background-color: #f1f5f9; -fx-border-color: #e2e8f0; -fx-border-width: 1 0 0 0;");

        statusLbl.setStyle("-fx-font-size:12px; -fx-text-fill:#475569;");
        syncLbl.setStyle("-fx-font-size:11px; -fx-text-fill:#94a3b8;");

        getChildren().addAll(dot, statusLbl, new Label(" | "), syncLbl);

        // pulse animation للـ dot
        pulse = new FadeTransition(Duration.millis(800), dot);
        pulse.setFromValue(1.0);
        pulse.setToValue(0.3);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.setAutoReverse(true);

        syncListener = new SyncService.SyncStatusListener() {
            @Override public void onSyncStarted() {
                Platform.runLater(() -> setSyncLabel("⟳ جارٍ التزامن…", "#f59e0b"));
            }
            @Override public void onSyncCompleted(int pushed, int pulled) {
                Platform.runLater(() -> {
                    String msg = pushed > 0 || pulled > 0
                        ? "✓ تمت المزامنة (" + pushed + " رُفع، " + pulled + " نُزِّل)"
                        : "✓ محدَّث";
                    setSyncLabel(msg, "#10b981");
                });
            }
            @Override public void onSyncFailed(String reason) {
                Platform.runLater(() -> setSyncLabel("✗ فشل التزامن", "#ef4444"));
            }
        };
    }

    public void start() {
        SyncService.getInstance().addListener(syncListener);
        // فحص أولي
        updateOnlineStatus(SyncService.getInstance().isOnline());
        // فحص دوري بسيط لتحديث الـ dot
        javafx.animation.Timeline tl = new javafx.animation.Timeline(
            new javafx.animation.KeyFrame(Duration.seconds(5), e ->
                updateOnlineStatus(SyncService.getInstance().isOnline()))
        );
        tl.setCycleCount(Animation.INDEFINITE);
        tl.play();
        setUserData(tl); // نحتفظ بمرجع للإيقاف
    }

    public void stop() {
        SyncService.getInstance().removeListener(syncListener);
        Object tl = getUserData();
        if (tl instanceof javafx.animation.Timeline t) t.stop();
        pulse.stop();
    }

    private void updateOnlineStatus(boolean online) {
        if (online) {
            dot.setFill(Color.web("#10b981"));
            statusLbl.setText("متصل");
            pulse.stop();
            dot.setOpacity(1.0);
        } else {
            dot.setFill(Color.web("#ef4444"));
            statusLbl.setText("غير متصل — وضع محلي");
            pulse.play();
        }
    }

    private void setSyncLabel(String text, String color) {
        syncLbl.setText(text);
        syncLbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + color + ";");
    }
}
