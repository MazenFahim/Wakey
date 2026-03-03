⏰ MyAlarmy: A Modern JavaFX Alarm Suite
MyAlarmy is a feature-rich desktop application built with Java and JavaFX. It features a "dark mode" aesthetic designed for high visibility and user ease, combining classic analog aesthetics with modern digital precision.

🌟 Key Features
Dynamic Visual Interface: * Analog Clock: A custom-drawn, real-time analog clock face using JavaFX Canvas.

Digital Display: A high-contrast digital readout for split-second accuracy.

Interactive Calendar: A built-in monthly calendar that automatically highlights the current date.

Smart Alarm Management:

Natural Language Parsing: Flexible time input—add alarms using formats like "7:30 AM", "14:00", or "h a".

Multi-Alarm Support: Toggle, delete, or bulk-enable/disable alarms with a single click.

Persistent Storage: Uses Properties to save your alarms and settings locally so they persist even after closing the app.

Customizable Audio: * Integrated FileChooser allows users to select their own .wav or .aiff sound files.

Multi-threaded audio engine ensures the alarm rings precisely on time without freezing the UI.

🛠️ Technical Stack
Language: Java 11+

Framework: JavaFX (Graphics, Animations, Controls)

Concurrency: Utilizes Threads and Runnables to manage background clock ticking and alarm monitoring.

Persistence: File I/O (FileOutputStream, Properties) for local data storage.

📂 Project Structure
Main.java: The entry point that launches the JavaFX application.

MyAlarm.java: The UI Controller; handles all layout, Canvas drawing, and event listeners.

Alarm.java: The core logic layer; handles data structures, time parsing, and saving/loading data.

DingDing.java: The dedicated audio thread; monitors the current time and triggers the sound engine.
