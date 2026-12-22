package de.linbei.macro.feature;

import de.linbei.macro.MacroModClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Sound for a rare drop: config/macro_mod/rng.ogg if the player put one there, otherwise the
 * vanilla "challenge complete" jingle (see assets/client_utilities/sounds.json).
 */
final class RngSound extends AbstractSoundInstance implements TickableSoundInstance {
    private static final Path CUSTOM = FabricLoader.getInstance().getConfigDir().resolve("macro_mod").resolve("rng.ogg");
    private static final int FADE_FROM = 9 * 20;
    private static final int FADE_TICKS = 20;

    private final boolean custom = Files.isRegularFile(CUSTOM);
    private int ticks;

    private RngSound() {
        super(Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, "rng_drop"), SoundSource.UI, SoundInstance.createUnseededRandom());
        this.relative = true;
        this.attenuation = Attenuation.NONE;
    }

    static void play() {
        Minecraft.getInstance().getSoundManager().play(new RngSound());
    }

    @Override
    public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeatInstantly) {
        if (!custom) return super.getAudioStream(loader, id, repeatInstantly);
        return CompletableFuture.supplyAsync(() -> {
            try {
                InputStream in = new BufferedInputStream(Files.newInputStream(CUSTOM));
                try {
                    return new JOrbisAudioStream(in);
                } catch (IOException | RuntimeException e) {
                    in.close();
                    throw e;
                }
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        });
    }

    @Override
    public void tick() {
        ticks++;
        volume = Math.max(0, Math.min(1, 1 - (ticks - FADE_FROM) / (float) FADE_TICKS));
    }

    @Override
    public boolean isStopped() {
        return ticks > FADE_FROM + FADE_TICKS;
    }
}
