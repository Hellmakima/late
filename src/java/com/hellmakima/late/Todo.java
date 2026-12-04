package com.hellmakima.late;

import java.time.LocalDate;

/** A plain one-off todo. */
public final class Todo {

    final long created_at;
    String text;
    boolean done;
    LocalDate planned_date;

    public Todo(String text, long created_at) {
        this.text = text;
        this.created_at = created_at;
        this.done = false;
    }
}
