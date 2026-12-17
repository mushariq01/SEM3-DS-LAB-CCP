import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Scanner;

/**
 * CLI interface for the Smart Parking Lot Management and Queue Simulator.
 * Interacts only through ParkingSystem service methods and read-only snapshots.
 */
public class SmartParkingCLI {

    private final ParkingSystem system = new ParkingSystem();
    private final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        new SmartParkingCLI().run();
    }

    public void run() {
        printBanner();
        showDashboard();

        while (true) {
            printMenu();
            String choice = readLine("Select an option (0-8): ");
            if (choice == null) {
                System.out.println("\nInput stream closed. Exiting safely.");
                break;
            }
            choice = choice.trim();

            switch (choice) {
                case "1":
                    showDashboard();
                    break;
                case "2":
                    handleRegister();
                    break;
                case "3":
                    handleSearch();
                    break;
                case "4":
                    handleCheckout();
                    break;
                case "5":
                    handleUndo();
                    break;
                case "6":
                    showWaitingQueue();
                    break;
                case "7":
                    handleHistoryMenu();
                    break;
                case "8":
                    showDataStructuresVisualizer();
                    break;
                case "0":
                    System.out.println("Exiting Smart Parking Lot Simulator. Goodbye!");
                    return;
                default:
                    System.out.println("[!] Invalid choice. Please enter a number from 0 to 8.");
                    break;
            }
        }
    }

    private void printBanner() {
        System.out.println("=========================================================================");
        System.out.println("          SMART PARKING LOT MANAGEMENT AND QUEUE SIMULATOR (CLI)         ");
        System.out.println("=========================================================================");
        System.out.println("Rates: Bike = Rs. 20/hr | Car = Rs. 50/hr | Truck = Rs. 80/hr (min 1 hr)");
        System.out.println("Capacity: 20 Slots (4x5 Grid) | 20 Waiting Queue | 50 Undo Stack Records");
    }

    private void printMenu() {
        System.out.println();
        System.out.println("------------------------------- MAIN MENU -------------------------------");
        System.out.println("  1. Dashboard (4x5 Parking Grid & Live Stats)");
        System.out.println("  2. Register Vehicle");
        System.out.println("  3. Search Active Vehicle");
        System.out.println("  4. Checkout Vehicle & Calculate Fee");
        System.out.println("  5. Undo Last Registration");
        System.out.println("  6. View Waiting Queue (FIFO)");
        System.out.println("  7. Parking History (View / Search / Delete)");
        System.out.println("  8. Data Structures Visualizer & Activity Log");
        System.out.println("  0. Exit");
        System.out.println("-------------------------------------------------------------------------");
    }

    private void showDashboard() {
        System.out.println();
        System.out.println("=============================== DASHBOARD ===============================");
        System.out.printf(
                "Occupied: %d/%d | Free: %d | Waiting: %d/%d | Check-Ins: %d | Check-Outs: %d | Revenue: Rs. %d%n",
                system.getOccupiedSlotCount(),
                ParkingSystem.SLOT_COUNT,
                system.getFreeSlotCount(),
                system.getWaitingCount(),
                ParkingSystem.QUEUE_CAPACITY,
                system.getTotalCheckIns(),
                system.getTotalCheckOuts(),
                system.getTotalRevenueRs());
        System.out.println("-------------------------------------------------------------------------");

        Object[] slots = system.getSlotSnapshot();
        for (int row = 0; row < ParkingSystem.GRID_ROWS; row++) {
            StringBuilder line = new StringBuilder();
            for (int col = 0; col < ParkingSystem.GRID_COLS; col++) {
                int idx = row * ParkingSystem.GRID_COLS + col;
                ParkingSystem.Vehicle v = (ParkingSystem.Vehicle) slots[idx];
                String cellText;
                if (v == null) {
                    cellText = String.format("[%02d EMPTY]", idx + 1);
                } else {
                    String shortType = v.type.getLabel().substring(0, 1);
                    cellText = String.format("[%02d %s(%s)]", idx + 1, truncate(v.plate, 8), shortType);
                }
                line.append(String.format("%-15s", cellText));
            }
            System.out.println(line.toString().trim());
        }
        System.out.println("=========================================================================");
    }

    private void handleRegister() {
        System.out.println("\n--- Vehicle Registration ---");
        String plate = readLine("Enter registration plate (e.g., ABC-123): ");
        if (plate == null) {
            return;
        }
        System.out.println("Vehicle Type: [1] Bike (Rs. 20/hr)  [2] Car (Rs. 50/hr)  [3] Truck (Rs. 80/hr)");
        String typeRaw = readLine("Select type (1/2/3 or name): ");
        if (typeRaw == null) {
            return;
        }
        ParkingSystem.VehicleType type = ParkingSystem.VehicleType.fromInput(typeRaw);
        ParkingSystem.OperationResult result = system.registerVehicle(plate, type);
        printResult(result);
    }

    private void handleSearch() {
        System.out.println("\n--- Search Active Vehicle ---");
        String plate = readLine("Enter registration plate to search: ");
        if (plate == null) {
            return;
        }
        ParkingSystem.SearchResult res = system.searchVehicle(plate);
        if (!res.found) {
            System.out.println("[INFO] Vehicle " + ParkingSystem.normalizePlate(plate)
                    + " is not currently parked or in the waiting queue.");
            return;
        }
        String location = res.parked
                ? ("Parked in Slot #" + res.positionNumber)
                : ("Waiting Queue Position #" + res.positionNumber);
        System.out.println("[FOUND] " + res.vehicle.plate + " | Type: " + res.vehicle.type.getLabel()
                + " | Reg ID: #" + res.vehicle.registrationId);
        System.out.println("        Location: " + location
                + " | Arrived: " + res.vehicle.arrivalTime.format(ParkingSystem.TIME_FMT));
        System.out.println("        Elapsed: " + res.elapsedMinutes
                + " min | Current Estimated Fee: Rs. " + res.estimatedFeeRs);
    }

    private void handleCheckout() {
        System.out.println("\n--- Vehicle Checkout & Billing ---");
        String plate = readLine("Enter registration plate to check out: ");
        if (plate == null) {
            return;
        }
        String demoRaw = readLine("Optional demo minutes (press Enter to use live elapsed time): ");
        if (demoRaw == null) {
            return;
        }
        Long demoMinutes = null;
        String trimmedDemo = demoRaw.trim();
        if (!trimmedDemo.isEmpty()) {
            try {
                demoMinutes = Long.parseLong(trimmedDemo);
            } catch (NumberFormatException e) {
                System.out.println("[ERROR] Invalid number for demo minutes. Checkout cancelled.");
                return;
            }
        }

        ParkingSystem.OperationResult result = system.checkoutVehicle(plate, demoMinutes);
        printResult(result);
    }

    private void handleUndo() {
        System.out.println("\n--- Undo Last Registration ---");
        ParkingSystem.OperationResult result = system.undoLastRegistration();
        printResult(result);
    }

    private void showWaitingQueue() {
        System.out.println("\n--- Waiting Queue (FIFO Order) ---");
        Object[] queued = system.getQueueLogicalSnapshot();
        if (queued.length == 0) {
            System.out.println("Waiting queue is currently empty (0/" + ParkingSystem.QUEUE_CAPACITY + ").");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        System.out.printf("Waiting vehicles: %d/%d%n", queued.length, ParkingSystem.QUEUE_CAPACITY);
        System.out.println("Pos | Reg# | Plate           | Type  | Arrival Time        | Waiting (min)");
        System.out.println("----+------+-----------------+-------+---------------------+--------------");
        for (int i = 0; i < queued.length; i++) {
            ParkingSystem.Vehicle v = (ParkingSystem.Vehicle) queued[i];
            long waitMins = Math.max(0L, Duration.between(v.arrivalTime, now).toMinutes());
            System.out.printf("%-3d | #%-3d | %-15s | %-5s | %-19s | %d%n",
                    i + 1,
                    v.registrationId,
                    v.plate,
                    v.type.getLabel(),
                    v.arrivalTime.format(ParkingSystem.TIME_FMT),
                    waitMins);
        }
    }

    private void handleHistoryMenu() {
        while (true) {
            System.out.println("\n--- Parking History (Newest First via Singly Linked List) ---");
            System.out.println("  1. View All Completed Sessions (" + system.getHistorySize() + ")");
            System.out.println("  2. Search History by Plate");
            System.out.println("  3. Delete History Record by Session ID");
            System.out.println("  0. Back to Main Menu");
            String sub = readLine("Select history option (0-3): ");
            if (sub == null) {
                return;
            }
            sub = sub.trim();
            switch (sub) {
                case "1":
                    printHistoryTable(system.getHistorySnapshot());
                    break;
                case "2":
                    String query = readLine("Enter full or partial plate to search: ");
                    if (query == null) {
                        return;
                    }
                    printHistoryTable(system.getHistoryMatchingPlate(query));
                    break;
                case "3":
                    String idRaw = readLine("Enter Session ID to delete (e.g., 1): ");
                    if (idRaw == null) {
                        return;
                    }
                    try {
                        long id = Long.parseLong(idRaw.trim());
                        printResult(system.deleteHistoryRecord(id));
                    } catch (NumberFormatException e) {
                        System.out.println("[ERROR] Invalid Session ID.");
                    }
                    break;
                case "0":
                    return;
                default:
                    System.out.println("[!] Invalid option. Choose 0-3.");
                    break;
            }
        }
    }

    private void printHistoryTable(Object[] sessions) {
        if (sessions.length == 0) {
            System.out.println("No matching parking history records found.");
            return;
        }
        System.out.println("ID  | Plate           | Type  | Slot | Min  | Hrs | Fee (Rs.) | Exit Time");
        System.out.println("----+-----------------+-------+------+------+-----+-----------+--------------------");
        for (int i = 0; i < sessions.length; i++) {
            ParkingSystem.ParkingSession s = (ParkingSystem.ParkingSession) sessions[i];
            System.out.printf("%-3d | %-15s | %-5s | %-4d | %-4d | %-3d | %-9d | %s%n",
                    s.sessionId,
                    s.plate,
                    s.type.getLabel(),
                    s.slotNumber,
                    s.durationMinutes,
                    s.billedHours,
                    s.feeRs,
                    s.exitTime.format(ParkingSystem.TIME_FMT));
        }
    }

    private void showDataStructuresVisualizer() {
        System.out.println("\n==================== DATA STRUCTURES VISUALIZER ====================");

        // 1. FixedArray (20 parking slots)
        System.out.println("\n[1] FixedArray<Vehicle> (Capacity: " + ParkingSystem.SLOT_COUNT
                + ", Occupied: " + system.getOccupiedSlotCount() + ")");
        Object[] slots = system.getSlotSnapshot();
        for (int i = 0; i < slots.length; i++) {
            String val = (slots[i] == null) ? "null" : slots[i].toString();
            System.out.printf("  idx[%2d] (Slot %2d): %s%n", i, i + 1, val);
        }

        // 2. CircularQueue (20 waiting vehicles)
        System.out.println("\n[2] CircularQueue<Vehicle> (Capacity: " + ParkingSystem.QUEUE_CAPACITY
                + ", count=" + system.getWaitingCount()
                + ", head=" + system.getQueueHeadIndex()
                + ", tail=" + system.getQueueTailIndex() + ")");
        Object[] rawQueue = system.getQueueRawBufferSnapshot();
        StringBuilder bufView = new StringBuilder("  Buffer: ");
        for (int i = 0; i < rawQueue.length; i++) {
            String item = (rawQueue[i] == null) ? "null" : ((ParkingSystem.Vehicle) rawQueue[i]).plate;
            bufView.append("[").append(i).append(":").append(item).append("]");
            if (i < rawQueue.length - 1) {
                bufView.append(" ");
            }
        }
        System.out.println(bufView);
        Object[] logicalQueue = system.getQueueLogicalSnapshot();
        System.out.print("  FIFO Order: ");
        if (logicalQueue.length == 0) {
            System.out.println("(empty)");
        } else {
            for (int i = 0; i < logicalQueue.length; i++) {
                System.out.print(((ParkingSystem.Vehicle) logicalQueue[i]).plate);
                if (i < logicalQueue.length - 1) {
                    System.out.print(" -> ");
                }
            }
            System.out.println();
        }

        // 3. SinglyLinkedList (History + Activity Log)
        System.out.println("\n[3] SinglyLinkedList<ParkingSession> (History size=" + system.getHistorySize() + ")");
        Object[] history = system.getHistorySnapshot();
        if (history.length == 0) {
            System.out.println("  Head -> null");
        } else {
            StringBuilder ll = new StringBuilder("  Head -> ");
            for (int i = 0; i < history.length; i++) {
                ParkingSystem.ParkingSession s = (ParkingSystem.ParkingSession) history[i];
                ll.append("[#").append(s.sessionId).append(" ").append(s.plate)
                        .append(" Rs.").append(s.feeRs).append("] -> ");
            }
            ll.append("null");
            System.out.println(ll);
        }

        // 4. ArrayStack (Undo records, max 50)
        Object[] undoTopDown = system.getUndoStackTopToBottom();
        System.out.println("\n[4] ArrayStack<UndoRecord> (Capacity: " + ParkingSystem.UNDO_CAPACITY
                + ", size=" + undoTopDown.length + ", top=" + system.getUndoStackTopIndex() + ")");
        if (undoTopDown.length == 0) {
            System.out.println("  (stack is empty)");
        } else {
            for (int i = 0; i < undoTopDown.length; i++) {
                String marker = (i == 0) ? "TOP -> " : "       ";
                System.out.println("  " + marker + undoTopDown[i]);
            }
        }

        // Recent Activity Log (SinglyLinkedList<String>, newest first)
        Object[] logs = system.getActivitySnapshot();
        System.out.println("\n[5] Activity Log SinglyLinkedList<String> (entries=" + system.getActivitySize() + ")");
        if (logs.length == 0) {
            System.out.println("  (no activity recorded yet)");
        } else {
            int limit = Math.min(logs.length, 15);
            for (int i = 0; i < limit; i++) {
                System.out.println("  * " + logs[i]);
            }
            if (logs.length > limit) {
                System.out.println("  ... (" + (logs.length - limit) + " older entries)");
            }
        }
        System.out.println("====================================================================");
    }

    private void printResult(ParkingSystem.OperationResult result) {
        String tag = result.success ? "[OK] " : "[ERROR] ";
        System.out.println(tag + result.message);
    }

    private String readLine(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            return null;
        }
        return scanner.nextLine();
    }

    private static String truncate(String text, int maxLen) {
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen);
    }
}
