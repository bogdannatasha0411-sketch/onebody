package dev.onebody;

/** Что можно раздавать игрокам. mask - биты кнопок этой группы. */
public enum Control {
    LOOK("look", "обзор мышью", 0),
    CLICK("click", "клики и колесо", 7 << 19),
    WALK("walk", "ходьба WASD", 0xF),
    JUMP("jump", "прыжок, шифт, бег", 7 << 4),
    KEYS("keys", "E, Q, F, Tab, 1-9", (0xFFF << 7) | (1 << 22));

    public final String id, title;
    public final int mask;

    Control(String id, String title, int mask) {
        this.id = id;
        this.title = title;
        this.mask = mask;
    }

    public int bit() { return 1 << ordinal(); }

    public static int maskOf(int groups) {
        int mask = 0;
        for (Control c : values()) if ((groups & c.bit()) != 0) mask |= c.mask;
        return mask;
    }
}
