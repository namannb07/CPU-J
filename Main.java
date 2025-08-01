import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Stage;
import oshi.SystemInfo;
import oshi.hardware.Baseboard;
import oshi.hardware.CentralProcessor;
import oshi.hardware.ComputerSystem;
import oshi.hardware.GlobalMemory;
import oshi.hardware.GraphicsCard;
import oshi.hardware.HWDiskStore;
import oshi.hardware.NetworkIF;
import oshi.hardware.PowerSource;
import oshi.hardware.Sensors;
import oshi.software.os.OSSession;
import oshi.software.os.OperatingSystem;
import oshi.util.FormatUtil;



public class Main extends Application {
    private final TextFlow textFlow = new TextFlow();
    // Use a modern monospace font for details
    private final Font bodyFont = Font.font("JetBrains Mono", 14);
    private final Font headerFont = Font.font("JetBrains Mono", 20);
    private final SystemInfo si = new SystemInfo();

    private static final String DB_URL = "jdbc:mysql://localhost:3306/system_logs";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "naman";

    // Memory visualization components
    private LineChart<String, Number> memoryChart;
    private XYChart.Series<String, Number> usedMemorySeries;
    private XYChart.Series<String, Number> availableMemorySeries;
    private int timeIndex = 0;
    private final int MAX_DATA_POINTS = 60;
    // Global scheduler for memory updates
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    // Dedicated schedulers for additional visualizations
    private ScheduledExecutorService cpuScheduler;
    private ScheduledExecutorService networkScheduler;
    private ScheduledExecutorService sensorScheduler;
    private ScheduledExecutorService diskScheduler;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        textFlow.setStyle("-fx-padding: 10;");
        ScrollPane scrollPane = new ScrollPane(textFlow);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("""
            -fx-background: #ffffff;
            -fx-border-color: #dddddd;
            -fx-border-radius: 10;
            -fx-background-radius: 10;
            -fx-padding: 20;
        """);

        int buttonWidth = 220;
        int buttonHeight = 40;
        // Detail views
        Button btnOS = createStyledButton("Operating System", buttonWidth, buttonHeight);
        Button btnCPU = createStyledButton("CPU", buttonWidth, buttonHeight);
        Button btnCaches = createStyledButton("Caches", buttonWidth, buttonHeight);
        Button btnMotherboard = createStyledButton("Motherboard", buttonWidth, buttonHeight);
        Button btnMemory = createStyledButton("Memory", buttonWidth, buttonHeight);
        Button btnStorage = createStyledButton("Storage", buttonWidth, buttonHeight);
        Button btnGPU = createStyledButton("Graphics", buttonWidth, buttonHeight);
        Button btnSensors = createStyledButton("Sensors", buttonWidth, buttonHeight);
        Button btnNetwork = createStyledButton("Network Interfaces", buttonWidth, buttonHeight);
        Button btnPower = createStyledButton("Power Sources", buttonWidth, buttonHeight);
        Button btnMemoryChart = createStyledButton("Memory Visualization", buttonWidth, buttonHeight);
        Button btnSystemLog = createStyledButton("Create System Log", buttonWidth, buttonHeight);

        // New visualization buttons
        Button btnCpuVis = createStyledButton("CPU Visualization", buttonWidth, buttonHeight);
        Button btnNetVis = createStyledButton("Network Visualization", buttonWidth, buttonHeight);

