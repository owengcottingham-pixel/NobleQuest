package Engine;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

/*
 * Plays a single looping music track out of the Resources folder.
 *
 * The project has no audio code and no third party libraries, so this is plain
 * javax.sound.sampled. That decodes WAV, AIFF and AU but NOT mp3 -- the mp3
 * files already sitting in Resources cannot be played without adding a decoder
 * jar, which the engine's no-libraries rule rules out. Anything meant to be
 * played through here has to be converted to WAV first.
 *
 * Only one track plays at a time: asking for the one already running is
 * ignored, and asking for a different one stops the first. Every failure path
 * is swallowed on purpose. A machine with no sound card, a missing file or a
 * mixer that is already busy should cost you the music, never the game.
 *
 * On top of that one track sit two layers, so the level music and the boss
 * music do not fight over the speaker:
 *
 *   playLevelTheme  the background music for ordinary play. It is remembered
 *                   rather than merely started, and it survives walking from
 *                   one level into the next without restarting.
 *   playOverride    a boss theme. It takes the speaker for as long as the
 *                   fight lasts, and while it holds it the level theme cannot
 *                   start -- so a level loading mid-fight does not cut the
 *                   boss music off.
 *   endOverride     the fight is over: the level theme comes back by itself.
 */
public final class MusicPlayer {

    public static final String SWORD_SWING = "SoundEffects/SwordSwingSound.wav";
    public static final String JUMP = "SoundEffects/JumpSound.wav";
    public static final String DASH = "SoundEffects/Dash.wav";
    public static final String HURT = "SoundEffects/HurtSoundEffect.wav";
    public static final String COIN = "SoundEffects/CoinCollectSound.wav";
    public static final String BOUNCE = "SoundEffects/BounceSound.wav";
    public static final String BOUNCY_PLATFORM = "SoundEffects/Bouncy.wav";
    public static final String GONG = "SoundEffects/Gong.wav";
    public static final String TARGET_HIT = "SoundEffects/TargetHitSound.wav";
    public static final String SHOP_PURCHASE = "SoundEffects/ShopPurchaseSound.wav";
    public static final String MENU_SELECT = "SoundEffects/MenuSelectSound.wav";
    public static final String LEVEL_COMPLETE = "SoundEffects/LevelCompleteSound.wav";
    public static final String MIRROR_ENTER = "SoundEffects/Mirror_World_Enter.wav";
    public static final String MIRROR_EXIT = "SoundEffects/Mirror_World_Exit.wav";
    public static final String FIREBALL = "SoundEffects/FireBallSoundEffect.wav";
    public static final String DARK_FOREST_THEME = "SoundEffects/DarkForestTheme.wav";

    private static Clip current;
    private static String currentTrack;
    private static boolean audioAvailable = true;

    // the background layer: what should be playing when nothing has taken over
    private static String levelTrack;
    private static float levelVolume;
    private static boolean overridden;

    private MusicPlayer() {
    }

    /*
     * Sets the background music for ordinary play and starts it, unless a boss
     * theme currently has the speaker -- in which case it is only remembered,
     * and comes back when that fight ends.
     *
     * Calling this every time a level loads is deliberate and cheap: handing
     * play() the track already running is a no-op, so the music runs straight
     * through a change of level instead of restarting at each one.
     */
    public static synchronized void playLevelTheme(String fileName, float volumeScale) {
        levelTrack = fileName;
        levelVolume = volumeScale;
        if (!overridden) {
            play(fileName, volumeScale);
        }
    }

    /** A boss theme, which holds the speaker until endOverride. */
    public static synchronized void playOverride(String fileName, float volumeScale) {
        overridden = true;
        play(fileName, volumeScale);
    }

    /** The fight is done: hand the speaker back to the level theme. */
    public static synchronized void endOverride() {
        overridden = false;
        if (levelTrack != null) {
            play(levelTrack, levelVolume);
        } else {
            stop();
        }
    }

    /*
     * Quiet for a level that wants none. The background layer is forgotten, so
     * nothing creeps back in, but a boss theme holding the speaker is left
     * alone -- silence is the level's wish, not a reason to cut a fight short.
     */
    public static synchronized void silenceLevelTheme() {
        levelTrack = null;
        if (!overridden) {
            stop();
        }
    }

    /** Drops the background layer too, for leaving play altogether. */
    public static synchronized void stopAll() {
        levelTrack = null;
        overridden = false;
        stop();
    }

