package com.market.app;

import javafx.stage.Stage;

/**
 * المتحكم المركزي في التنقل بين الصفحات
 * كل تغيير للصفحة يمر من هنا
 */
public class Navigator {

    private static Stage primaryStage;

    public static void init(Stage stage) {
        primaryStage = stage;
    }

    public static Stage getStage() {
        return primaryStage;
    }
}
