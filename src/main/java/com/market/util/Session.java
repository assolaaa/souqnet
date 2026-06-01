package com.market.util;

import com.market.model.UserAccount;
import java.time.LocalDateTime;

public class Session {
    private static UserAccount current;

    public static void set(UserAccount u) {
        current = u;
        if (u != null) u.lastLogin = LocalDateTime.now();
    }

    public static UserAccount get()  { return current; }
    public static String getName()   { return current != null ? current.fullName : ""; }
    public static void clear()       { current = null; }
}
