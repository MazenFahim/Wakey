import javafx.animation.*;
import javafx.application.Application;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.canvas.*;
import javafx.scene.control.*;
import javafx.scene.effect.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.scene.paint.*;
import javafx.scene.shape.*;
import javafx.scene.text.*;
import javafx.stage.*;
import javafx.util.Duration;

import java.io.File;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Map;

public class MyAlarm extends Application {

    // ── Accent palette ────────────────────────────────────────────────────────
    private static final String C_BG       = "#0d0d14";
    private static final String C_SURFACE  = "#13131f";
    private static final String C_CARD     = "#1a1a2e";
    private static final String C_BORDER   = "#252540";
    private static final String C_ACCENT   = "#7c5cbf";   // violet
    private static final String C_ACCENT2  = "#c47ed4";   // lilac
    private static final String C_TEXT     = "#e8e8f0";
    private static final String C_MUTED    = "#5a5a7a";
    private static final String C_GREEN    = "#4ecca3";
    private static final String C_RED      = "#e05c7a";
    private static final String C_WARN     = "#f0a050";

    // ── State ─────────────────────────────────────────────────────────────────
    private Canvas     clockCanvas;
    private Label      digitalClock;
    private Label      calMonthLabel;
    private GridPane   calGrid;
    private ListView<String> alarmList;
    private TextField  alarmInput;
    private Label      statusLabel;
    private Label      soundLabel;
    private Stage      primaryStage;
    private YearMonth  displayedMonth = YearMonth.now();



    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        Alarm.runAlarm();

        // ── Root ──────────────────────────────────────────────────────────────
        HBox root = new HBox(0);
        root.setStyle("-fx-background-color: " + C_BG + ";");

        VBox left  = buildLeftPanel();
        VBox right = buildRightPanel();
        HBox.setHgrow(right, Priority.ALWAYS);
        root.getChildren().addAll(left, right);

        Scene scene = new Scene(root, 880, 620);
        scene.setFill(Color.web(C_BG));

        try { stage.getIcons().add(new Image(getClass().getResourceAsStream("alarm-clock-icon.png"))); }
        catch (Exception ignored) {}

        stage.setScene(scene);
        stage.setTitle("MyAlarmy");
        stage.setResizable(false);
        stage.show();

        // ── 60 fps animation loop ─────────────────────────────────────────────
        AnimationTimer loop = new AnimationTimer() {
            private long lastSecond = -1;
            @Override public void handle(long now) {
                // Derive smooth seconds purely from wall-clock nanoseconds.
                // LocalTime.now() gives whole seconds; getNano() gives the
                // sub-second remainder — both from the same instant, no lerp needed.
                LocalTime t = LocalTime.now();
                double preciseSec = t.getSecond() + t.getNano() / 1_000_000_000.0;
                drawClock(preciseSec);

                long sec = now / 1_000_000_000L;
                if (sec != lastSecond) {
                    lastSecond = sec;
                    updateDigitalClock();
                }
            }
        };
        loop.start();