        // Set action handlers for detail views
        btnOS.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("OPERATING SYSTEM", () -> printOSInfo(si.getOperatingSystem())); });
        btnCPU.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("CPU", () -> printCPUInfo(si.getHardware().getProcessor())); });
        btnCaches.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("CACHES", () -> printCacheInfo(si.getHardware().getProcessor())); });
        btnMotherboard.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("MOTHERBOARD", () -> printMotherboardInfo(si.getHardware().getComputerSystem())); });
        btnMemory.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("MEMORY", () -> printMemoryInfo(si.getHardware().getMemory())); });
        btnStorage.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("STORAGE", () -> printDiskInfo(si.getHardware().getDiskStores())); });
        btnGPU.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("GRAPHICS", () -> printGPUInfo(si.getHardware().getGraphicsCards())); });
        btnSensors.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("SENSORS", () -> printSensorInfo(si.getHardware().getSensors())); });
        btnNetwork.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("NETWORK INTERFACES", () -> printNetworkInterfaces(si.getHardware().getNetworkIFs())); });
        btnPower.setOnAction(e -> { stopVisualizationSchedulers(); clearAndPrint("POWER SOURCES", () -> printPowerSources(si.getHardware().getPowerSources())); });
        btnMemoryChart.setOnAction(e -> { stopVisualizationSchedulers(); showMemoryVisualization(); });
        btnSystemLog.setOnAction(e -> createSystemLog());

        // Set action handlers for visualizations
        btnCpuVis.setOnAction(e -> showCpuVisualization());
        btnNetVis.setOnAction(e -> showNetworkVisualization());

        // VBox for buttons with a modern card-style design
        VBox buttonBox = new VBox(12, btnOS, btnCPU, btnCaches, btnMotherboard, btnMemory,
                btnStorage, btnGPU, btnSensors, btnNetwork, btnPower, btnMemoryChart,
                btnCpuVis, btnNetVis,btnSystemLog);
        buttonBox.setStyle("""
            -fx-background-color: #ffffff;
            -fx-padding: 20;
            -fx-spacing: 12;
            -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.05), 10, 0.3, 0, 4);
            -fx-background-radius: 12;
        """);
        buttonBox.setPrefWidth(buttonWidth + 40);

        BorderPane root = new BorderPane();
        root.setLeft(buttonBox);
        root.setCenter(scrollPane);
        root.setStyle("""
            -fx-background-color: linear-gradient(to bottom, #f9f9f9, #eaeaea);
        """);

        Scene scene = new Scene(root, 1050, 750);
        stage.setTitle("CPU-J (Created By Naman Bhawsar)");
        stage.setScene(scene);
        stage.show();

        // Initialize memory chart and start memory monitoring
        initializeMemoryChart();
        startMemoryMonitoring();
    }

    @Override
    public void stop() {
        scheduler.shutdownNow();
        stopVisualizationSchedulers();
    }

    private void createSystemLog() {
        stopVisualizationSchedulers();
        textFlow.getChildren().clear();
        printHeader("SYSTEM LOG CREATION");
        
        // Create a new thread for database operations to avoid blocking the UI
        new Thread(() -> {
            try {
                // Collect all system information
                String systemInfo = collectAllSystemInfo();
                
                // Write to database
                boolean success = writeSystemLogToDatabase(systemInfo);
                
                // Update UI with result
                Platform.runLater(() -> {
                    if (success) {
                        println("\nSystem log successfully created and saved to database!");
                        println("Timestamp: " + new Date());
                    } else {
                        println("\nFailed to save system log to database.");
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> println("\nError creating system log: " + e.getMessage()));
            }
        }).start();
    }

    private String collectAllSystemInfo() {
    StringBuilder sb = new StringBuilder();
    
    // Operating System Info
    OperatingSystem os = si.getOperatingSystem();
    sb.append("=== OPERATING SYSTEM ===\n");
    sb.append("OS: ").append(os).append("\n");
    sb.append("Architecture: ").append(System.getProperty("os.arch")).append("\n");
    sb.append("Boot Time: ").append(os.getSystemBootTime()).append("\n");
    sb.append("Uptime: ").append(FormatUtil.formatElapsedSecs(os.getSystemUptime())).append("\n");
    sb.append("Processes: ").append(os.getProcessCount()).append("\n");
    
    // CPU Info
    CentralProcessor processor = si.getHardware().getProcessor();
    sb.append("\n=== CPU ===\n");
    sb.append("Processor: ").append(processor.getProcessorIdentifier().getName()).append("\n");
    sb.append("Cores: ").append(processor.getPhysicalProcessorCount()).append(" physical / ")
      .append(processor.getLogicalProcessorCount()).append(" logical\n");
    
    // Memory Info
    GlobalMemory memory = si.getHardware().getMemory();
    sb.append("\n=== MEMORY ===\n");
    sb.append("Total RAM: ").append(FormatUtil.formatBytes(memory.getTotal())).append("\n");
    sb.append("Available RAM: ").append(FormatUtil.formatBytes(memory.getAvailable())).append("\n");
    
    // Disk Info
    sb.append("\n=== STORAGE ===\n");
    for (HWDiskStore disk : si.getHardware().getDiskStores()) {
        sb.append("Disk: ").append(disk.getModel()).append(" | Size: ")
          .append(FormatUtil.formatBytes(disk.getSize())).append("\n");
    }
    
    // Network Info
    sb.append("\n=== NETWORK ===\n");
    for (NetworkIF nic : si.getHardware().getNetworkIFs()) {
        nic.updateAttributes();
        sb.append("Interface: ").append(nic.getDisplayName()).append("\n");
        sb.append(" MAC: ").append(nic.getMacaddr()).append("\n");
    }
    
    return sb.toString();
}

// Add this method to handle database operations
private boolean writeSystemLogToDatabase(String systemInfo) {
    Connection conn = null;
    try {
        // Load MySQL JDBC driver
        Class.forName("com.mysql.cj.jdbc.Driver");
        
        // Create connection
        conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
        
        // Create table if not exists (you might want to do this separately)
        String createTableSQL = "CREATE TABLE IF NOT EXISTS system_logs (" +
                               "id INT AUTO_INCREMENT PRIMARY KEY, " +
                               "timestamp TIMESTAMP, " +
                               "system_info LONGTEXT)";
        conn.createStatement().execute(createTableSQL);
        
        // Insert log
        String insertSQL = "INSERT INTO system_logs (timestamp, system_info) VALUES (?, ?)";
        PreparedStatement pstmt = conn.prepareStatement(insertSQL);
        pstmt.setTimestamp(1, new Timestamp(System.currentTimeMillis()));
        pstmt.setString(2, systemInfo);
        
        int rowsAffected = pstmt.executeUpdate();
        return rowsAffected > 0;
    } catch (Exception e) {
        e.printStackTrace();
        return false;
    } finally {
        if (conn != null) {
            try {
                conn.close();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}
    
    

    // Stop any running visualization schedulers
    private void stopVisualizationSchedulers() {
        if (cpuScheduler!= null) { cpuScheduler.shutdownNow(); cpuScheduler = null; }
        if (networkScheduler!= null) { networkScheduler.shutdownNow(); networkScheduler = null; }
        if (sensorScheduler!= null) { sensorScheduler.shutdownNow(); sensorScheduler = null; }
        if (diskScheduler!= null) { diskScheduler.shutdownNow(); diskScheduler = null; }
    }

    // ---------------- Memory Visualization ----------------
    private void initializeMemoryChart() {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("Time (s)");
        yAxis.setLabel("Memory (GB)");

        memoryChart = new LineChart<>(xAxis, yAxis);
        memoryChart.setTitle("Memory Usage Over Time");
        memoryChart.setAnimated(false);
        memoryChart.setCreateSymbols(false);
        memoryChart.setStyle("""
            -fx-background-color: transparent;
            -fx-border-color: #dddddd;
            -fx-border-width: 1;
            -fx-border-radius: 8;
        """);

        usedMemorySeries = new XYChart.Series<>();
        availableMemorySeries = new XYChart.Series<>();
        usedMemorySeries.setName("Used Memory");
        availableMemorySeries.setName("Available Memory");
        memoryChart.getData().addAll(usedMemorySeries, availableMemorySeries);
    }

    private void startMemoryMonitoring() {
        scheduler.scheduleAtFixedRate(() -> Platform.runLater(this::updateMemoryData), 0, 1, TimeUnit.SECONDS);
    }

    private void updateMemoryData() {
        GlobalMemory memory = si.getHardware().getMemory();
        long total = memory.getTotal();
        long available = memory.getAvailable();
        long used = total - available;

        double usedGB = used / (1024.0 * 1024 * 1024);
        double availableGB = available / (1024.0 * 1024 * 1024);

        String timePoint = String.valueOf(timeIndex++);
        usedMemorySeries.getData().add(new XYChart.Data<>(timePoint, usedGB));
        availableMemorySeries.getData().add(new XYChart.Data<>(timePoint, availableGB));

        if (usedMemorySeries.getData().size() > MAX_DATA_POINTS) {
            usedMemorySeries.getData().remove(0);
            availableMemorySeries.getData().remove(0);
        }
    }

    private void showMemoryVisualization() {
        textFlow.getChildren().clear();
        printHeader("MEMORY VISUALIZATION");

        VBox contentBox = new VBox(10);
        contentBox.setPadding(new Insets(10));
        contentBox.setStyle("""
            -fx-background-color: #ffffff;
            -fx-background-radius: 8;
            -fx-padding: 15;
            -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 8, 0.3, 0, 2);
        """);

        contentBox.getChildren().add(memoryChart);

        TextFlow memInfoText = new TextFlow();
        GlobalMemory memory = si.getHardware().getMemory();

        Text totalMemText = new Text("Total RAM: " + FormatUtil.formatBytes(memory.getTotal()) + "\n");
        totalMemText.setFill(Color.web("#333"));
        totalMemText.setFont(bodyFont);

        Text usedMemText = new Text("Used RAM: " + FormatUtil.formatBytes(memory.getTotal() - memory.getAvailable()) + "\n");
        usedMemText.setFill(Color.web("#e74c3c"));
        usedMemText.setFont(bodyFont);

        Text availMemText = new Text("Available RAM: " + FormatUtil.formatBytes(memory.getAvailable()) + "\n");
        availMemText.setFill(Color.web("#2ecc71"));
        availMemText.setFont(bodyFont);

        double usagePercent = 100.0 * (memory.getTotal() - memory.getAvailable()) / memory.getTotal();
        Text percentText = new Text(String.format("Memory Usage: %.1f%%\n", usagePercent));
        percentText.setFill(Color.web("#333"));
        percentText.setFont(bodyFont);

        memInfoText.getChildren().addAll(totalMemText, usedMemText, availMemText, percentText);
        contentBox.getChildren().add(memInfoText);

        textFlow.getChildren().add(contentBox);

        Text explanationText = new Text("\nThis chart shows real-time memory usage data updated every second. " +
                "The red line represents used memory, and the green line represents available memory.\n");
        explanationText.setFill(Color.web("#555"));
        explanationText.setFont(bodyFont);
        textFlow.getChildren().add(explanationText);
    }

    // ---------------- CPU Visualization ----------------
    private void showCpuVisualization() {
        stopVisualizationSchedulers();
        textFlow.getChildren().clear();
        printHeader("CPU VISUALIZATION");

        VBox contentBox = new VBox(10);
        contentBox.setPadding(new Insets(10));
        contentBox.setStyle("""
            -fx-background-color: #ffffff;
            -fx-background-radius: 8;
            -fx-padding: 15;
            -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 8, 0.3, 0, 2);
        """);

        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("Time (s)");
        yAxis.setLabel("CPU Load (%)");

        LineChart<String, Number> cpuChart = new LineChart<>(xAxis, yAxis);
        cpuChart.setTitle("CPU Load per Core");
        cpuChart.setAnimated(false);
        cpuChart.setCreateSymbols(false);

        CentralProcessor processor = si.getHardware().getProcessor();
        int coreCount = processor.getLogicalProcessorCount();
        XYChart.Series<String, Number>[] series = new XYChart.Series[coreCount];
        for (int i = 0; i < coreCount; i++) {
            series[i] = new XYChart.Series<>();
            series[i].setName("Core " + i);
            cpuChart.getData().add(series[i]);
        }
        // Initialize previous tick data for each core
        long[][] prevTicks = processor.getProcessorCpuLoadTicks();

contentBox.getChildren().add(cpuChart);
textFlow.getChildren().add(contentBox);

final int[] localTimeIndex = {0};
final long[][][] prevTicksHolder = {prevTicks}; // Declare as final array holder
cpuScheduler = Executors.newScheduledThreadPool(1);
cpuScheduler.scheduleAtFixedRate(() -> {
    double[] loads = processor.getProcessorCpuLoadBetweenTicks(prevTicksHolder[0]);
    prevTicksHolder[0] = processor.getProcessorCpuLoadTicks(); // Modify the holder
    Platform.runLater(() -> {
        String timeLabel = String.valueOf(localTimeIndex[0]);
        localTimeIndex[0]++;
        for (int i = 0; i < coreCount; i++) {
            series[i].getData().add(new XYChart.Data<>(timeLabel, loads[i] * 100));
            if (series[i].getData().size() > MAX_DATA_POINTS) {
                series[i].getData().remove(0);
            }
        }
    });
}, 0, 1, TimeUnit.SECONDS);
}

    // ---------------- Network Visualization ----------------
    private void showNetworkVisualization() {
        stopVisualizationSchedulers();
        textFlow.getChildren().clear();
        printHeader("NETWORK VISUALIZATION");

        VBox contentBox = new VBox(10);
        contentBox.setPadding(new Insets(10));
        contentBox.setStyle("""
            -fx-background-color: #ffffff;
            -fx-background-radius: 8;
            -fx-padding: 15;
            -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 8, 0.3, 0, 2);
        """);

        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("Time (s)");
        yAxis.setLabel("Bytes/sec");

        LineChart<String, Number> netChart = new LineChart<>(xAxis, yAxis);
        netChart.setTitle("Network Throughput");
        netChart.setAnimated(false);
        netChart.setCreateSymbols(false);

        XYChart.Series<String, Number> sentSeries = new XYChart.Series<>();
        sentSeries.setName("Bytes Sent");
        XYChart.Series<String, Number> recvSeries = new XYChart.Series<>();
        recvSeries.setName("Bytes Received");
        netChart.getData().addAll(sentSeries, recvSeries);

        List<NetworkIF> networks = si.getHardware().getNetworkIFs();
        if (networks.isEmpty()) {
            println("No network interfaces found.");
            return;
        }
        // Use first interface for visualization
        NetworkIF networkIF = networks.get(0);
        networkIF.updateAttributes();
        long[] previous = { networkIF.getBytesSent(), networkIF.getBytesRecv() };

        contentBox.getChildren().add(netChart);
        textFlow.getChildren().add(contentBox);

        final int[] localTimeIndex = {0};
        networkScheduler = Executors.newScheduledThreadPool(1);
        networkScheduler.scheduleAtFixedRate(() -> {
            networkIF.updateAttributes();
            long currentSent = networkIF.getBytesSent();
            long currentRecv = networkIF.getBytesRecv();
            long deltaSent = currentSent - previous[0];
            long deltaRecv = currentRecv - previous[1];
            previous[0] = currentSent;
            previous[1] = currentRecv;
            Platform.runLater(() -> {
                String timeLabel = String.valueOf(localTimeIndex[0]);
                localTimeIndex[0]++;
                sentSeries.getData().add(new XYChart.Data<>(timeLabel, deltaSent));
                recvSeries.getData().add(new XYChart.Data<>(timeLabel, deltaRecv));
                if (sentSeries.getData().size() > MAX_DATA_POINTS) {
                    sentSeries.getData().remove(0);
                    recvSeries.getData().remove(0);
                }
            });
        }, 0, 1, TimeUnit.SECONDS);
    }
   

    // ---------------- Helper Methods for Details ----------------
    private Button createStyledButton(String text, int width, int height) {
        Button button = new Button(text);
        button.setPrefSize(width, height);
        button.setStyle("""
            -fx-background-color: linear-gradient(to right, #4A90E2, #007AFF);
            -fx-text-fill: white;
            -fx-font-size: 14px;
            -fx-font-family: 'Consolas';
            -fx-background-radius: 10;
            -fx-cursor: hand;
            -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 4, 0.3, 0, 1);
        """);
        button.setOnMouseEntered(e -> button.setStyle(button.getStyle().replace("#4A90E2", "#357ABD")));
        button.setOnMouseExited(e -> button.setStyle(button.getStyle().replace("#357ABD", "#4A90E2")));
        return button;
    }

    private void clearAndPrint(String header, Runnable printer) {
        textFlow.getChildren().clear();
        printHeader(header);
        printer.run();
    }

    private void printHeader(String title) {
        Text header = new Text("\n=== " + title + " ===\n\n");
        header.setFill(Color.web("#2C3E50"));
        header.setFont(headerFont);
        textFlow.getChildren().add(header);
    }

    private void println(String s) {
        Text line = new Text(s + "\n");
        line.setFill(Color.web("#333"));
        line.setFont(bodyFont);
        textFlow.getChildren().add(line);
    }

    private void printOSInfo(OperatingSystem os) {
        println("OS: " + os);
        println("Architecture: " + System.getProperty("os.arch"));
        println("Boot Time: " + os.getSystemBootTime());
        println("Uptime: " + FormatUtil.formatElapsedSecs(os.getSystemUptime()));
        println("Processes: " + os.getProcessCount());
        for (OSSession user : os.getSessions()) {
            println("User: " + user);
        }
    }

    private void printCPUInfo(CentralProcessor processor) {
        println("Processor: " + processor.getProcessorIdentifier().getName());
        println("Identifier: " + processor.getProcessorIdentifier().getIdentifier());
        println("Cores: " + processor.getPhysicalProcessorCount() + " physical / " +
                processor.getLogicalProcessorCount() + " logical");
        println("Max Frequency: " + FormatUtil.formatHertz(processor.getMaxFreq()));

        long[] freqs = processor.getCurrentFreq();
        for (int i = 0; i < freqs.length; i++) {
            println(" Core " + i + " Frequency: " + FormatUtil.formatHertz(freqs[i]));
        }
        long[][] prevTicks = processor.getProcessorCpuLoadTicks();
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        double[] load = processor.getProcessorCpuLoadBetweenTicks(prevTicks);
        for (int i = 0; i < load.length; i++) {
            println(String.format(" Core %d Load: %.1f%%", i, load[i] * 100));
        }
    }

    private void printCacheInfo(CentralProcessor processor) {
        println("Vendor Frequency: " + FormatUtil.formatHertz(processor.getProcessorIdentifier().getVendorFreq()));
    }

    private void printMotherboardInfo(ComputerSystem cs) {
        Baseboard bb = cs.getBaseboard();
        println("Manufacturer: " + cs.getManufacturer());
        println("Model: " + cs.getModel());
        println("Serial: " + cs.getSerialNumber());
        println("Baseboard: " + bb.getManufacturer() + " " + bb.getModel());
    }

    private void printMemoryInfo(GlobalMemory memory) {
        println("Total RAM: " + FormatUtil.formatBytes(memory.getTotal()));
        println("Available RAM: " + FormatUtil.formatBytes(memory.getAvailable()));
        println("Used RAM: " + FormatUtil.formatBytes(memory.getTotal() - memory.getAvailable()));
        println(String.format("Memory Usage: %.1f%%", 100.0 * (memory.getTotal() - memory.getAvailable()) / memory.getTotal()));
        println("Swap Total: " + FormatUtil.formatBytes(memory.getVirtualMemory().getSwapTotal()));
        println("Swap Used: " + FormatUtil.formatBytes(memory.getVirtualMemory().getSwapUsed()));
    }

    private void printDiskInfo(List<HWDiskStore> disks) {
        for (HWDiskStore disk : disks) {
            println("Disk: " + disk.getModel() + " | Size: " + FormatUtil.formatBytes(disk.getSize()));
            println(" Reads: " + disk.getReads() + " | Writes: " + disk.getWrites());
            disk.getPartitions().forEach(part -> println("  Partition: " + part.getMountPoint() + " - " + part.getName()));
        }
    }

    private void printGPUInfo(List<GraphicsCard> gpus) {
        for (GraphicsCard gpu : gpus) {
            println("GPU: " + gpu.getName());
            println("Vendor: " + gpu.getVendor());
            println("VRAM: " + FormatUtil.formatBytes(gpu.getVRam()));
        }
    }

    private void printSensorInfo(Sensors sensors) {
        println("Temperature: " + sensors.getCpuTemperature() + " °C");
        println("Voltage: " + sensors.getCpuVoltage() + " V");
        println("Fan Speeds: " + Arrays.toString(sensors.getFanSpeeds()));
    }

    private void printNetworkInterfaces(List<NetworkIF> nics) {
        for (NetworkIF nic : nics) {
            nic.updateAttributes();
            println("Interface: " + nic.getDisplayName());
            println(" MAC: " + nic.getMacaddr());
            println(" IPv4: " + Arrays.toString(nic.getIPv4addr()));
            println(" IPv6: " + Arrays.toString(nic.getIPv6addr()));
            println(" Sent: " + nic.getBytesSent() + " | Received: " + nic.getBytesRecv());
        }
    }

    private void printPowerSources(List<PowerSource> ps) {
        for (PowerSource p : ps) {
            println("Name: " + p.getName());
            println(String.format("Remaining: %.1f%%", p.getRemainingCapacityPercent() * 100));
            println("Charging: " + p.isCharging());
        }
    }
}