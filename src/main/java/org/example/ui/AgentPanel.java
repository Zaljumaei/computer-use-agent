package org.example.ui;

import org.example.AgentLoop;
import org.example.AgentMode;
import org.example.AgentRunner;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;

final class AgentPanel extends JPanel {
    final JTextArea prompt = textArea(3);
    final JTextArea activity = textArea(10);
    final JTextArea result = textArea(4);
    final JComboBox<AgentMode> mode = new JComboBox<>(AgentMode.values());
    final JButton start = new JButton("Run agent");
    final JButton stop = new JButton("Stop");
    final JLabel status = new JLabel("Ready");

    private AgentRunner agent;
    private boolean running;

    AgentPanel() {
        super(new BorderLayout(0, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        activity.setEditable(false);
        result.setEditable(false);
        activity.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        status.setForeground(new Color(36, 115, 107));
        start.setEnabled(false);
        stop.setEnabled(false);

        add(taskSection(), BorderLayout.NORTH);
        add(section("Activity", activity), BorderLayout.CENTER);
        add(section("Final result", result), BorderLayout.SOUTH);
    }

    private JPanel taskSection() {
        JPanel header = new JPanel(new BorderLayout());
        JLabel title = new JLabel("Computer Use Agent");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        header.add(title, BorderLayout.WEST);
        header.add(status, BorderLayout.EAST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        buttons.add(start);
        buttons.add(stop);
        JPanel controls = new JPanel(new BorderLayout());
        controls.add(mode, BorderLayout.WEST);
        controls.add(buttons, BorderLayout.EAST);

        JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.add(controls, BorderLayout.NORTH);
        footer.add(new JLabel("DeepSeek receives screenshots. Desktop mode controls your mouse and keyboard."), BorderLayout.SOUTH);

        JPanel task = new JPanel(new BorderLayout(0, 12));
        task.add(header, BorderLayout.NORTH);
        task.add(section("Your task", prompt), BorderLayout.CENTER);
        task.add(footer, BorderLayout.SOUTH);
        return task;
    }

    private static JTextArea textArea(int rows) {
        JTextArea area = new JTextArea(rows, 54);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setMargin(new Insets(8, 10, 8, 10));
        return area;
    }

    private static JPanel section(String title, JTextArea area) {
        JPanel section = new JPanel(new BorderLayout(0, 6));
        JLabel label = new JLabel(title);
        label.setLabelFor(area);
        section.add(label, BorderLayout.NORTH);
        section.add(new JScrollPane(area), BorderLayout.CENTER);
        return section;
    }

    void connect(AgentRunner agent) {
        this.agent = agent;
        start.addActionListener(event -> startTask());
        stop.addActionListener(event -> stopTask());
        prompt.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { updateStart(); }
            public void removeUpdate(DocumentEvent event) { updateStart(); }
            public void changedUpdate(DocumentEvent event) { updateStart(); }
        });
        updateStart();
    }

    private void updateStart() {
        start.setEnabled(!running && !prompt.getText().isBlank());
    }

    private void setRunning(boolean active) {
        running = active;
        prompt.setEditable(!active);
        mode.setEnabled(!active);
        stop.setEnabled(active);
        updateStart();
    }

    private void startTask() {
        String task = prompt.getText().strip();
        if (running || task.isEmpty()) return;
        AgentMode selected = (AgentMode) mode.getSelectedItem();
        activity.setText("");
        result.setText("");
        setRunning(true);
        status.setText("Running · " + selected.resolve(task));
        try {
            // Der Agent arbeitet im Hintergrund. Nur Swing darf die Anzeige ändern.
            agent.runAsync(task, selected).whenCompleteAsync(this::finishTask, SwingUtilities::invokeLater);
        } catch (RuntimeException error) {
            finishTask(null, error);
        }
    }

    private void stopTask() {
        stop.setEnabled(false);
        status.setText("Stopping…");
        agent.stop();
    }

    private void finishTask(AgentLoop.Result outcome, Throwable error) {
        setRunning(false);
        if (error != null) {
            status.setText("ERROR");
            result.setText("The agent could not complete the task.");
            return;
        }
        status.setText(outcome.status().name());
        result.setText(outcome.message());
        result.setCaretPosition(0);
    }

    void appendLog(String line) {
        SwingUtilities.invokeLater(() -> {
            activity.append(line + "\n");
            activity.setCaretPosition(activity.getDocument().getLength());
        });
    }
}
