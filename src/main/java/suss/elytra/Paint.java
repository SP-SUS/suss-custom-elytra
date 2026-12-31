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

/** Текстура элитр 64x32: загрузка, сохранение и подмена в игре. */
public class Paint {
    private static final Identifier ID = Identifier.ofVanilla("textures/entity/equipment/wings/elytra.png");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("susselytra.png");
    private static final Path OFF = FabricLoader.getInstance().getConfigDir().resolve("susselytra.off");
    public static final int[] original = new int[64 * 32];
    public static final int[] pixels = new int[64 * 32];
    public static boolean enabled;

    public static void load(MinecraftClient client) {
        try (InputStream in = client.getResourceManager().getResourceOrThrow(ID).getInputStream()) {
            read(in, original);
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

    private static void read(InputStream in, int[] target) throws IOException {
        try (NativeImage image = NativeImage.read(in)) {
            for (int i = 0; i < target.length; i++) {
                target[i] = image.getColorArgb(i % 64 * image.getWidth() / 64, i / 64 * image.getHeight() / 32);
            }
        }
    }

    private static NativeImage image(int[] source) {
        NativeImage image = new NativeImage(64, 32, false);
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
