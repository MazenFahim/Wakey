import java.io.File;
import java.io.IOException;
import java.time.LocalTime;
import javax.sound.sampled.*;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class DingDing implements Runnable {

    private volatile Clip clip;
    private volatile LocalTime ringingAlarmTime = null;

    // Prevents re-triggering every second within the same minute,
    // and blocks replay if the alarm is toggled back on mid-minute.
    private final Set<LocalTime> firedThisMinute = new HashSet<>();
    private LocalTime lastMinute = null;

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            LocalTime time = LocalTime.now();
            LocalTime now = LocalTime.of(time.getHour(), time.getMinute());

            // Reset the fired-set when the minute changes
            if (!now.equals(lastMinute)) {
                firedThisMinute.clear();
                lastMinute = now;
            }

            for (Map.Entry<LocalTime, String> entry : Alarm.Alarms.entrySet()) {
                LocalTime alarmTime = entry.getKey();
                String status = entry.getValue();

                if (status.equals("on")
                        && alarmTime.equals(now)
                        && !firedThisMinute.contains(alarmTime)) {

                    firedThisMinute.add(alarmTime); // block any re-trigger this minute
                    ringingAlarmTime = alarmTime;
                    try {
                        ring();
                    } catch (UnsupportedAudioFileException | IOException | LineUnavailableException e) {
                        throw new RuntimeException(e);
                    }
                }
            }

            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void ring() throws UnsupportedAudioFileException, IOException, LineUnavailableException {
        File soundFile = Alarm.getSelectedSoundFile();
        if (soundFile == null || !soundFile.exists()) {
            System.out.println("No valid sound file selected.");
            return;
        }
        AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(soundFile);
        clip = AudioSystem.getClip();
        clip.open(audioInputStream);
        clip.start();
    }

    /**
     * Stops the clip, marks the alarm off, blocks replay this minute.
     * Idempotent — safe to call multiple times.
     */
    public boolean stopClip() {
        boolean stopped = false;

        if (clip != null) {
            if (clip.isRunning()) clip.stop();
            clip.close();
            clip = null;
            stopped = true;
        }

        if (ringingAlarmTime != null) {
            firedThisMinute.add(ringingAlarmTime);
            if (Alarm.Alarms.containsKey(ringingAlarmTime)) {
                Alarm.Alarms.put(ringingAlarmTime, "off");
                Alarm.saveData();
            }
            ringingAlarmTime = null;
            stopped = true;
        }

        return stopped;
    }

    public LocalTime getRingingAlarmTime() {
        return ringingAlarmTime;
    }
}