        buildCalendar();
        updateSoundLabel();
        refreshList();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  LEFT PANEL
    // ══════════════════════════════════════════════════════════════════════════
    private VBox buildLeftPanel() {
        VBox panel = new VBox(18);
        panel.setAlignment(Pos.TOP_CENTER);
        panel.setPrefWidth(340);
        panel.setPadding(new Insets(28, 20, 28, 28));
        panel.setStyle("-fx-background-color: " + C_SURFACE + "; -fx-border-color: " + C_BORDER
                + "; -fx-border-width: 0 1 0 0;");

        // ── Clock card ────────────────────────────────────────────────────────
        clockCanvas = new Canvas(210, 210);
        StackPane clockWrap = new StackPane(clockCanvas);
        clockWrap.setPrefSize(220, 220);
        clockWrap.setStyle("-fx-background-color: " + C_CARD + "; -fx-background-radius: 110;");

        // Outer glow ring
        Circle glowRing = new Circle(112);
        glowRing.setFill(Color.TRANSPARENT);
        glowRing.setStroke(Color.web(C_ACCENT, 0.35));
        glowRing.setStrokeWidth(1.5);
        DropShadow ds = new DropShadow(18, Color.web(C_ACCENT, 0.5));
        glowRing.setEffect(ds);
        StackPane clockOuter = new StackPane(glowRing, clockWrap);
        clockOuter.setPrefSize(228, 228);

        // Subtle pulse on the glow ring
        ScaleTransition pulse = new ScaleTransition(Duration.seconds(3), glowRing);
        pulse.setFromX(1.0); pulse.setToX(1.03);
        pulse.setFromY(1.0); pulse.setToY(1.03);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();

        // ── Digital clock ─────────────────────────────────────────────────────
        digitalClock = new Label("00:00:00 AM");
        digitalClock.setFont(Font.font("Courier New", FontWeight.BOLD, 26));
        digitalClock.setTextFill(Color.web(C_TEXT));

        DropShadow textGlow = new DropShadow(10, Color.web(C_ACCENT, 0.6));
        digitalClock.setEffect(textGlow);

        // ── Separator ─────────────────────────────────────────────────────────
        Region sep = new Region();
        sep.setPrefHeight(1);
        sep.setMaxWidth(Double.MAX_VALUE);
        sep.setStyle("-fx-background-color: " + C_BORDER + ";");

        // ── Calendar ──────────────────────────────────────────────────────────
        HBox calHeader = new HBox(8);
        calHeader.setAlignment(Pos.CENTER);
        Button prev = arrowBtn("‹");
        Button next = arrowBtn("›");
        calMonthLabel = new Label();
        calMonthLabel.setFont(Font.font("Arial", FontWeight.BOLD, 13));
        calMonthLabel.setTextFill(Color.web(C_ACCENT2));
        calMonthLabel.setMinWidth(150);
        calMonthLabel.setAlignment(Pos.CENTER);
        prev.setOnAction(e -> { displayedMonth = displayedMonth.minusMonths(1); buildCalendar(); });
        next.setOnAction(e -> { displayedMonth = displayedMonth.plusMonths(1); buildCalendar(); });
        calHeader.getChildren().addAll(prev, calMonthLabel, next);

        calGrid = new GridPane();
        calGrid.setHgap(3);
        calGrid.setVgap(3);
        calGrid.setAlignment(Pos.CENTER);

        VBox calCard = new VBox(10, calHeader, calGrid);
        calCard.setPadding(new Insets(14));
        calCard.setStyle("-fx-background-color: " + C_CARD + "; -fx-background-radius: 12; -fx-border-color: "
                + C_BORDER + "; -fx-border-radius: 12;");

        panel.getChildren().addAll(clockOuter, digitalClock, sep, calCard);
        return panel;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  RIGHT PANEL
    // ══════════════════════════════════════════════════════════════════════════
    private VBox buildRightPanel() {
        VBox panel = new VBox(14);
        panel.setPadding(new Insets(28, 28, 28, 24));
        panel.setStyle("-fx-background-color: " + C_BG + ";");

        // Title
        Label title = new Label("⏰  Alarms");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 22));
        title.setTextFill(Color.web(C_ACCENT2));

        // ── Alarm list ────────────────────────────────────────────────────────
        alarmList = new ListView<>();
        alarmList.setPrefHeight(270);
        alarmList.setStyle("""
            -fx-background-color: #13131f;
            -fx-border-color: #252540;
            -fx-border-radius: 10;
            -fx-background-radius: 10;
            -fx-control-inner-background: #13131f;
            -fx-padding: 4;
        """);
        alarmList.setCellFactory(lv -> new AlarmCell());

        VBox.setVgrow(alarmList, Priority.ALWAYS);

