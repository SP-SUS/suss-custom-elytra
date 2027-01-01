package suss.elytra;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Текстура элитр 64x64: сверху левое крыло, снизу правое: загрузка, сохранение и подмена в игре. */
public class Paint {
    private static final Identifier ID = Identifier.ofVanilla("textures/entity/equipment/wings/elytra.png");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("susselytra.png");
    private static final Path OFF = FabricLoader.getInstance().getConfigDir().resolve("susselytra.off");
    public static final int[] original = new int[64 * 64];
    public static final int[] pixels = new int[64 * 64];
    public static boolean enabled;

    public static void load(MinecraftClient client) {
        try (InputStream in = client.getResourceManager().getResourceOrThrow(ID).getInputStream()) {
            read(in, original);
            mirrorWings(original);
            System.arraycopy(original, 0, pixels, 0, pixels.length);
            if (Files.exists(FILE)) {
                try (InputStream saved = Files.newInputStream(FILE)) {
                    read(saved, pixels);
                }
                enabled = !Files.exists(OFF);
                if (enabled) apply();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /** Читает 64x32 (или HD) и 64x64. */
    private static void read(InputStream in, int[] target) throws IOException {
        try (NativeImage image = NativeImage.read(in)) {
            int rows = image.getHeight() == image.getWidth() ? 64 : 32;
            for (int i = 0; i < 64 * rows; i++) {
                target[i] = image.getColorArgb(i % 64 * image.getWidth() / 64, i / 64 * image.getHeight() / rows);
            }
            if (rows == 32) mirrorWings(target); // старый рисунок: копируем на правое крыло
        }
    }

    public static boolean paintable(int x, int y) {
        int v = y % 32;
        return (v >= 2 && v < 22 && x >= 22 && x < 46) || (v < 2 && x >= 24 && x < 44);
    }

    /** Та же точка на другом крыле (зеркально). */
    public static int mirror(int i) {
        int x = i % 64, y = i / 64;
        int mx = y % 32 < 2 ? (x < 34 ? 57 - x : 77 - x) : (x < 36 ? 57 - x : 81 - x);
        return (y ^ 32) * 64 + mx;
    }

    private static void mirrorWings(int[] target) {
        for (int i = 0; i < 64 * 32; i++) {
            if (paintable(i % 64, i / 64)) target[mirror(i)] = target[i];
        }
    }

    private static NativeImage image(int[] source) {
        NativeImage image = new NativeImage(64, 64, false);
        for (int i = 0; i < source.length; i++) image.setColorArgb(i % 64, i / 64, source[i]);
        return image;
    }

    /** Показывает в игре свою текстуру или возвращает обычную. */
    public static void apply() {
        NativeImage image = image(enabled ? pixels : original);
        NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "suss elytra", image);
        texture.upload();
        MinecraftClient.getInstance().getTextureManager().registerTexture(ID, texture);
    }

    public static void save() {
        try (NativeImage image = image(pixels)) {
            image.writeTo(FILE);
            if (enabled) Files.deleteIfExists(OFF);
            else if (!Files.exists(OFF)) Files.createFile(OFF);
        } catch (IOException e) {
            e.printStackTrace();
        }
        apply();
    }
}
