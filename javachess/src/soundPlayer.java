import javax.sound.sampled.*;

public class soundPlayer {
    public static void playMoveSound(String lastSanMove) {
        new Thread(() -> {
            if (lastSanMove.endsWith("#")) {
                playTone(520, 120);
                playTone(390, 220);
            } else if (lastSanMove.endsWith("+")) {
                playTone(660, 90);
            } else if (lastSanMove.startsWith("O-O")) {
                playTone(260, 45);
                try { Thread.sleep(55); } catch (InterruptedException ignored) {}
                playTone(310, 45);
            } else if (lastSanMove.contains("x")) {
                playTone(170, 75);
            } else {
                playTone(290, 45);
            }
        }).start();
    }

    private static void playTone(double freqHz, int durationMs) {
        try {
            float sampleRate = 44100f;
            int numSamples = (int) (durationMs * sampleRate / 1000);
            byte[] buffer = new byte[numSamples];

            for (int i = 0; i < numSamples; i++) {
                double decay = Math.exp(-6.0 * i / numSamples);
                double angle = 2.0 * Math.PI * i * freqHz / sampleRate;
                buffer[i] = (byte) (Math.sin(angle) * 110 * decay);
            }

            AudioFormat format = new AudioFormat(sampleRate, 8, 1, true, false);
            try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                line.open(format);
                line.start();
                line.write(buffer, 0, buffer.length);
                line.drain();
            }
        } catch (Exception ignored) {
        }
    }
}
