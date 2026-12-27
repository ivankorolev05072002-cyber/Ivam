package com.craftphone.client;

import com.craftphone.Net;
import com.craftphone.VoiceNet;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/** Видео: кадры JPEG и звук ADPCM одним массивом байтов. */
class VideoCodec {
    private static final int MAX_FRAMES = 240;

    /** Кадры уже в пикселях NativeImage (ABGR). */
    record Clip(List<int[]> frames, byte[] sound) {}

    /** Берёт лучшее качество JPEG, при котором видео ещё влезает в лимит. */
    static byte[] pack(List<byte[]> frames, byte[] sound) {
        for (float quality : new float[]{0.92f, 0.8f, 0.65f, 0.45f, 0.25f}) {
            byte[] data = encode(frames, sound, quality);
            if (data.length <= Net.MAX_VIDEO) return data;
        }
        // не влезло даже так: отрезаем конец
        return pack(frames.subList(0, frames.size() * 3 / 4),
                Arrays.copyOf(sound, sound.length / VoiceNet.FRAME * 3 / 4 * VoiceNet.FRAME));
    }

    private static byte[] encode(List<byte[]> frames, byte[] sound, float quality) {
        try {
            ImageIO.setUseCache(false);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(frames.size());
            for (byte[] rgb565 : frames) {
                BufferedImage image = new BufferedImage(Net.VIDEO_W, Net.VIDEO_H, BufferedImage.TYPE_INT_RGB);
                for (int i = 0; i < Net.VIDEO_W * Net.VIDEO_H; i++) {
                    int v = (rgb565[i * 2] & 255) << 8 | (rgb565[i * 2 + 1] & 255);
                    int r = v >> 11 & 31, g = v >> 5 & 63, b = v & 31;
                    image.setRGB(i % Net.VIDEO_W, i / Net.VIDEO_W,
                            (r << 3 | r >> 2) << 16 | (g << 2 | g >> 4) << 8 | (b << 3 | b >> 2));
                }
                ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
                ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
                try (ImageOutputStream stream = new MemoryCacheImageOutputStream(jpeg)) {
                    ImageWriteParam param = writer.getDefaultWriteParam();
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(quality);
                    writer.setOutput(stream);
                    writer.write(null, new IIOImage(image, null, null), param);
                } finally {
                    writer.dispose();
                }
                out.writeInt(jpeg.size());
                jpeg.writeTo(out);
            }
            out.writeInt(sound.length);
            out.write(sound);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** null, если данные испорчены. Размеры проверяются: сервер содержимое не разбирает. */
    static Clip unpack(byte[] data) {
        try {
            ImageIO.setUseCache(false);
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            int count = in.readInt();
            if (count < 1 || count > MAX_FRAMES) return null;
            List<int[]> frames = new ArrayList<>();
            for (int n = 0; n < count; n++) {
                int length = in.readInt();
                if (length < 1 || length > in.available()) return null;
                byte[] jpeg = new byte[length];
                in.readFully(jpeg);
                frames.add(decode(jpeg));
            }
            int length = in.readInt();
            if (length < 0 || length > in.available() || length > VoiceNet.FRAME * 800) return null;
            byte[] sound = new byte[length];
            in.readFully(sound);
            return new Clip(frames, sound);
        } catch (Exception e) {
            return null;
        }
    }

    private static int[] decode(byte[] jpeg) throws IOException {
        try (ImageInputStream stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(jpeg))) {
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("jpg");
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream);
                if (reader.getWidth(0) != Net.VIDEO_W || reader.getHeight(0) != Net.VIDEO_H) throw new IOException("size");
                BufferedImage image = reader.read(0);
                int[] pixels = new int[Net.VIDEO_W * Net.VIDEO_H];
                for (int i = 0; i < pixels.length; i++) {
                    int c = image.getRGB(i % Net.VIDEO_W, i / Net.VIDEO_W);
                    pixels[i] = 0xFF000000 | (c & 255) << 16 | (c & 0xFF00) | (c >> 16 & 255);
                }
                return pixels;
            } finally {
                reader.dispose();
            }
        }
    }
}
