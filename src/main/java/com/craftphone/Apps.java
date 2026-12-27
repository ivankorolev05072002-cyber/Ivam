package com.craftphone;

/** Приложения, которые скачиваются из Маркета. Номер приложения = бит в списке установленных. */
public final class Apps {
    public record App(String name, String icon, int color, int size) {
        /** Игры для ноутбука живут на его диске и не занимают память телефона. */
        public boolean laptop() { return size == 0; }
    }

    // новые приложения добавляй только в конец, иначе у игроков перепутаются скачанные
    public static final App[] ALL = {
            new App("Змейка", "~", 0xFF5DAA3C, 16),
            new App("2048", "2k", 0xFFC0623A, 16),
            new App("Сапёр", "☠", 0xFF4A7A52, 16),
            new App("Тетрис", "▦", 0xFF6A55C2, 32),
            new App("Птичка", "➤", 0xFF2E8FB0, 24),
            new App("Понг", "‖", 0xFF4060A0, 16),
            new App("Пары", "♣", 0xFFA04878, 16),
            new App("Лабиринт Ада", "☠", 0xFF8B2020, 0),
            new App("Город", "▣", 0xFF3A6A8A, 0),
    };

    /** Память телефона в МБ по уровням и цена перехода на следующий уровень. */
    public static final int[] STORAGE = {64, 96, 128, 192};
    public static final int[] PRICE = {50, 100, 200};

    public static final int PHOTO_MB = 4, VIDEO_MB = 16, CUSTOM_MB = 4;

    /** Занятая память: игры, галерея (у видео номер отрицательный) и приложения игроков. */
    public static int total(int installed, java.util.Collection<Integer> gallery, int custom) {
        int sum = used(installed) + custom * CUSTOM_MB;
        for (int id : gallery) sum += id < 0 ? VIDEO_MB : PHOTO_MB;
        return sum;
    }

    public static int used(int installed) {
        int sum = 0;
        for (int i = 0; i < ALL.length; i++) if ((installed & 1 << i) != 0) sum += ALL[i].size();
        return sum;
    }
}