        // ── Input ─────────────────────────────────────────────────────────────
        alarmInput = new TextField();
        alarmInput.setPromptText("Add alarm — e.g.  7:30 AM  or  14:00");
        alarmInput.setStyle("""
            -fx-background-color: #1a1a2e;
            -fx-text-fill: #e8e8f0;
            -fx-prompt-text-fill: #3a3a5a;
            -fx-border-color: #7c5cbf;
            -fx-border-radius: 8;
            -fx-background-radius: 8;
            -fx-padding: 8 12;
            -fx-font-size: 13;
        """);
        alarmInput.setOnAction(e -> addAlarmAction());

        Button addBtn = accentBtn("➕  Add", C_ACCENT);
        addBtn.setOnAction(e -> addAlarmAction());

        HBox inputRow = new HBox(8, alarmInput, addBtn);
        HBox.setHgrow(alarmInput, Priority.ALWAYS);

        // ── Controls ──────────────────────────────────────────────────────────
        Button toggleBtn = ghostBtn("🔁 Toggle");
        Button deleteBtn = ghostBtn("🗑  Delete");
        Button allOnBtn  = accentBtn("✅ All On",  C_GREEN);
        Button allOffBtn = ghostBtn("❌ All Off");
        Button stopBtn   = accentBtn("⏹  Stop",   C_RED);

        toggleBtn.setOnAction(e -> toggleSelected());
        deleteBtn.setOnAction(e -> deleteSelected());
        allOnBtn .setOnAction(e -> { Alarm.toggleAll(true);  refreshList(); flash("All alarms enabled.", C_GREEN); });
        allOffBtn.setOnAction(e -> { Alarm.toggleAll(false); refreshList(); flash("All alarms disabled.", C_MUTED); });
        stopBtn  .setOnAction(e -> {
            if (Alarm.stopAlarm()) { refreshList(); flash("Alarm stopped.", C_RED); }
            else flash("No alarm is ringing.", C_WARN);
        });

        HBox controlRow = new HBox(8, toggleBtn, deleteBtn, allOnBtn, allOffBtn, stopBtn);
        controlRow.setAlignment(Pos.CENTER_LEFT);

        // ── Sound row ─────────────────────────────────────────────────────────
        Button soundBtn = ghostBtn("🎵 Choose Sound");
        soundBtn.setOnAction(e -> chooseSoundFile());

        soundLabel = new Label("No sound selected");
        soundLabel.setFont(Font.font("Arial", 12));
        soundLabel.setTextFill(Color.web(C_MUTED));
        soundLabel.setMaxWidth(Double.MAX_VALUE);

        HBox soundRow = new HBox(10, soundBtn, soundLabel);
        soundRow.setAlignment(Pos.CENTER_LEFT);
        soundRow.setPadding(new Insets(4, 10, 4, 10));
        soundRow.setStyle("-fx-background-color: " + C_CARD + "; -fx-background-radius: 8;");
        HBox.setHgrow(soundLabel, Priority.ALWAYS);

        // ── Status ────────────────────────────────────────────────────────────
        statusLabel = new Label(" ");
        statusLabel.setFont(Font.font("Arial", FontWeight.BOLD, 12));
        statusLabel.setTextFill(Color.web(C_WARN));

        // ── Exit ──────────────────────────────────────────────────────────────
        Button exitBtn = ghostBtn("Exit");
        exitBtn.setOnAction(e -> Alarm.Exit());
        HBox exitRow = new HBox(exitBtn);
        exitRow.setAlignment(Pos.BOTTOM_RIGHT);
        VBox.setVgrow(exitRow, Priority.ALWAYS);

        panel.getChildren().addAll(title, alarmList, inputRow, controlRow, soundRow, statusLabel, exitRow);
        return panel;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Actions
    // ══════════════════════════════════════════════════════════════════════════
    private void addAlarmAction() {
        String text = alarmInput.getText().trim();
        if (text.isEmpty()) return;
        if (Alarm.addAlarm(text)) {
            refreshList();
            alarmInput.clear();
            flash("Alarm added!", C_GREEN);
            // Bounce animation on the list
            ScaleTransition bounce = new ScaleTransition(Duration.millis(120), alarmList);
            bounce.setFromY(1.0); bounce.setToY(1.015);
            bounce.setAutoReverse(true); bounce.setCycleCount(2);
            bounce.play();
        } else {
            shakeNode(alarmInput);
            flash("Invalid format — try  7:30 AM  or  14:00", C_RED);
        }
    }

