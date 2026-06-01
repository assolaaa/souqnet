package com.market.viewmodel;

import java.util.ArrayList;
import java.util.List;

/**
 * ManagerNotifStore — تخزين إشعارات المدير
 * مُستخرج من ManagerView إلى طبقة ViewModel
 */
public class ManagerNotifStore {

    public static class ManagerNotif {
        public String icon, title, body, time, level, targetPage;
        public boolean read = false;

        public ManagerNotif(String icon, String title, String body, String level) {
            this.icon       = icon;
            this.title      = title;
            this.body       = body;
            this.level      = level;
            this.targetPage = null;
            this.time       = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm  dd/MM/yyyy"));
        }

        public ManagerNotif withPage(String page) {
            this.targetPage = page;
            return this;
        }
    }

    public static final List<ManagerNotif> NOTIFS = new ArrayList<>();

    public static void add(String icon, String title, String body, String level) {
        NOTIFS.add(0, new ManagerNotif(icon, title, body, level));
        if (NOTIFS.size() > 100) NOTIFS.remove(NOTIFS.size() - 1);
    }

    public static void addWithPage(String icon, String title, String body, String level, String targetPage) {
        ManagerNotif n = new ManagerNotif(icon, title, body, level);
        n.targetPage = targetPage;
        NOTIFS.add(0, n);
        if (NOTIFS.size() > 100) NOTIFS.remove(NOTIFS.size() - 1);
    }

    public static void clear() {
        NOTIFS.clear();
    }
}
