package com.craftphone.client;

/** Плавная прокрутка: позиция мягко догоняет цель, как в ленте на телефоне. */
class Smooth {
    private float pos, target;
    private long last;

    void wheel(double delta) { target -= (float) delta * 36; }

    void drag(double dy) {
        target -= (float) dy;
        pos -= (float) dy;
    }

    void toTop() { target = 0; }

    void reset() { pos = target = 0; }

    /** Вызывается каждый кадр; max — насколько вообще можно прокрутить. */
    float update(int max) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        target = Math.max(0, Math.min(target, Math.max(0, max)));
        pos += (target - pos) * (1 - (float) Math.exp(-dt * 12));
        if (Math.abs(target - pos) < 0.2f) pos = target;
        pos = Math.max(0, Math.min(pos, Math.max(0, max)));
        return pos;
    }
}
