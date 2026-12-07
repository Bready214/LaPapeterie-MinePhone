package com.minephone.client;

import java.util.ArrayList;
import java.util.List;

/** Petites tâches différées de quelques ticks (côté client). */
public final class Scheduler {
    private record Task(int at, Runnable r) {}

    private static final List<Task> TASKS = new ArrayList<>();
    private static int now;

    public static void later(int ticks, Runnable r) {
        if (ticks <= 0) r.run();
        else TASKS.add(new Task(now + ticks, r));
    }

    static void tick() {
        now++;
        List<Task> due = new ArrayList<>();
        TASKS.removeIf(t -> {
            if (t.at() <= now) {
                due.add(t);
                return true;
            }
            return false;
        });
        due.forEach(t -> t.r().run());
    }

    private Scheduler() {}
}
