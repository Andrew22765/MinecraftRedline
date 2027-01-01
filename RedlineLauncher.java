package com.redline.launcher;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Standalone Swing launcher packaged to a Windows EXE by jpackage. */
public final class RedlineLauncher {
    private static final ExecutorService WORKERS = Executors.newFixedThreadPool(2, r -> {
        Thread thread = new Thread(r, "REDLINE-Launcher-Worker");
        thread.setDaemon(true);
        return thread;
    });
    private final LauncherConfig config = LauncherConfig.load();
    private volatile LauncherSession session;
    private JFrame frame;
    private JTextField username;
    private JTextField microsoftClientId;
    private JTextField manifestUrl;
    private JTextField gameDirectory;
    private JSlider memory;
    private JLabel memoryValue;
    private JLabel status;
    private JButton launch;

    public static void main(String[] args) {
        System.setProperty("sun.java2d.uiScale", "1.0");
        SwingUtilities.invokeLater(() -> new RedlineLauncher().show());
    }

    private void show() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) { }
        frame = new JFrame("REDLINE CLIENT");
        frame.setUndecorated(true);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(760, 600);
        frame.setMinimumSize(new Dimension(700, 560));
        frame.setLocationRelativeTo(null);
        frame.setBackground(new Color(0, 0, 0, 0));
        try { frame.setShape(new RoundRectangle2D.Double(0, 0, 760, 600, 28, 28)); }
        catch (UnsupportedOperationException ignored) { }

        GlassPanel root = new GlassPanel();
        root.setLayout(new BorderLayout(0, 0));
        root.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));
        root.add(buildTitleBar(), BorderLayout.NORTH);
        root.add(buildContent(), BorderLayout.CENTER);
        frame.setContentPane(root);
        frame.setVisible(true);
    }

    private JPanel buildTitleBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(17, 24, 10, 18));
        JLabel title = new JLabel("REDLINE  /  VISUAL CLIENT");
        title.setForeground(new Color(244, 247, 255));
        title.setFont(new Font("Segoe UI", Font.BOLD, 13));
        JLabel version = new JLabel("FABRIC 1.21.11");
        version.setForeground(new Color(157, 177, 205));
        version.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        JPanel names = new JPanel(new BorderLayout(10, 0));
        names.setOpaque(false);
        names.add(title, BorderLayout.WEST);
        names.add(version, BorderLayout.EAST);
        bar.add(names, BorderLayout.WEST);

        JPanel windowButtons = new JPanel();
        windowButtons.setOpaque(false);
        JButton minimize = tinyButton("−");
        minimize.addActionListener(e -> frame.setState(JFrame.ICONIFIED));
        JButton close = tinyButton("×");
        close.addActionListener(e -> frame.dispose());
        windowButtons.add(minimize);
        windowButtons.add(close);
        bar.add(windowButtons, BorderLayout.EAST);

        MouseAdapter drag = new MouseAdapter() {
            private int x, y;
            @Override public void mousePressed(MouseEvent e) { x = e.getXOnScreen() - frame.getX(); y = e.getYOnScreen() - frame.getY(); }
            @Override public void mouseDragged(MouseEvent e) { frame.setLocation(e.getXOnScreen() - x, e.getYOnScreen() - y); }
        };
        bar.addMouseListener(drag);
        bar.addMouseMotionListener(drag);
        return bar;
    }

    private JPanel buildContent() {
        JPanel content = new JPanel(new BorderLayout(18, 16));
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(14, 24, 8, 24));

        JPanel intro = new JPanel(new BorderLayout(4, 8));
        intro.setOpaque(false);
        JLabel headline = new JLabel("Your Minecraft, refined.");
        headline.setForeground(Color.WHITE);
        headline.setFont(new Font("Segoe UI", Font.BOLD, 28));
        JLabel sub = new JLabel("A client-side visual layer with a dedicated Fabric profile.");
        sub.setForeground(new Color(174, 190, 211));
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        intro.add(headline, BorderLayout.NORTH);
        intro.add(sub, BorderLayout.CENTER);

        JPanel fields = new JPanel(new java.awt.GridBagLayout());
        fields.setOpaque(false);
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.insets = new java.awt.Insets(8, 0, 8, 10);
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        c.weightx = 0;
        c.gridx = 0;
        int row = 0;
        addField(fields, c, row++, "PLAYER", username = field(config.username), null);
        addField(fields, c, row++, "MICROSOFT CLIENT ID", microsoftClientId = field(config.microsoftClientId), null);
        addField(fields, c, row++, "UPDATE MANIFEST URL", manifestUrl = field(config.manifestUrl), null);
        JButton browse = actionButton("BROWSE");
        browse.addActionListener(e -> chooseDirectory());
        addField(fields, c, row++, "GAME FOLDER", gameDirectory = field(config.gameDirectory), browse);

        JPanel ramPanel = new JPanel(new BorderLayout(12, 0));
        ramPanel.setOpaque(false);
        JLabel ramLabel = label("ALLOCATED MEMORY");
        int maxRamGiB = (int) Math.max(4, Math.min(16, Runtime.getRuntime().maxMemory() / (1024L * 1024L * 1024L) + 2));
        memory = new JSlider(2, maxRamGiB, Math.min(maxRamGiB, config.memoryGiB));
        memory.setOpaque(false);
        memory.setForeground(new Color(161, 213, 255));
        memory.setMajorTickSpacing(2);
        memory.setPaintTicks(true);
        memoryValue = new JLabel(config.memoryGiB + " GB");
        memoryValue.setForeground(Color.WHITE);
        memoryValue.setFont(new Font("Segoe UI", Font.BOLD, 12));
        memory.addChangeListener(e -> memoryValue.setText(memory.getValue() + " GB"));
        ramPanel.add(ramLabel, BorderLayout.WEST);
        ramPanel.add(memory, BorderLayout.CENTER);
        ramPanel.add(memoryValue, BorderLayout.EAST);
        c.gridx = 0; c.gridy = row; c.gridwidth = 2; c.weightx = 1; c.insets = new java.awt.Insets(14, 0, 4, 0);
        fields.add(ramPanel, c);

        JPanel actions = new JPanel(new java.awt.GridLayout(1, 3, 10, 0));
        actions.setOpaque(false);
        JButton microsoft = actionButton("MICROSOFT LOGIN");
        microsoft.addActionListener(e -> signInMicrosoft());
        JButton offline = actionButton("OFFLINE NAME");
        offline.addActionListener(e -> useOfflineName());
        launch = primaryButton("INSTALL / UPDATE & PLAY");
        launch.addActionListener(e -> installAndLaunch());
        actions.add(microsoft);
        actions.add(offline);
        actions.add(launch);

        JPanel footer = new JPanel(new BorderLayout(0, 10));
        footer.setOpaque(false);
        status = new JLabel("Ready. Microsoft sign-in is optional for single-player offline mode.");
        status.setForeground(new Color(180, 196, 218));
        status.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        footer.add(actions, BorderLayout.NORTH);
        footer.add(status, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 14));
        center.setOpaque(false);
        center.add(intro, BorderLayout.NORTH);
        center.add(fields, BorderLayout.CENTER);
        content.add(center, BorderLayout.CENTER);
        content.add(footer, BorderLayout.SOUTH);
        return content;
    }

    private void addField(JPanel panel, java.awt.GridBagConstraints c, int row, String caption,
                          JTextField input, JButton button) {
        c.gridy = row;
        c.gridx = 0; c.gridwidth = 1; c.weightx = 0; c.insets = new java.awt.Insets(7, 0, 7, 12);
        JLabel title = label(caption);
        title.setPreferredSize(new Dimension(148, 32));
        panel.add(title, c);
        c.gridx = 1; c.weightx = 1; c.insets = new java.awt.Insets(7, 0, 7, 8);
        panel.add(input, c);
        if (button != null) {
            c.gridx = 2; c.weightx = 0; c.insets = new java.awt.Insets(7, 0, 7, 0);
            panel.add(button, c);
        }
    }

    private JTextField field(String value) {
        JTextField field = new JTextField(value == null ? "" : value);
        field.setForeground(new Color(240, 245, 255));
        field.setCaretColor(Color.WHITE);
        field.setBackground(new Color(23, 31, 45, 205));
        field.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(105, 129, 158, 130), 1, true),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
        field.setPreferredSize(new Dimension(250, 34));
        return field;
    }

    private JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(new Color(160, 179, 205));
        label.setFont(new Font("Segoe UI", Font.BOLD, 10));
        return label;
    }

    private JButton tinyButton(String text) {
        JButton button = new JButton(text);
        button.setForeground(new Color(220, 230, 245));
        button.setBackground(new Color(38, 48, 65));
        button.setBorder(BorderFactory.createEmptyBorder(2, 9, 2, 9));
        button.setFocusPainted(false);
        button.setFont(new Font("Segoe UI", Font.BOLD, 15));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private JButton actionButton(String text) {
        JButton button = new JButton(text);
        button.setForeground(new Color(221, 231, 247));
        button.setBackground(new Color(43, 55, 74));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(112, 137, 170, 140), 1, true),
                BorderFactory.createEmptyBorder(9, 12, 9, 12)));
        button.setFocusPainted(false);
        button.setFont(new Font("Segoe UI", Font.BOLD, 10));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private JButton primaryButton(String text) {
        JButton button = actionButton(text);
        button.setForeground(Color.WHITE);
        button.setBackground(new Color(95, 119, 205));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(178, 191, 255), 1, true),
                BorderFactory.createEmptyBorder(9, 12, 9, 12)));
        return button;
    }

    private void chooseDirectory() {
        JFileChooser chooser = new JFileChooser(Path.of(gameDirectory.getText()).toFile());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Minecraft game folder");
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            gameDirectory.setText(chooser.getSelectedFile().toPath().toString());
        }
    }

    private void updateConfigFromUi() {
        config.username = username.getText().trim();
        config.microsoftClientId = microsoftClientId.getText().trim();
        config.manifestUrl = manifestUrl.getText().trim();
        config.gameDirectory = gameDirectory.getText().trim();
        config.memoryGiB = memory.getValue();
        config.save();
    }

    private void useOfflineName() {
        try {
            updateConfigFromUi();
            session = LauncherSession.offline(config.username);
            status.setText("Offline profile selected: " + session.username() + " (single-player / offline servers only).");
        } catch (Exception error) { showError(error); }
    }

    private void signInMicrosoft() {
        try {
            updateConfigFromUi();
            launch.setEnabled(false);
            status.setText("Starting Microsoft device authorization…");
            WORKERS.submit(() -> {
                try {
                    LauncherSession result = MicrosoftAuth.authenticate(config.microsoftClientId, this::setStatus);
                    session = result;
                    SwingUtilities.invokeLater(() -> {
                        username.setText(result.username());
                        status.setText("Signed in as " + result.username() + ". Session token stays in memory.");
                        launch.setEnabled(true);
                    });
                } catch (Exception error) {
                    SwingUtilities.invokeLater(() -> {
                        status.setText("Microsoft login failed: " + error.getMessage());
                        launch.setEnabled(true);
                    });
                }
            });
        } catch (Exception error) { showError(error); }
    }

    private void installAndLaunch() {
        try {
            updateConfigFromUi();
            if (session == null) session = LauncherSession.offline(config.username);
            LauncherSession selected = session;
            launch.setEnabled(false);
            setStatus("Preparing Minecraft 1.21.11 and Fabric…");
            WORKERS.submit(() -> {
                try {
                    Process process = MinecraftInstaller.installAndLaunch(config, selected, this::setStatus);
                    setStatus("Game process started. Launcher log: " + config.gamePath().resolve("logs/redline-launcher.log"));
                } catch (Exception error) {
                    SwingUtilities.invokeLater(() -> showError(error));
                } finally {
                    SwingUtilities.invokeLater(() -> launch.setEnabled(true));
                }
            });
        } catch (Exception error) { showError(error); }
    }

    private void setStatus(String text) {
        SwingUtilities.invokeLater(() -> status.setText(text == null ? "" : text));
    }

    private void showError(Throwable error) {
        String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        status.setText("Error: " + message);
    }

    private static final class GlassPanel extends JPanel {
        GlassPanel() { setOpaque(false); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g.setPaint(new GradientPaint(0, 0, new Color(28, 38, 55, 248), w, h,
                    new Color(12, 18, 29, 250)));
            g.fillRoundRect(0, 0, w, h, 28, 28);
            g.setPaint(new GradientPaint(0, 0, new Color(178, 211, 255, 75), w, h,
                    new Color(112, 144, 191, 25)));
            g.setStroke(new BasicStroke(1.2f));
            g.drawRoundRect(1, 1, w - 3, h - 3, 26, 26);
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
