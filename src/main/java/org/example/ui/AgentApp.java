package org.example.ui;

import org.example.AgentService;
import javax.swing.*;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public final class AgentApp {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(AgentApp::showWindow);
    }

    private static void showWindow() {
        AgentPanel panel = new AgentPanel();
        AgentService service = new AgentService(panel::appendLog);
        panel.connect(service);

        JFrame frame = new JFrame("Computer Use Agent");
        frame.setContentPane(panel);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                service.stop();
            }
        });
        frame.setMinimumSize(new Dimension(620, 550));
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        panel.prompt.requestFocusInWindow();
    }
}