    /** Starts a track, looping forever. Harmless to call repeatedly. */
    public static synchronized void play(String fileName, float volumeScale) {
        if (!audioAvailable) {
            return;
        }
        if (fileName.equals(currentTrack) && current != null && current.isRunning()) {
            return;
        }
        stop();

        File file = new File(Config.RESOURCES_PATH + fileName);
        if (!file.exists()) {
            System.out.println("No music file at " + file.getPath() + ", carrying on without it.");
            return;
        }

        InputStream stream = null;
        AudioInputStream audio = null;
        try {
            // wrapped in a BufferedInputStream because AudioSystem needs a
            // stream it can mark and reset while it works out the format
            stream = new BufferedInputStream(new FileInputStream(file));
            audio = AudioSystem.getAudioInputStream(stream);

            // Some mixers refuse anything but their own preferred layout. If
            // the file's own format is not supported, hand it through a
            // converted stream rather than giving up on the track.
            AudioFormat format = audio.getFormat();
            if (!AudioSystem.isLineSupported(new DataLine.Info(Clip.class, format))) {
                AudioFormat fallback = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    format.getSampleRate(), 16, format.getChannels(),
                    format.getChannels() * 2, format.getSampleRate(), false);
                if (AudioSystem.isConversionSupported(fallback, format)) {
                    audio = AudioSystem.getAudioInputStream(fallback, audio);
                }
            }

            Clip clip = AudioSystem.getClip();
            clip.open(audio);
            setVolume(clip, volumeScale);
            clip.setFramePosition(0);
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            clip.start();
            current = clip;
            currentTrack = fileName;
        } catch (Throwable problem) {
            // Throwable rather than Exception: a headless machine or one with
            // no mixer throws Errors out of here, and losing the music is not
            // a reason to take the level down
            audioAvailable = !(problem instanceof javax.sound.sampled.LineUnavailableException)
                && !(problem instanceof IllegalArgumentException);
            System.out.println("Could not play " + fileName + ": " + problem);
            closeQuietly(audio, stream);
        }
    }

    /**
     * Plays a short, non-looping sound without replacing the current music.
     */
    public static void playOnce(String fileName, float volumeScale) {
        if (!audioAvailable) {
            return;
        }

        File file = new File(Config.RESOURCES_PATH + fileName);
        if (!file.exists()) {
            System.out.println("No sound file at " + file.getPath() + ", carrying on without it.");
            return;
        }

        InputStream stream = null;
        AudioInputStream audio = null;
        try {
            stream = new BufferedInputStream(new FileInputStream(file));
            audio = AudioSystem.getAudioInputStream(stream);

            AudioFormat format = audio.getFormat();
            if (!AudioSystem.isLineSupported(new DataLine.Info(Clip.class, format))) {
                AudioFormat fallback = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    format.getSampleRate(), 16, format.getChannels(),
                    format.getChannels() * 2, format.getSampleRate(), false);
                if (AudioSystem.isConversionSupported(fallback, format)) {
                    audio = AudioSystem.getAudioInputStream(fallback, audio);
                }
            }

            Clip clip = AudioSystem.getClip();
            clip.open(audio);
            setVolume(clip, volumeScale);
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP
                        || event.getType() == LineEvent.Type.CLOSE) {
                    Clip finished = (Clip) event.getSource();
                    try {
                        finished.close();
                    } catch (Throwable ignored) {
                    }
                }
            });
            clip.setFramePosition(0);
            clip.start();
            closeQuietly(audio, stream);
        } catch (Throwable problem) {
            closeQuietly(audio, stream);
            System.out.println("Could not play " + fileName + ": " + problem);
        }
    }

    public static synchronized void stop() {
        if (current != null) {
            try {
                current.stop();
                current.flush();
                current.close();
            } catch (Throwable ignored) {
            }
            current = null;
        }
        currentTrack = null;
    }

    public static synchronized boolean isPlaying() {
        return current != null && current.isRunning();
    }

    private static void setVolume(Clip clip, float scale) {
        if (!clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            return;
        }
        FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
        float clamped = Math.max(0.0001f, Math.min(1f, scale));
        // gain is in decibels, so a linear scale has to be converted
        float decibels = (float) (Math.log10(clamped) * 20.0);
        gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), decibels)));
    }

    private static void closeQuietly(AudioInputStream audio, InputStream stream) {
        try {
            if (audio != null) {
                audio.close();
            }
        } catch (Throwable ignored) {
        }
        try {
            if (stream != null) {
                stream.close();
            }
        } catch (Throwable ignored) {
        }
    }
}
