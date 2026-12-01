package com.hellmakima.late;

import java.time.ZonedDateTime;

/** When a task stops repeating. */
public final class End {

    public enum Kind {
        count,
        date
    }

    final Kind kind;
    final int count;
    final ZonedDateTime date;

    private End(Kind kind, int count, ZonedDateTime date) {
        this.kind = kind;
        this.count = count;
        this.date = date;
    }

    public static End count(int value) {
        return new End(Kind.count, value, null);
    }

    public static End date(ZonedDateTime info) {
        return new End(Kind.date, 0, info);
    }
}
