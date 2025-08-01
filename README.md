# CPU-J — JavaFX System Information Utility

**CPU-J** is a JavaFX-based desktop application that provides detailed real-time system information, similar to CPU-Z.  
It uses the **[OSHI](https://github.com/oshi/oshi)** (Operating System and Hardware Information) library to retrieve and display CPU, memory, storage, network, GPU, and sensor details in an intuitive, modern graphical interface.

---

## 🚀 Features

- **CPU Information**
  - Name, vendor, architecture, base clock, core/thread count
  - Per-core usage statistics
- **Memory (RAM)**
  - Total, used, free memory
  - Usage percentage
- **Storage**
  - Drive model, capacity, available space
- **Network**
  - Interface names, IP addresses, MAC addresses, speeds
- **GPU**
  - GPU name, vendor, VRAM size
- **Sensors**
  - CPU temperature
  - Fan speeds
- **Power Sources**
  - Battery charge, capacity, status
- **Modes**
  - **Auto-refresh mode**: Real-time updates
  - **Manual mode**: Refresh data only when clicking the corresponding button
- **Visually appealing UI**
  - Modern design with clean buttons and organized layout

---

## 🛠️ Technology Stack

- **JavaFX** — For the GUI
- **OSHI** — For hardware and system information
- **Java 17+** — Core language
- **Maven/Gradle** — Dependency management

---

## 📦 Installation & Setup

### Prerequisites
- **Java 17** or later
- **Maven** (or Gradle) installed

### Clone the repository
```bash
git clone https://github.com/yourusername/cpu-j.git
cd cpu-j
