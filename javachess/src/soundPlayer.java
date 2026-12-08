import javax.sound.sampled.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class soundPlayer {
    private static final float SAMPLE_RATE = 44100f;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
    private static SourceDataLine sharedLine;

    private static final ExecutorService audioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Chess-Audio-Thread");
        t.setDaemon(true);
        t.setPriority(Thread.MAX_PRIORITY); //preventing audio bugs
        return t;
    });

    static {
        try {
            sharedLine = AudioSystem.getSourceDataLine(FORMAT);
            sharedLine.open(FORMAT, 4096);
            sharedLine.start();
        } catch (Exception e) {
            sharedLine = null;
        }
    }

    public static void playMoveSound(String lastSanMove) {
        if (lastSanMove == null || lastSanMove.isEmpty()) return;

        audioExecutor.submit(() -> {
            try {
                sharedLine.flush(); //clear out old sounds
                sharedLine.start(); //start new line

                if (lastSanMove.endsWith("#")) {
                    playTone(520, 120);
                    playTone(390, 220);
                } else if (lastSanMove.endsWith("+")) {
                    playTone(660, 90);
                } else if (lastSanMove.startsWith("O-O")) {
                    playTone(260, 45);
                    writeSilence(50);
                    playTone(310, 45);
                } else if (lastSanMove.contains("x")) {
                    playTone(170, 75);
                } else {
                    playTone(290, 45);
                }

                //needed to remove looping noises when undoing
                writeSilence(30); //overwrite buffer to remove sounds
                sharedLine.drain(); //let last sound play out
                sharedLine.stop(); //stop reading
            } catch (Exception ignored) {
            }
        });
    }

    private static void playTone(double freqHz, int durationMs) {
        if (sharedLine == null) return;

        int numSamples = (int) (durationMs * SAMPLE_RATE / 1000);
        int fadeSamples = Math.min((int) (0.005 * SAMPLE_RATE), numSamples / 4); //fade in/out
        byte[] buffer = new byte[numSamples * 2]; //16 bit

        for (int i = 0; i < numSamples; i++) {
            double envelope = 1.0;
            if (i < fadeSamples) {
                envelope = (double) i / fadeSamples;
            } else if (i > numSamples - fadeSamples) {
                envelope = (double) (numSamples - i) / fadeSamples;
            }

            double decay = Math.exp(-5.0 * i / numSamples);
            double angle = 2.0 * Math.PI * i * freqHz / SAMPLE_RATE;
            short sample = (short) (Math.sin(angle) * 14000 * decay * envelope);

            buffer[i * 2] = (byte) (sample & 0xFF);
            buffer[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
        }

        sharedLine.write(buffer, 0, buffer.length);
    }

    private static void writeSilence(int durationMs) {
        if (sharedLine == null) return;
        int numBytes = (int) (durationMs * SAMPLE_RATE / 1000) * 2;
        sharedLine.write(new byte[numBytes], 0, numBytes);
    }
}
