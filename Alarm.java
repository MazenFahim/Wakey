import java.io.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

public class Alarm {

    public static Map<LocalTime, String> Alarms = new TreeMap<>();

    private static Thread alarmThread;
    private static DingDing ding;

    // Selected sound file
    private static java.io.File selectedSoundFile = null;

    // Persistence file (saved in working directory)
    private static final String SAVE_FILE = "alarms.properties";

    public static java.io.File getSelectedSoundFile() {
        return selectedSoundFile;
    }

    public static void setSelectedSoundFile(java.io.File file) {
        selectedSoundFile = file;
        saveData();
    }

    // Startup
    public static void runAlarm() {
        loadData();
        ding = new DingDing();
        alarmThread = new Thread(ding);
        alarmThread.setDaemon(true);
        alarmThread.start();
    }

    /** Save all alarms + selected sound path to alarms.properties */
    public static void saveData() {
        Properties props = new Properties();

        if (selectedSoundFile != null) {
            props.setProperty("soundFile", selectedSoundFile.getAbsolutePath());
        }

        int i = 1;
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");
        for (Map.Entry<LocalTime, String> entry : Alarms.entrySet()) {
            props.setProperty("alarm." + i, entry.getKey().format(fmt) + "|" + entry.getValue());
            i++;
        }
        props.setProperty("alarm.count", String.valueOf(Alarms.size()));

        try (OutputStream out = new FileOutputStream(SAVE_FILE)) {
            props.store(out, "MyAlarmy save data");
        } catch (IOException e) {
            System.out.println("Could not save alarms: " + e.getMessage());
        }
    }

    /** Load alarms + sound path from alarms.properties (silent if missing) */
    public static void loadData() {
        java.io.File file = new java.io.File(SAVE_FILE);
        if (!file.exists()) return;

        Properties props = new Properties();
        try (InputStream in = new FileInputStream(file)) {
            props.load(in);
        } catch (IOException e) {
            System.out.println("Could not load alarms: " + e.getMessage());
            return;
        }

        // Restore sound file
        String soundPath = props.getProperty("soundFile");
        if (soundPath != null && !soundPath.isBlank()) {
            java.io.File sf = new java.io.File(soundPath);
            if (sf.exists()) selectedSoundFile = sf;
        }

        // Restore alarms
        int count = 0;
        try { count = Integer.parseInt(props.getProperty("alarm.count", "0")); }
        catch (NumberFormatException ignored) {}

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");
        for (int i = 1; i <= count; i++) {
            String val = props.getProperty("alarm." + i);
            if (val == null) continue;
            String[] parts = val.split("\\|");
            if (parts.length != 2) continue;
            try {
                LocalTime t = LocalTime.parse(parts[0], fmt);
                Alarms.put(t, parts[1]);
            } catch (Exception ignored) {}
        }
    }

    public static void sleeper(int sleeping) {
        try {
            Thread.sleep(sleeping);
        } catch (InterruptedException e) {
            System.out.println("System was interrupted");
        }
    }