    private void toggleSelected() {
        int idx = alarmList.getSelectionModel().getSelectedIndex();
        if (idx < 0) { flash("Select an alarm first.", C_WARN); return; }
        LocalTime t = Alarm.getElement(idx + 1);
        if (t != null) {
            Alarm.toggleAlarm(t);
            refreshList();
            alarmList.getSelectionModel().select(idx);
            String st = Alarm.Alarms.get(t);
            flash("Alarm " + ("on".equals(st) ? "enabled." : "disabled."),
                    "on".equals(st) ? C_GREEN : C_MUTED);
        }
    }

    private void deleteSelected() {
        int idx = alarmList.getSelectionModel().getSelectedIndex();
        if (idx < 0) { flash("Select an alarm first.", C_WARN); return; }
        LocalTime t = Alarm.getElement(idx + 1);
        if (t != null) {
            // Fade out the list briefly
            FadeTransition ft = new FadeTransition(Duration.millis(150), alarmList);
            ft.setFromValue(1.0); ft.setToValue(0.6);
            ft.setAutoReverse(true); ft.setCycleCount(2);
            ft.play();
            Alarm.deleteAlarm(t);
            refreshList();
            flash("Alarm deleted.", C_RED);
        }
    }

    private void chooseSoundFile() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Choose Alarm Sound");
        fc.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Audio (*.wav, *.aiff)", "*.wav","*.WAV","*.aiff","*.AIFF"));
        File cur = Alarm.getSelectedSoundFile();
        fc.setInitialDirectory(cur != null && cur.getParentFile() != null
                ? cur.getParentFile() : new File(System.getProperty("user.home")));
        File chosen = fc.showOpenDialog(primaryStage);
        if (chosen != null) {
            Alarm.setSelectedSoundFile(chosen);
            updateSoundLabel();
            flash("Sound set: " + chosen.getName(), C_ACCENT2);
        }
    }

    private void updateSoundLabel() {
        File f = Alarm.getSelectedSoundFile();
        soundLabel.setText(f != null ? f.getName() : "No sound selected");
    }

    private void refreshList() {
        alarmList.getItems().clear();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("hh:mm a");
        for (Map.Entry<LocalTime, String> e : Alarm.Alarms.entrySet()) {
            String dot = e.getValue().equals("on") ? "● ON" : "○ OFF";
            alarmList.getItems().add(e.getKey().format(fmt) + "   " + dot);
        }
    }

    // ── Flash with fade-out ───────────────────────────────────────────────────
    private Timeline flashTimeline;
    private void flash(String msg, String color) {
        statusLabel.setText(msg);
        statusLabel.setStyle("-fx-text-fill: " + color + ";");
        statusLabel.setOpacity(1.0);
        if (flashTimeline != null) flashTimeline.stop();
        flashTimeline = new Timeline(
                new KeyFrame(Duration.seconds(2.2), new KeyValue(statusLabel.opacityProperty(), 1.0)),
                new KeyFrame(Duration.seconds(3.2), new KeyValue(statusLabel.opacityProperty(), 0.0))
        );
        flashTimeline.play();
    }

    // ── Horizontal shake ─────────────────────────────────────────────────────
    private void shakeNode(Node node) {
        TranslateTransition tt = new TranslateTransition(Duration.millis(60), node);
        tt.setFromX(0); tt.setByX(8);
        tt.setAutoReverse(true); tt.setCycleCount(4);
        tt.play();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Analog clock  (60 fps, smooth second hand)
    // ══════════════════════════════════════════════════════════════════════════
    private void drawClock(double smoothSecond) {
        GraphicsContext gc = clockCanvas.getGraphicsContext2D();
        double W = clockCanvas.getWidth(), H = clockCanvas.getHeight();
        double cx = W/2, cy = H/2, r = Math.min(W,H)/2 - 5;

        gc.clearRect(0, 0, W, H);

        // Face gradient
        RadialGradient face = new RadialGradient(
                0, 0, cx, cy - r*0.15, r,
                false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#252545")),
                new Stop(1, Color.web("#0d0d18"))
        );
        gc.setFill(face);
        gc.fillOval(cx-r, cy-r, r*2, r*2);

        // Outer ring
        gc.setStroke(Color.web(C_ACCENT, 0.8));
        gc.setLineWidth(2.5);
        gc.strokeOval(cx-r, cy-r, r*2, r*2);

        // Minute ticks
        for (int i = 0; i < 60; i++) {
            double ang = Math.toRadians(i * 6 - 90);
            boolean major = i % 5 == 0;
            double inner = major ? r - 14 : r - 7;
            gc.setStroke(major ? Color.web(C_ACCENT2, 0.9) : Color.web(C_MUTED, 0.5));
            gc.setLineWidth(major ? 2 : 1);
            gc.strokeLine(cx + Math.cos(ang)*inner, cy + Math.sin(ang)*inner,
                    cx + Math.cos(ang)*(r-3),  cy + Math.sin(ang)*(r-3));
        }

        // Hour numerals
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 11));
        gc.setFill(Color.web(C_TEXT, 0.7));
        gc.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
        gc.setTextBaseline(javafx.geometry.VPos.CENTER);
        for (int i = 1; i <= 12; i++) {
            double ang = Math.toRadians(i * 30 - 90);
            gc.fillText(String.valueOf(i), cx + Math.cos(ang)*(r-26), cy + Math.sin(ang)*(r-26));
        }

        LocalTime now = LocalTime.now();
        double sec  = smoothSecond;
        double min  = now.getMinute() + sec / 60.0;
        double hour = (now.getHour() % 12) + min / 60.0;

        // Hour hand — wide with rounded cap
        drawHand(gc, cx, cy, hour * 30 - 90, r*0.50, 6, C_TEXT, 0.95);
        // Minute hand
        drawHand(gc, cx, cy, min  *  6 - 90, r*0.72, 4, C_ACCENT2, 1.0);

        // Second hand — thin with tail
        double sRad = Math.toRadians(sec * 6 - 90);
        gc.setStroke(Color.web(C_ACCENT));
        gc.setLineWidth(1.5);
        gc.setLineCap(StrokeLineCap.ROUND);
        // tail
        gc.strokeLine(cx - Math.cos(sRad)*r*0.18, cy - Math.sin(sRad)*r*0.18,
                cx + Math.cos(sRad)*r*0.87, cy + Math.sin(sRad)*r*0.87);

        // Center jewel
        gc.setFill(Color.web(C_CARD));
        gc.fillOval(cx-5, cy-5, 10, 10);
        gc.setStroke(Color.web(C_ACCENT));
        gc.setLineWidth(2);
        gc.strokeOval(cx-5, cy-5, 10, 10);
    }

    private void drawHand(GraphicsContext gc, double cx, double cy,
                          double angleDeg, double len, double w, String col, double opacity) {
        double rad = Math.toRadians(angleDeg);
        gc.setStroke(Color.web(col, opacity));
        gc.setLineWidth(w);
        gc.setLineCap(StrokeLineCap.ROUND);
        gc.strokeLine(cx - Math.cos(rad)*len*0.15, cy - Math.sin(rad)*len*0.15,
                cx + Math.cos(rad)*len,       cy + Math.sin(rad)*len);
    }

    private void updateDigitalClock() {
        digitalClock.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm:ss a")));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Calendar
    // ══════════════════════════════════════════════════════════════════════════
    private void buildCalendar() {
        calGrid.getChildren().clear();
        calMonthLabel.setText(
                displayedMonth.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
                        + "  " + displayedMonth.getYear());

        String[] days = {"Su","Mo","Tu","We","Th","Fr","Sa"};
        for (int i = 0; i < 7; i++) {
            Label d = new Label(days[i]);
            d.setFont(Font.font("Arial", FontWeight.BOLD, 10));
            d.setTextFill(Color.web(C_ACCENT));
            d.setMinWidth(28); d.setAlignment(Pos.CENTER);
            calGrid.add(d, i, 0);
        }

        LocalDate first = displayedMonth.atDay(1);
        int startCol = first.getDayOfWeek().getValue() % 7;
        LocalDate today = LocalDate.now();

        int col = startCol, row = 1;
        for (int day = 1; day <= displayedMonth.lengthOfMonth(); day++) {
            Label lbl = new Label(String.valueOf(day));
            lbl.setMinWidth(28); lbl.setAlignment(Pos.CENTER);
            lbl.setFont(Font.font("Arial", 11));
            LocalDate d = displayedMonth.atDay(day);
            if (d.equals(today)) {
                lbl.setStyle("-fx-background-color: " + C_ACCENT + "; -fx-background-radius: 14; -fx-text-fill: white;");
            } else {
                lbl.setTextFill(Color.web(d.getDayOfWeek() == DayOfWeek.SUNDAY
                        || d.getDayOfWeek() == DayOfWeek.SATURDAY ? C_ACCENT2 : C_TEXT, 0.75));
            }
            calGrid.add(lbl, col, row);
            if (++col == 7) { col = 0; row++; }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Button helpers
    // ══════════════════════════════════════════════════════════════════════════
    private Button accentBtn(String text, String bg) {
        Button b = new Button(text);
        b.setStyle(String.format("""
            -fx-background-color: %s;
            -fx-text-fill: white;
            -fx-font-size: 12;
            -fx-font-weight: bold;
            -fx-padding: 7 14;
            -fx-background-radius: 8;
            -fx-cursor: hand;
        """, bg));
        b.setOnMouseEntered(e -> b.setOpacity(0.85));
        b.setOnMouseExited(e  -> b.setOpacity(1.0));
        return b;
    }

    private Button ghostBtn(String text) {
        Button b = new Button(text);
        b.setStyle("""
            -fx-background-color: transparent;
            -fx-text-fill: #a0a0c0;
            -fx-font-size: 12;
            -fx-padding: 7 14;
            -fx-background-radius: 8;
            -fx-border-color: #252540;
            -fx-border-radius: 8;
            -fx-cursor: hand;
        """);
        b.setOnMouseEntered(e -> b.setStyle(b.getStyle()
                .replace("-fx-background-color: transparent;", "-fx-background-color: #1a1a2e;")));
        b.setOnMouseExited(e  -> b.setStyle(b.getStyle()
                .replace("-fx-background-color: #1a1a2e;", "-fx-background-color: transparent;")));
        return b;
    }

    private Button arrowBtn(String text) {
        Button b = new Button(text);
        b.setStyle("""
            -fx-background-color: transparent;
            -fx-text-fill: #7c5cbf;
            -fx-font-size: 18;
            -fx-padding: 0 8;
            -fx-cursor: hand;
        """);
        return b;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Custom list cell
    // ══════════════════════════════════════════════════════════════════════════
    private class AlarmCell extends ListCell<String> {
        private final FadeTransition ft = new FadeTransition(Duration.millis(200), this);

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setStyle("-fx-background-color: " + C_SURFACE + ";");
            } else {
                boolean on = item.contains("ON");
                setText(item);
                setFont(Font.font("Courier New", FontWeight.BOLD, 15));
                setTextFill(on ? Color.web(C_GREEN) : Color.web(C_MUTED));
                String bg = isSelected() ? C_CARD : C_SURFACE;
                setStyle(String.format("""
                    -fx-background-color: %s;
                    -fx-padding: 8 14;
                    -fx-border-color: transparent transparent %s transparent;
                    -fx-border-width: 0 0 1 0;
                """, bg, C_BORDER));

                // Fade in when a new item appears
                ft.setFromValue(0.5); ft.setToValue(1.0);
                ft.play();
            }
        }
    }
}
