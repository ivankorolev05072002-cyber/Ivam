package com.craftphone.client;

import com.craftphone.Arena;
import com.craftphone.Net;

/** Клиентская сторона мультиплеера: последнее состояние комнаты и отправка действий. */
public final class ArenaClient {
    private static final Arena.State[] STATES = new Arena.State[2];

    public static void accept(Arena.State state) {
        if (state.mode() >= 0 && state.mode() < STATES.length) STATES[state.mode()] = state;
    }

    static Arena.State state(int mode) { return STATES[mode]; }

    static void join(int mode) {
        STATES[mode] = null;
        send(Arena.JOIN, mode, 0, 0);
    }

    static void leave(int mode) {
        send(Arena.LEAVE, mode, 0, 0);
        STATES[mode] = null;
    }

    static void send(int op, int mode, int value, int id) {
        Net.CHANNEL.sendToServer(new Arena.Up(op, mode, 0, 0, 0, 0, value, id));
    }

    static void position(int mode, double x, double y, double angle, int flags, int shots) {
        Net.CHANNEL.sendToServer(new Arena.Up(Arena.POS, mode, (float) x, (float) y, (float) angle, flags, shots, 0));
    }

    static Arena.Player me(Arena.State s) {
        if (s == null) return null;
        for (Arena.Player p : s.players()) if (p.id() == s.me()) return p;
        return null;
    }
}
