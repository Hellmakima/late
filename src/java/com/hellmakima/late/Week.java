package com.hellmakima.late;

/** Position of a weekday inside a month. `last` is -1 so it never shifts forward. */
public enum Week {
    first(1),
    second(2),
    third(3),
    fourth(4),
    last(-1);

    final int value;

    Week(int value) {
        this.value = value;
    }
}
