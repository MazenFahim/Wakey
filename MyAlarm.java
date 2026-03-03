import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Map;

public class MyAlarm extends Application {

    // ── Clock canvas ──────────────────────────────────────────────────────────
    private Canvas clockCanvas;
    private Label digitalClock;
    private Label calendarMonthLabel;
    private GridPane calendarGrid;
    private ListView<String> alarmList;
    private TextField alarmInput;
    private Label statusLabel;
    private Label soundLabel;

    private Stage primaryStage;

    private YearMonth displayedMonth = YearMonth.now();

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        Alarm.runAlarm();


        // ── Root layout ────────────────────────────────────────────────────────
        HBox root = new HBox(20);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: #1a1a2e;");

        VBox leftPanel  = buildLeftPanel();
        VBox rightPanel = buildRightPanel();

        HBox.setHgrow(rightPanel, Priority.ALWAYS);
        root.getChildren().addAll(leftPanel, rightPanel);

        Scene scene = new Scene(root, 860, 615);
        stage.getIcons().add(new Image(getClass().getResourceAsStream("alarm-clock-icon.png")));
        stage.setScene(scene);
        stage.setTitle("MyAlarmy");
        stage.setResizable(false);
        stage.show();

        // ── Tick every second ──────────────────────────────────────────────────
        Timeline tick = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            drawClock();
            updateDigitalClock();
        }));
        tick.setCycleCount(Timeline.INDEFINITE);
        tick.play();

        drawClock();
        updateDigitalClock();
        buildCalendar();
        updateSoundLabel();
        refreshList();   // show any alarms restored from save file
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  LEFT PANEL  –  Analog clock + digital clock + calendar
    // ══════════════════════════════════════════════════════════════════════════
    private VBox buildLeftPanel() {
        VBox panel = new VBox(14);
        panel.setAlignment(Pos.TOP_CENTER);
        panel.setPrefWidth(380);

        // Analog clock
        clockCanvas = new Canvas(220, 220);
        StackPane clockWrapper = new StackPane(clockCanvas);
        clockWrapper.setStyle("-fx-background-color: #16213e; -fx-background-radius: 115; -fx-border-radius: 115;");
        clockWrapper.setPrefSize(230, 230);

        // Digital clock
        digitalClock = new Label("00:00:00");
        digitalClock.setFont(Font.font("Courier New", FontWeight.BOLD, 32));
        digitalClock.setTextFill(Color.web("#e94560"));

        // Calendar header row
        HBox calHeader = new HBox(10);
        calHeader.setAlignment(Pos.CENTER);
        Button prevMonth = arrowBtn("‹");
        Button nextMonth = arrowBtn("›");
        calendarMonthLabel = new Label();
        calendarMonthLabel.setFont(Font.font("Arial", FontWeight.BOLD, 15));
        calendarMonthLabel.setTextFill(Color.web("#a8dadc"));
        calendarMonthLabel.setMinWidth(160);
        calendarMonthLabel.setAlignment(Pos.CENTER);
        prevMonth.setOnAction(e -> { displayedMonth = displayedMonth.minusMonths(1); buildCalendar(); });
        nextMonth.setOnAction(e -> { displayedMonth = displayedMonth.plusMonths(1); buildCalendar(); });
        calHeader.getChildren().addAll(prevMonth, calendarMonthLabel, nextMonth);

        // Calendar grid
        calendarGrid = new GridPane();
        calendarGrid.setHgap(4);
        calendarGrid.setVgap(4);
        calendarGrid.setAlignment(Pos.CENTER);

        panel.getChildren().addAll(clockWrapper, digitalClock, calHeader, calendarGrid);
        return panel;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  RIGHT PANEL  –  Alarm list + controls
    // ══════════════════════════════════════════════════════════════════════════
    private VBox buildRightPanel() {
        VBox panel = new VBox(12);
        panel.setPadding(new Insets(0, 0, 0, 10));
        panel.setAlignment(Pos.TOP_LEFT);

        Label title = new Label("⏰  Alarms");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 22));
        title.setTextFill(Color.web("#e94560"));

        // Alarm list
        alarmList = new ListView<>();
        alarmList.setPrefHeight(260);
        alarmList.setStyle("""
            -fx-background-color: #16213e;
            -fx-border-color: #0f3460;
            -fx-border-radius: 6;
            -fx-background-radius: 6;
            -fx-control-inner-background: #16213e;
        """);
        alarmList.setCellFactory(lv -> new AlarmCell());

        // Input row
        alarmInput = new TextField();
        alarmInput.setPromptText("e.g.  7:30 AM  or  14:00");
        alarmInput.setStyle("""
            -fx-background-color: #0f3460;
            -fx-text-fill: white;
            -fx-prompt-text-fill: #888;
            -fx-border-color: #e94560;
            -fx-border-radius: 6;
            -fx-background-radius: 6;
            -fx-padding: 6 10;
        """);
        alarmInput.setOnAction(e -> addAlarmAction());

        Button addBtn    = actionBtn("➕  Add",        "#e94560");
        Button toggleBtn = actionBtn("🔁  Toggle",     "#0f3460");
        Button deleteBtn = actionBtn("🗑  Delete",      "#c0392b");
        Button allOnBtn  = actionBtn("✅  All On",      "#27ae60");
        Button allOffBtn = actionBtn("❌  All Off",     "#7f8c8d");
        Button stopBtn = actionBtn("\uD83D\uDD34  Stop", "#e74c3c"); // 🔴

        addBtn.setOnAction(e    -> addAlarmAction());
        toggleBtn.setOnAction(e -> toggleSelected());
        deleteBtn.setOnAction(e -> deleteSelected());
        stopBtn.setOnAction(e -> {
            if (Alarm.stopAlarm()) {
                refreshList();
                flash("Alarm stopped.", "#e74c3c");
            } else {
                flash("No alarm is running.", "#f0a500");
            }
        });
        allOnBtn.setOnAction(e  -> { Alarm.toggleAll(true);  refreshList(); });
        allOffBtn.setOnAction(e -> { Alarm.toggleAll(false); refreshList(); });


        // Sound picker
        Button chooseSoundBtn = actionBtn("Choose Sound", "#533483");
        chooseSoundBtn.setOnAction(e -> chooseSoundFile());

        soundLabel = new Label("No sound selected");
        soundLabel.setFont(Font.font("Arial", 11));
        soundLabel.setTextFill(Color.web("#a8dadc"));
        soundLabel.setMaxWidth(Double.MAX_VALUE);

        HBox soundRow = new HBox(10, chooseSoundBtn, soundLabel);
        soundRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(soundLabel, Priority.ALWAYS);

        HBox inputRow   = new HBox(8, alarmInput, addBtn);
        HBox.setHgrow(alarmInput, Priority.ALWAYS);
        HBox controlRow = new HBox(8, toggleBtn, deleteBtn, allOnBtn, allOffBtn, stopBtn);

        statusLabel = new Label(" ");
        statusLabel.setFont(Font.font("Arial", 12));
        statusLabel.setTextFill(Color.web("#f0a500"));

        Button exitBtn = actionBtn("Exit", "#555");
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
        boolean ok = Alarm.addAlarm(text);
        if (ok) {
            refreshList();
            alarmInput.clear();
            flash("Alarm added!", "#27ae60");
        } else {
            flash("Invalid time format. Try: 7:30 AM or 14:00", "#e94560");
        }
    }

    private void toggleSelected() {
        int idx = alarmList.getSelectionModel().getSelectedIndex();
        if (idx < 0) { flash("Select an alarm first.", "#f0a500"); return; }
        LocalTime t = Alarm.getElement(idx + 1);
        if (t != null) {
            Alarm.toggleAlarm(t);
            refreshList();
            alarmList.getSelectionModel().select(idx);
            String status = Alarm.Alarms.get(t);
            flash("Alarm " + (status.equals("on") ? "enabled." : "disabled."),
                    status.equals("on") ? "#27ae60" : "#888888");
        }
    }

    private void deleteSelected() {
        int idx = alarmList.getSelectionModel().getSelectedIndex();
        if (idx < 0) { flash("Select an alarm first.", "#f0a500"); return; }
        LocalTime t = Alarm.getElement(idx + 1);
        if (t != null) { Alarm.deleteAlarm(t); refreshList(); flash("Alarm deleted.", "#e94560"); }
    }


    private void chooseSoundFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose Alarm Sound");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Audio files (*.wav)", "*.wav", "*.WAV", "*.aiff", "*.AIFF"));
        File current = Alarm.getSelectedSoundFile();
        if (current != null && current.getParentFile() != null) {
            chooser.setInitialDirectory(current.getParentFile());
        } else {
            chooser.setInitialDirectory(new File(System.getProperty("user.home")));
        }
        File chosen = chooser.showOpenDialog(primaryStage);
        if (chosen != null) {
            Alarm.setSelectedSoundFile(chosen);
            updateSoundLabel();
            flash("Sound set: " + chosen.getName(), "#533483");
        }
    }

    private void updateSoundLabel() {
        File f = Alarm.getSelectedSoundFile();
        soundLabel.setText(f != null ? f.getName() : "No sound selected");
    }

    private void refreshList() {
        alarmList.getItems().clear();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("hh:mm a");
        for (Map.Entry<LocalTime, String> entry : Alarm.Alarms.entrySet()) {
            String status = entry.getValue().equals("on") ? "⬤ ON" : "⬤ OFF";
            alarmList.getItems().add(entry.getKey().format(fmt) + "   " + status);
        }
    }

    private void flash(String msg, String color) {
        statusLabel.setText(msg);
        statusLabel.setStyle("-fx-text-fill: " + color + ";");
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Analog clock drawing
    // ══════════════════════════════════════════════════════════════════════════
    private void drawClock() {
        GraphicsContext gc = clockCanvas.getGraphicsContext2D();
        double w = clockCanvas.getWidth();
        double h = clockCanvas.getHeight();
        double cx = w / 2, cy = h / 2;
        double r  = Math.min(w, h) / 2 - 6;

        gc.clearRect(0, 0, w, h);

        // Face
        gc.setFill(Color.web("#0f3460"));
        gc.fillOval(cx - r, cy - r, r * 2, r * 2);
        gc.setStroke(Color.web("#e94560"));
        gc.setLineWidth(3);
        gc.strokeOval(cx - r, cy - r, r * 2, r * 2);

        // Hour marks
        for (int i = 0; i < 12; i++) {
            double angle = Math.toRadians(i * 30 - 90);
            double x1 = cx + Math.cos(angle) * (r - 6);
            double y1 = cy + Math.sin(angle) * (r - 6);
            double x2 = cx + Math.cos(angle) * (r - 14);
            double y2 = cy + Math.sin(angle) * (r - 14);
            gc.setStroke(Color.web("#a8dadc"));
            gc.setLineWidth(2);
            gc.strokeLine(x1, y1, x2, y2);
        }

        LocalTime t = LocalTime.now();
        double sec   = t.getSecond();
        double min   = t.getMinute() + sec / 60.0;
        double hour  = (t.getHour() % 12) + min / 60.0;

        // Hour hand
        drawHand(gc, cx, cy, hour * 30 - 90, r * 0.5, 5, "#ffffff");
        // Minute hand
        drawHand(gc, cx, cy, min * 6 - 90, r * 0.75, 3, "#a8dadc");
        // Second hand
        drawHand(gc, cx, cy, sec * 6 - 90, r * 0.85, 1.5, "#e94560");

        // Center dot
        gc.setFill(Color.web("#e94560"));
        gc.fillOval(cx - 5, cy - 5, 10, 10);
    }

    private void drawHand(GraphicsContext gc, double cx, double cy,
                          double angleDeg, double length, double width, String color) {
        double rad = Math.toRadians(angleDeg);
        gc.setStroke(Color.web(color));
        gc.setLineWidth(width);
        gc.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        gc.strokeLine(cx, cy,
                cx + Math.cos(rad) * length,
                cy + Math.sin(rad) * length);
    }

    private void updateDigitalClock() {
        digitalClock.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm:ss a")));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Calendar
    // ══════════════════════════════════════════════════════════════════════════
    private void buildCalendar() {
        calendarGrid.getChildren().clear();
        calendarMonthLabel.setText(displayedMonth.getMonth().name() + "  " + displayedMonth.getYear());

        String[] days = {"Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"};
        for (int i = 0; i < 7; i++) {
            Label d = new Label(days[i]);
            d.setFont(Font.font("Arial", FontWeight.BOLD, 11));
            d.setTextFill(Color.web("#e94560"));
            d.setMinWidth(30);
            d.setAlignment(Pos.CENTER);
            calendarGrid.add(d, i, 0);
        }

        LocalDate first = displayedMonth.atDay(1);
        int startCol = first.getDayOfWeek().getValue() % 7; // Sunday=0
        int totalDays = displayedMonth.lengthOfMonth();
        LocalDate today = LocalDate.now();

        int col = startCol, row = 1;
        for (int day = 1; day <= totalDays; day++) {
            Label lbl = new Label(String.valueOf(day));
            lbl.setMinWidth(30);
            lbl.setAlignment(Pos.CENTER);
            lbl.setFont(Font.font("Arial", 12));
            LocalDate thisDay = displayedMonth.atDay(day);
            if (thisDay.equals(today)) {
                lbl.setStyle("-fx-background-color: #e94560; -fx-background-radius: 15; -fx-text-fill: white;");
            } else {
                lbl.setTextFill(Color.web("#ccc"));
            }
            calendarGrid.add(lbl, col, row);
            col++;
            if (col == 7) { col = 0; row++; }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Helpers
    // ══════════════════════════════════════════════════════════════════════════
    private Button actionBtn(String text, String bg) {
        Button b = new Button(text);
        b.setStyle(String.format("""
            -fx-background-color: %s;
            -fx-text-fill: white;
            -fx-font-size: 12;
            -fx-padding: 6 12;
            -fx-background-radius: 6;
            -fx-cursor: hand;
        """, bg));
        return b;
    }

    private Button arrowBtn(String text) {
        Button b = new Button(text);
        b.setStyle("""
            -fx-background-color: #0f3460;
            -fx-text-fill: #a8dadc;
            -fx-font-size: 16;
            -fx-padding: 2 10;
            -fx-background-radius: 6;
            -fx-cursor: hand;
        """);
        return b;
    }

    // Custom list cell styling
    private static class AlarmCell extends ListCell<String> {
        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setStyle("-fx-background-color: #16213e;");
            } else {
                setText(item);
                setFont(Font.font("Courier New", FontWeight.BOLD, 14));
                setTextFill(item.contains("ON") ? Color.web("#27ae60") : Color.web("#888"));
                setStyle(isSelected()
                        ? "-fx-background-color: #0f3460; -fx-padding: 6 10;"
                        : "-fx-background-color: #16213e; -fx-padding: 6 10;");
            }
        }
    }
}