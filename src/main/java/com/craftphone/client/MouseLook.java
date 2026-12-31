package com.craftphone.client;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Захват мыши для игр от первого лица: курсор спрятан, движение по горизонтали поворачивает. */
final class MouseLook {
    private static final double SENSITIVITY = 0.004; // радиан на пиксель
    private boolean active;
    private double last;

    boolean active() { return active; }

    private static long window() { return Minecraft.getInstance().getWindow().getWindow(); }

    private static double cursorX() {
        double[] x = new double[1], y = new double[1];
        GLFW.glfwGetCursorPos(window(), x, y);
        return x[0];
    }

    void capture() {
        if (active) return;
        active = true;
        GLFW.glfwSetInputMode(window(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
        last = cursorX();
    }

    void release() {
        if (!active) return;
        active = false;
        GLFW.glfwSetInputMode(window(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
    }

    /** На сколько радиан повернуться с прошлого кадра. */
    double turn() {
        if (!active) return 0;
        if (!Minecraft.getInstance().isWindowActive()) { // свернули окно: отдаём курсор
            release();
            return 0;
        }
        double x = cursorX(), d = x - last;
        last = x;
        return d * SENSITIVITY;
    }
}
