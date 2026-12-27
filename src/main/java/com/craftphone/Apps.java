package com.craftphone;

/** Приложения, которые скачиваются из Маркета. Номер приложения = бит в списке установленных. */
public final class Apps {
    public record App(String name, String icon, int color, int size, int price) {
        App(String name, String icon, int color, int size) { this(name, icon, color, size, 0); }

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
            new App("Гонки", "⛟", 0xFF9A3A3A, 0),
            new App("Арканоид", "▬", 0xFF3A7A9A, 0),
            new App("Космобой", "▲", 0xFF2A2A6A, 0, 2),
            new App("Танки", "♜", 0xFF4A6A2A, 0, 3),
            new App("Прыгун", "♟", 0xFF9A5A20, 0, 4),
            // Дополнительные игры TanniaApps для ноутбука. Используют проверенные игровые экраны.
            new App("Змейка DX", "~", 0xFF5DAA3C, 0, 2),
            new App("2048 Deluxe", "2k", 0xFFC0623A, 0, 3),
            new App("Сапёр Classic", "✹", 0xFF4A7A52, 0, 2),
            new App("Тетрис DX", "▦", 0xFF6A55C2, 0, 3),
            new App("Понг Arena", "‖", 0xFF4060A0, 0, 2),
    };

    /** Память телефона в МБ по уровням и цена перехода на следующий уровень. */
    public static final int[] STORAGE = {64, 96, 128, 192};
    public static final int[] PRICE = {5, 10, 15}; // в марках (mk)

    public static final int PHOTO_MB = 4, VIDEO_MB = 16;

    /** Занятая память: игры и галерея (у видео номер отрицательный). */
    public static int total(int installed, java.util.Collection<Integer> gallery) {
        int sum = used(installed);
        for (int id : gallery) sum += id < 0 ? VIDEO_MB : PHOTO_MB;
        return sum;
    }

    public static int used(int installed) {
        int sum = 0;
        for (int i = 0; i < ALL.length; i++) if ((installed & 1 << i) != 0) sum += ALL[i].size();
        return sum;
    }
}