    public static boolean addAlarm(String input) {
        DateTimeFormatter[] formatters = {
                // ── 12-hour with colon  e.g. 7:30 AM / 7:30 am / 7:30 a.m. ──
                DateTimeFormatter.ofPattern("h:mm a"),
                DateTimeFormatter.ofPattern("h:mm"), // 7:30  (assumed AM for <12, PM for ≥12 via H:mm below)
                DateTimeFormatter.ofPattern("hh:mm a"), // 07:30 AM

                // ── 12-hour with period  e.g. 7.30AM ─────────────────────────
                DateTimeFormatter.ofPattern("h.mm a"),
                DateTimeFormatter.ofPattern("h.mma"),
                DateTimeFormatter.ofPattern("h.mm"),

                // ── 12-hour with space  e.g. 7 30 AM ─────────────────────────
                DateTimeFormatter.ofPattern("h mm a"),
                DateTimeFormatter.ofPattern("h mm"),

                // ── 12-hour hour-only  e.g. 7AM / 7 AM / 7am ─────────────────
                DateTimeFormatter.ofPattern("h a"),
                DateTimeFormatter.ofPattern("ha"),
                DateTimeFormatter.ofPattern("hha"),            // 07AM
                DateTimeFormatter.ofPattern("hh a"),           // 07 AM

                // ── 12-hour with seconds  e.g. 7:30:00 AM ────────────────────
                DateTimeFormatter.ofPattern("h:mm:ss a"),

                // ── 24-hour with colon  e.g. 14:30 / 07:30 ──────────────────
                DateTimeFormatter.ofPattern("H:mm"),
                DateTimeFormatter.ofPattern("HH:mm"),          // 07:30
                DateTimeFormatter.ofPattern("H:mm:ss"),        // 14:30:00

                // ── 24-hour with period  e.g. 14.30 ──────────────────────────
                DateTimeFormatter.ofPattern("H.mm"),
                DateTimeFormatter.ofPattern("HH.mm"),

                // ── 24-hour with space  e.g. 14 30 ───────────────────────────
                DateTimeFormatter.ofPattern("H mm"),
                DateTimeFormatter.ofPattern("HH mm"),

                // ── 24-hour hour-only  e.g. 14 / 7 ──────────────────────────
                DateTimeFormatter.ofPattern("H"),
                DateTimeFormatter.ofPattern("HH"),

                // ── Compact no-separator  e.g. 730AM → normalised by pre-processing above ──
                DateTimeFormatter.ofPattern("HHmm"),           // 1430
                DateTimeFormatter.ofPattern("Hmm"),            // 730 (24h)
        };
        // ── Pre-process: normalise the raw string ─────────────────────────────
        // Collapse multiple spaces, strip dots from a.m./p.m., trim
        String cleaned = input.trim()
                .toUpperCase()
                .replaceAll("A\\.M\\.?", "AM")
                .replaceAll("P\\.M\\.?", "PM")
                .replaceAll("\\s+", " ");

        // Expand compact digits-then-meridiem with no colon: 730AM → 7:30 AM
        // Matches: 1-4 digits immediately followed by AM or PM
        cleaned = cleaned.replaceAll("^(\\d{1,2})(\\d{2})(AM|PM)$", "$1:$2 $3");
        // Compact 24-h four digits with no separator: 1430 → 14:30
        cleaned = cleaned.replaceAll("^(\\d{2})(\\d{2})$", "$1:$2");

        LocalTime time = null;
        String input2 = cleaned; // effectively final for the loop
        for (DateTimeFormatter formatter : formatters) {
            try {
                time = LocalTime.parse(input2, formatter);
                break;
            } catch (Exception ignored) {}
        }
        if (time != null) {
            Alarms.put(time, "on");
            saveData();
            return true;
        }
        return false;
    }

    public static void deleteAlarm(LocalTime time) {
        Alarms.remove(time);
        saveData();
    }

    public static void toggleAlarm(LocalTime time) {
        if (Alarms.containsKey(time)) {
            String current = Alarms.get(time);
            Alarms.put(time, current.equals("on") ? "off" : "on");
            saveData();
        }
    }

    public static void toggleAll(boolean enable) {
        for (LocalTime key : Alarms.keySet()) {
            Alarms.put(key, enable ? "on" : "off");
        }
        saveData();
    }

    public static LocalTime getElement(int target) {
        int counter = 1;
        for (Map.Entry<LocalTime, String> alarm : Alarms.entrySet()) {
            if (counter == target) return alarm.getKey();
            counter++;
        }
        return null;
    }

    public static boolean stopAlarm() {
        boolean stopped = false;
        if (ding != null) {
            stopped = ding.stopClip();
        }
        if (alarmThread != null) {
            alarmThread.interrupt();
        }
        ding = new DingDing();
        alarmThread = new Thread(ding);
        alarmThread.setDaemon(true);
        alarmThread.start();
        return stopped;
    }

    public static void Exit() {
        saveData();
        sleeper(200);
        System.exit(0);
    }
}
