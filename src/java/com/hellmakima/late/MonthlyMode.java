package com.hellmakima.late;

import java.time.ZonedDateTime;

/** Either a fixed date or a week-of-month. */
public final class MonthlyMode {

    public enum Kind {
        date,
        week
    }

    final Kind kind;
    final ZonedDateTime date;
    final Week week;

    private MonthlyMode(Kind kind, ZonedDateTime date, Week week) {
        this.kind = kind;
        this.date = date;
        this.week = week;
    }

    public static MonthlyMode date(ZonedDateTime value) {
        return new MonthlyMode(Kind.date, value, null);
    }

    public static MonthlyMode week(Week value) {
        return new MonthlyMode(Kind.week, null, value);
    }
}
