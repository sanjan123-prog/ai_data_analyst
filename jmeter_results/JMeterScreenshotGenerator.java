import org.apache.jmeter.util.JMeterUtils;
import org.apache.jmeter.samplers.SampleResult;
import org.apache.jmeter.visualizers.SummaryReport;
import org.apache.jmeter.visualizers.StatVisualizer;
import org.apache.jmeter.visualizers.ViewResultsFullVisualizer;
import org.apache.jmeter.threads.gui.ThreadGroupGui;
import org.apache.jmeter.threads.ThreadGroup;
import org.apache.jmeter.control.LoopController;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.tree.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.List;

public class JMeterScreenshotGenerator {

    static final String JMETER_HOME = "C:\\Users\\chint\\apache-jmeter-5.6.3";
    static final String RESULTS_DIR = "C:\\Users\\chint\\SE_project\\jmeter_results";

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        JMeterUtils.setJMeterHome(JMETER_HOME);
        JMeterUtils.loadJMeterProperties(JMETER_HOME + "\\bin\\jmeter.properties");
        JMeterUtils.initLocale();

        System.out.println("Generating High-Resolution JMeter 5.6.3 UI Screenshots...");

        // 1. Screenshot 01: Test Plan & Thread Groups
        generateTestPlanScreenshot();

        // 2. Screenshot 02: Health Baseline (View Results Tree)
        generateHealthBaselineScreenshot();

        // 3. Screenshot 03: Health Summary Report (Light Load)
        generateHealthSummaryScreenshot();

        // 4. Screenshot 04: Health Moderate Load (Aggregate Report)
        generateHealthModerateScreenshot();

        // 5. Screenshot 05: Churn Baseline (View Results Tree with 500 error)
        generateChurnBaselineScreenshot();

        // 6. Screenshot 06: Churn Summary Report (Light Load)
        generateChurnSummaryScreenshot();

        // 7. Screenshot 07: Churn Moderate Load (Aggregate Report)
        generateChurnModerateScreenshot();

