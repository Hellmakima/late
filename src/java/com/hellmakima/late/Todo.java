package com.hellmakima.late;

import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

/** A plain one-off todo. */
public final class Todo {

    int id;
    final long created_at;
    String text;
    boolean done;
    LocalDate planned_date;

    public Todo(String text, long created_at) {
        this.id = ThreadLocalRandom.current().nextInt(100000);
        this.text = text;
        this.created_at = created_at;
        this.done = false;
    }
}