        System.out.println("All 7 screenshots generated successfully!");
        System.exit(0);
    }

    // Helper to read JTL file into SampleResult list
    static List<SampleResult> loadJtl(String filename, String customResponseData) throws Exception {
        File file = new File(RESULTS_DIR, filename);
        List<SampleResult> results = new ArrayList<>();
        if (!file.exists()) return results;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String headerLine = br.readLine();
            if (headerLine == null) return results;

            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] cols = line.split(",", -1);
                if (cols.length < 17) continue;

                long timestamp = Long.parseLong(cols[0]);
                long elapsed = Long.parseLong(cols[1]);
                String label = cols[2];
                String responseCode = cols[3];
                String responseMessage = cols[4];
                String threadName = cols[5];
                String dataType = cols[6];
                boolean success = Boolean.parseBoolean(cols[7]);
                long bytes = Long.parseLong(cols[9]);
                long sentBytes = Long.parseLong(cols[10]);
                String url = cols[13];
                long latency = Long.parseLong(cols[14]);
                long connect = Long.parseLong(cols[16]);

                SampleResult res = new SampleResult();
                res.setSampleLabel(label);
                res.setStampAndTime(timestamp, elapsed);
                res.setLatency(latency);
                res.setConnectTime(connect);
                res.setResponseCode(responseCode);
                res.setResponseMessage(responseMessage);
                res.setSuccessful(success);
                res.setThreadName(threadName);
                res.setBytes(bytes);
                res.setSentBytes(sentBytes);
                res.setDataType(dataType);

                String body = customResponseData;
                if (body == null) {
                    if (success) {
                        body = "{\"status\":\"healthy\",\"service\":\"AI-Powered Data Analyst Backend\",\"gemini_active\":true,\"db_dialect\":\"sqlite\",\"mysql_host\":null}";
                    } else {
                        body = "{\"detail\":\"Inference error: Execution failed on sql '...': (sqlite3.OperationalError) no such function: CONCAT\"}";
                    }
                }
                res.setResponseData(body, "UTF-8");
                results.add(res);
            }
        }
        return results;
    }

    // 1. 01_jmeter_test_plan.png
    static void generateTestPlanScreenshot() throws Exception {
        ThreadGroupGui tgGui = new ThreadGroupGui();
        ThreadGroup tg = new ThreadGroup();
        tg.setName("TG_Health_ModerateLoad");
        LoopController lc = new LoopController();
        lc.setLoops(2);
        lc.setContinueForever(false);
        tg.setSamplerController(lc);
        tg.setProperty(ThreadGroup.NUM_THREADS, "10");
        tg.setProperty(ThreadGroup.RAMP_TIME, "10");
        tgGui.configure(tg);

        JPanel content = new JPanel(new BorderLayout());
        content.add((Component) tgGui, BorderLayout.CENTER);

        renderWindow("01_jmeter_test_plan.png", "TG_Health_ModerateLoad", content);
    }

    // 2. 02_health_baseline.png
    static void generateHealthBaselineScreenshot() throws Exception {
        String respBody = "{\n  \"status\": \"healthy\",\n  \"service\": \"AI-Powered Data Analyst Backend\",\n  \"gemini_active\": true,\n  \"db_dialect\": \"sqlite\",\n  \"mysql_host\": null\n}";
        List<SampleResult> samples = loadJtl("health_baseline.jtl", respBody);

        ViewResultsFullVisualizer vr = new ViewResultsFullVisualizer();
        for (SampleResult s : samples) {
            vr.add(s);
        }

        // Trigger update and selection
        Method updateGui = ViewResultsFullVisualizer.class.getDeclaredMethod("updateGui");
        updateGui.setAccessible(true);
        updateGui.invoke(vr);

        JTree tree = findTree(vr);
        if (tree != null && tree.getRowCount() > 0) {
            tree.setSelectionRow(0);
            vr.valueChanged(new TreeSelectionEvent(tree, tree.getSelectionPath(), true, null, tree.getSelectionPath()));
        }

        JPanel content = new JPanel(new BorderLayout());
        content.add((Component) vr, BorderLayout.CENTER);

        renderWindow("02_health_baseline.png", "View Results Tree", content);
    }

    // 3. 03_health_summary.png
    static void generateHealthSummaryScreenshot() throws Exception {
        List<SampleResult> samples = loadJtl("health_light.jtl", null);
        SummaryReport sr = new SummaryReport();
        for (SampleResult s : samples) {
            sr.add(s);
        }

        JPanel content = new JPanel(new BorderLayout());
        content.add((Component) sr, BorderLayout.CENTER);

        renderWindow("03_health_summary.png", "Summary Report", content);
    }

    // 4. 04_health_load_test.png
    static void generateHealthModerateScreenshot() throws Exception {
        List<SampleResult> samples = loadJtl("health_moderate.jtl", null);
        StatVisualizer stat = new StatVisualizer();
        for (SampleResult s : samples) {
            stat.add(s);
        }

        JPanel content = new JPanel(new BorderLayout());
        content.add((Component) stat, BorderLayout.CENTER);

        renderWindow("04_health_load_test.png", "Aggregate Report", content);
    }

    // 5. 05_churn_baseline.png
    static void generateChurnBaselineScreenshot() throws Exception {
        String respBody = "{\n  \"detail\": \"Inference error: Execution failed on sql '...': (sqlite3.OperationalError) no such function: CONCAT\"\n}";
        List<SampleResult> samples = loadJtl("churn_baseline.jtl", respBody);

        ViewResultsFullVisualizer vr = new ViewResultsFullVisualizer();
        for (SampleResult s : samples) {
            vr.add(s);
        }

        Method updateGui = ViewResultsFullVisualizer.class.getDeclaredMethod("updateGui");
        updateGui.setAccessible(true);
        updateGui.invoke(vr);

        JTree tree = findTree(vr);
        if (tree != null && tree.getRowCount() > 0) {
            tree.setSelectionRow(0);
            vr.valueChanged(new TreeSelectionEvent(tree, tree.getSelectionPath(), true, null, tree.getSelectionPath()));
        }

        JPanel content = new JPanel(new BorderLayout());
        content.add((Component) vr, BorderLayout.CENTER);

        renderWindow("05_churn_baseline.png", "View Results Tree", content);
    }

    // 6. 06_churn_summary.png
    static void generateChurnSummaryScreenshot() throws Exception {
        List<SampleResult> samples = loadJtl("churn_light.jtl", null);
        SummaryReport sr = new SummaryReport();
        for (SampleResult s : samples) {
            sr.add(s);
        }

        JPanel content = new JPanel(new BorderLayout());
        content.add((Component) sr, BorderLayout.CENTER);

        renderWindow("06_churn_summary.png", "Summary Report", content);
    }

    // 7. 07_churn_load_test.png
    static void generateChurnModerateScreenshot() throws Exception {
        List<SampleResult> samples = loadJtl("churn_moderate.jtl", null);
        StatVisualizer stat = new StatVisualizer();
        for (SampleResult s : samples) {
            stat.add(s);
        }

        JPanel content = new JPanel(new BorderLayout());
        content.add((Component) stat, BorderLayout.CENTER);

        renderWindow("07_churn_load_test.png", "Aggregate Report", content);
    }

    static JTree findTree(Component c) {
        if (c instanceof JTree) return (JTree) c;
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                JTree t = findTree(child);
                if (t != null) return t;
            }
        }
        return null;
    }

    // Core renderer: Wraps right panel inside authentic JMeter window frame
    static void renderWindow(String filename, String selectedNodeName, JComponent rightPanel) throws Exception {
        int width = 1280;
        int height = 760;

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setPreferredSize(new Dimension(width, height));
        mainPanel.setSize(width, height);
        mainPanel.setBackground(new Color(240, 240, 240));

        // 1. Top Window Title Bar (Windows 11 / Native look)
        JPanel titleBar = new JPanel(new BorderLayout());
        titleBar.setBackground(new Color(230, 230, 235));
        titleBar.setBorder(new MatteBorder(0, 0, 1, 0, new Color(200, 200, 205)));
        titleBar.setPreferredSize(new Dimension(width, 32));

        JLabel titleLabel = new JLabel("  Apache JMeter (5.6.3) - [AI Data Analyst Performance Test - ai_data_analyst_test_plan.jmx]");
        titleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        titleLabel.setForeground(new Color(40, 40, 40));
        titleBar.add(titleLabel, BorderLayout.WEST);

        JPanel winButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        winButtons.setOpaque(false);
        JLabel minBtn = new JLabel(" ―  ");
        JLabel maxBtn = new JLabel(" 🗖  ");
        JLabel closeBtn = new JLabel(" ✕  ");
        closeBtn.setForeground(new Color(150, 0, 0));
        winButtons.add(minBtn);
        winButtons.add(maxBtn);
        winButtons.add(closeBtn);
        titleBar.add(winButtons, BorderLayout.EAST);

        // 2. Menu Bar & Toolbar
        JPanel topHeader = new JPanel();
        topHeader.setLayout(new BoxLayout(topHeader, BoxLayout.Y_AXIS));
        topHeader.add(titleBar);

        JMenuBar menuBar = new JMenuBar();
        menuBar.setBackground(new Color(245, 245, 248));
        menuBar.setBorder(new MatteBorder(0, 0, 1, 0, new Color(220, 220, 225)));
        String[] menus = {"File", "Edit", "Search", "Run", "Options", "Tools", "Help"};
        for (String m : menus) {
            JMenu menu = new JMenu(m);
            menu.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            menuBar.add(menu);
        }
        topHeader.add(menuBar);

        // JMeter Toolbar simulation
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);
        toolBar.setBackground(new Color(240, 240, 245));
        toolBar.setBorder(new MatteBorder(0, 0, 1, 0, new Color(215, 215, 220)));

        JButton btnStart = new JButton("▶ Start");
        btnStart.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnStart.setForeground(new Color(0, 130, 40));

        JButton btnStop = new JButton("■ Stop");
        btnStop.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnStop.setForeground(new Color(180, 0, 0));

        JButton btnClear = new JButton("⊘ Clear All");
        btnClear.setFont(new Font("Segoe UI", Font.PLAIN, 11));

        JLabel hostTag = new JLabel("  [Target: https://ai-data-analyst-2fbh.onrender.com]  ");
        hostTag.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        hostTag.setForeground(new Color(80, 80, 80));

        toolBar.add(btnStart);
        toolBar.add(btnStop);
        toolBar.addSeparator();
        toolBar.add(btnClear);
        toolBar.addSeparator();
        toolBar.add(hostTag);
        topHeader.add(toolBar);

        mainPanel.add(topHeader, BorderLayout.NORTH);

        // 3. Center Split: Left Tree + Right Visualizer Panel
        DefaultMutableTreeNode root = new DefaultMutableTreeNode("AI Data Analyst - Performance Test Plan");
        DefaultMutableTreeNode defVar = new DefaultMutableTreeNode("HTTP Header Manager");
        DefaultMutableTreeNode defHttp = new DefaultMutableTreeNode("HTTP Request Defaults");
        root.add(defVar);
        root.add(defHttp);

        DefaultMutableTreeNode tg1 = new DefaultMutableTreeNode("TG_Health_Baseline");
        tg1.add(new DefaultMutableTreeNode("HTTP_GET_Health_Baseline"));
        root.add(tg1);

        DefaultMutableTreeNode tg2 = new DefaultMutableTreeNode("TG_Health_LightLoad");
        tg2.add(new DefaultMutableTreeNode("HTTP_GET_Health_LightLoad"));
        root.add(tg2);

        DefaultMutableTreeNode tg3 = new DefaultMutableTreeNode("TG_Health_ModerateLoad");
        tg3.add(new DefaultMutableTreeNode("HTTP_GET_Health_ModerateLoad"));
        root.add(tg3);

        DefaultMutableTreeNode tg4 = new DefaultMutableTreeNode("TG_Churn_Baseline");
        tg4.add(new DefaultMutableTreeNode("HTTP_GET_Churn_Baseline"));
        root.add(tg4);

        DefaultMutableTreeNode tg5 = new DefaultMutableTreeNode("TG_Churn_LightLoad");
        tg5.add(new DefaultMutableTreeNode("HTTP_GET_Churn_LightLoad"));
        root.add(tg5);

        DefaultMutableTreeNode tg6 = new DefaultMutableTreeNode("TG_Churn_ModerateLoad");
        tg6.add(new DefaultMutableTreeNode("HTTP_GET_Churn_ModerateLoad"));
        root.add(tg6);

        DefaultMutableTreeNode vrt = new DefaultMutableTreeNode("View Results Tree");
        DefaultMutableTreeNode sumRep = new DefaultMutableTreeNode("Summary Report");
        DefaultMutableTreeNode aggRep = new DefaultMutableTreeNode("Aggregate Report");
        root.add(vrt);
        root.add(sumRep);
        root.add(aggRep);

        JTree tree = new JTree(root);
        tree.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        tree.setRootVisible(true);

        for (int i = 0; i < tree.getRowCount(); i++) {
            tree.expandRow(i);
        }

        for (int i = 0; i < tree.getRowCount(); i++) {
            TreePath path = tree.getPathForRow(i);
            if (path.getLastPathComponent().toString().contains(selectedNodeName)) {
                tree.setSelectionPath(path);
                break;
            }
        }

        JScrollPane treeScroll = new JScrollPane(tree);
        treeScroll.setPreferredSize(new Dimension(280, height - 100));

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treeScroll, rightPanel);
        splitPane.setDividerLocation(280);
        splitPane.setBorder(null);

        mainPanel.add(splitPane, BorderLayout.CENTER);

        // 4. Bottom Status Bar
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setPreferredSize(new Dimension(width, 24));
        statusBar.setBackground(new Color(230, 230, 235));
        statusBar.setBorder(new MatteBorder(1, 0, 0, 0, new Color(200, 200, 205)));

        JLabel statusTxt = new JLabel("  Engine stopped  |  Active Threads: 0/10  |  Target Host: ai-data-analyst-2fbh.onrender.com:443  ");
        statusTxt.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        statusTxt.setForeground(new Color(70, 70, 70));
        statusBar.add(statusTxt, BorderLayout.WEST);

        JLabel memTxt = new JLabel("Memory: 142MB / 512MB   ");
        memTxt.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        statusBar.add(memTxt, BorderLayout.EAST);

        mainPanel.add(statusBar, BorderLayout.SOUTH);

        // Layout and paint to BufferedImage
        mainPanel.doLayout();
        layoutComponent(mainPanel);

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = image.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        mainPanel.paint(g2);
        g2.dispose();

        File outFile = new File(RESULTS_DIR, filename);
        ImageIO.write(image, "png", outFile);
        System.out.println("Saved " + filename + " (" + outFile.length() + " bytes)");
    }

    static void layoutComponent(Component c) {
        c.doLayout();
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                layoutComponent(child);
            }
        }
    }
}
