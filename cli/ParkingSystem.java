import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Predicate;

/**
 * Core domain models, four manually implemented data structures
 * (FixedArray, CircularQueue, SinglyLinkedList, ArrayStack),
 * and business services for the Smart Parking Lot Management and Queue Simulator.
 */
public class ParkingSystem {

    public static final int SLOT_COUNT = 20;
    public static final int GRID_ROWS = 4;
    public static final int GRID_COLS = 5;
    public static final int QUEUE_CAPACITY = 20;
    public static final int UNDO_CAPACITY = 50;
    public static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // -------------------------------------------------------------------------
    // Domain Models
    // -------------------------------------------------------------------------

    public enum VehicleType {
        BIKE("Bike", 20),
        CAR("Car", 50),
        TRUCK("Truck", 80);

        private final String label;
        private final long hourlyRateRs;

        VehicleType(String label, long hourlyRateRs) {
            this.label = label;
            this.hourlyRateRs = hourlyRateRs;
        }

        public String getLabel() {
            return label;
        }

        public long getHourlyRateRs() {
            return hourlyRateRs;
        }

        /**
         * Fee = max(1, ceil(minutes / 60)) * hourlyRate.
         */
        public long calculateBilledHours(long durationMinutes) {
            if (durationMinutes <= 0) {
                return 1L;
            }
            return (durationMinutes + 59L) / 60L;
        }

        public long calculateFee(long durationMinutes) {
            return calculateBilledHours(durationMinutes) * hourlyRateRs;
        }

        public static VehicleType fromInput(String raw) {
            if (raw == null) {
                return null;
            }
            String cleaned = raw.trim().toUpperCase();
            switch (cleaned) {
                case "1":
                case "BIKE":
                case "B":
                    return BIKE;
                case "2":
                case "CAR":
                case "C":
                    return CAR;
                case "3":
                case "TRUCK":
                case "T":
                    return TRUCK;
                default:
                    return null;
            }
        }
    }

    public static final class Vehicle {
        public final long registrationId;
        public final String plate;
        public final VehicleType type;
        public final LocalDateTime arrivalTime;

        public Vehicle(long registrationId, String plate, VehicleType type, LocalDateTime arrivalTime) {
            this.registrationId = registrationId;
            this.plate = plate;
            this.type = type;
            this.arrivalTime = arrivalTime;
        }

        @Override
        public String toString() {
            return plate + " (" + type.getLabel() + ", #" + registrationId + ")";
        }
    }

    public static final class ParkingSession {
        public final long sessionId;
        public final long registrationId;
        public final String plate;
        public final VehicleType type;
        public final int slotNumber;
        public final LocalDateTime arrivalTime;
        public final LocalDateTime exitTime;
        public final long durationMinutes;
        public final long billedHours;
        public final long feeRs;

        public ParkingSession(
                long sessionId,
                long registrationId,
                String plate,
                VehicleType type,
                int slotNumber,
                LocalDateTime arrivalTime,
                LocalDateTime exitTime,
                long durationMinutes,
                long billedHours,
                long feeRs) {
            this.sessionId = sessionId;
            this.registrationId = registrationId;
            this.plate = plate;
            this.type = type;
            this.slotNumber = slotNumber;
            this.arrivalTime = arrivalTime;
            this.exitTime = exitTime;
            this.durationMinutes = durationMinutes;
            this.billedHours = billedHours;
            this.feeRs = feeRs;
        }

        @Override
        public String toString() {
            return "Session#" + sessionId + " [" + plate + " | " + type.getLabel()
                    + " | Slot " + slotNumber + " | " + durationMinutes + "m -> Rs." + feeRs + "]";
        }
    }

    public static final class UndoRecord {
        public final long registrationId;
        public final String plate;
        public final VehicleType type;
        public final boolean initiallyQueued;
        public final int initialSlotNumber;
        public final LocalDateTime registeredAt;

        public UndoRecord(
                long registrationId,
                String plate,
                VehicleType type,
                boolean initiallyQueued,
                int initialSlotNumber,
                LocalDateTime registeredAt) {
            this.registrationId = registrationId;
            this.plate = plate;
            this.type = type;
            this.initiallyQueued = initiallyQueued;
            this.initialSlotNumber = initialSlotNumber;
            this.registeredAt = registeredAt;
        }

        @Override
        public String toString() {
            String target = initiallyQueued ? "Queue" : ("Slot " + initialSlotNumber);
            return plate + " (" + type.getLabel() + ", #" + registrationId + " -> " + target + ")";
        }
    }

    public static final class SearchResult {
        public final boolean found;
        public final boolean parked;
        public final int positionNumber;
        public final Vehicle vehicle;
        public final long elapsedMinutes;
        public final long estimatedFeeRs;

        private SearchResult(
                boolean found,
                boolean parked,
                int positionNumber,
                Vehicle vehicle,
                long elapsedMinutes,
                long estimatedFeeRs) {
            this.found = found;
            this.parked = parked;
            this.positionNumber = positionNumber;
            this.vehicle = vehicle;
            this.elapsedMinutes = elapsedMinutes;
            this.estimatedFeeRs = estimatedFeeRs;
        }

        public static SearchResult notFound() {
            return new SearchResult(false, false, -1, null, 0L, 0L);
        }

        public static SearchResult found(
                boolean parked,
                int positionNumber,
                Vehicle vehicle,
                long elapsedMinutes,
                long estimatedFeeRs) {
            return new SearchResult(true, parked, positionNumber, vehicle, elapsedMinutes, estimatedFeeRs);
        }
    }

    public static final class OperationResult {
        public final boolean success;
        public final String message;
        public final ParkingSession session;

        public OperationResult(boolean success, String message) {
            this(success, message, null);
        }

        public OperationResult(boolean success, String message, ParkingSession session) {
            this.success = success;
            this.message = message;
            this.session = session;
        }
    }

    // -------------------------------------------------------------------------
    // Manually Implemented Data Structures (no java.util collections)
    // -------------------------------------------------------------------------

    /**
     * 1. Fixed-capacity Array backed by a plain Object[].
     */
    public static final class FixedArray<T> {
        private final Object[] cells;
        private final int capacity;

        public FixedArray(int capacity) {
            if (capacity <= 0) {
                throw new IllegalArgumentException("Array capacity must be positive.");
            }
            this.capacity = capacity;
            this.cells = new Object[capacity];
        }

        public int capacity() {
            return capacity;
        }

        @SuppressWarnings("unchecked")
        public T get(int index) {
            validateIndex(index);
            return (T) cells[index];
        }

        public void set(int index, T value) {
            validateIndex(index);
            cells[index] = value;
        }

        public void clear(int index) {
            validateIndex(index);
            cells[index] = null;
        }

        public int findFirstEmpty() {
            for (int i = 0; i < capacity; i++) {
                if (cells[i] == null) {
                    return i;
                }
            }
            return -1;
        }

        public int findFirstIndex(Predicate<T> predicate) {
            for (int i = 0; i < capacity; i++) {
                T item = get(i);
                if (item != null && predicate.test(item)) {
                    return i;
                }
            }
            return -1;
        }

        public int countOccupied() {
            int count = 0;
            for (int i = 0; i < capacity; i++) {
                if (cells[i] != null) {
                    count++;
                }
            }
            return count;
        }

        public Object[] snapshot() {
            Object[] copy = new Object[capacity];
            for (int i = 0; i < capacity; i++) {
                copy[i] = cells[i];
            }
            return copy;
        }

        private void validateIndex(int index) {
            if (index < 0 || index >= capacity) {
                throw new IndexOutOfBoundsException("Index " + index + " out of bounds for capacity " + capacity);
            }
        }
    }

    /**
     * 2. Circular Queue using head, tail, count, and modulo arithmetic.
     */
    public static final class CircularQueue<T> {
        private final Object[] buffer;
        private final int capacity;
        private int head;
        private int tail;
        private int count;

        public CircularQueue(int capacity) {
            if (capacity <= 0) {
                throw new IllegalArgumentException("Queue capacity must be positive.");
            }
            this.capacity = capacity;
            this.buffer = new Object[capacity];
            this.head = 0;
            this.tail = 0;
            this.count = 0;
        }

        public boolean isEmpty() {
            return count == 0;
        }

        public boolean isFull() {
            return count == capacity;
        }

        public int size() {
            return count;
        }

        public int capacity() {
            return capacity;
        }

        public int getHeadIndex() {
            return head;
        }

        public int getTailIndex() {
            return tail;
        }

        public boolean enqueue(T item) {
            if (item == null || isFull()) {
                return false;
            }
            buffer[tail] = item;
            tail = (tail + 1) % capacity;
            count++;
            return true;
        }

        @SuppressWarnings("unchecked")
        public T dequeue() {
            if (isEmpty()) {
                return null;
            }
            T item = (T) buffer[head];
            buffer[head] = null;
            head = (head + 1) % capacity;
            count--;
            return item;
        }

        @SuppressWarnings("unchecked")
        public T peek() {
            if (isEmpty()) {
                return null;
            }
            return (T) buffer[head];
        }

        /**
         * Returns the 0-based logical position in FIFO order, or -1 if not found.
         */
        @SuppressWarnings("unchecked")
        public int indexOf(Predicate<T> predicate) {
            for (int i = 0; i < count; i++) {
                int idx = (head + i) % capacity;
                T item = (T) buffer[idx];
                if (item != null && predicate.test(item)) {
                    return i;
                }
            }
            return -1;
        }

        @SuppressWarnings("unchecked")
        public T findFirst(Predicate<T> predicate) {
            for (int i = 0; i < count; i++) {
                int idx = (head + i) % capacity;
                T item = (T) buffer[idx];
                if (item != null && predicate.test(item)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * Removes the first matching item while preserving FIFO order.
         */
        @SuppressWarnings("unchecked")
        public T removeFirst(Predicate<T> predicate) {
            int matchLogicalPos = indexOf(predicate);
            if (matchLogicalPos < 0) {
                return null;
            }
            int matchPhysicalIdx = (head + matchLogicalPos) % capacity;
            T removed = (T) buffer[matchPhysicalIdx];

            for (int i = matchLogicalPos; i < count - 1; i++) {
                int fromIdx = (head + i + 1) % capacity;
                int toIdx = (head + i) % capacity;
                buffer[toIdx] = buffer[fromIdx];
            }
            tail = (tail - 1 + capacity) % capacity;
            buffer[tail] = null;
            count--;
            return removed;
        }

        public Object[] toLogicalArray() {
            Object[] items = new Object[count];
            for (int i = 0; i < count; i++) {
                items[i] = buffer[(head + i) % capacity];
            }
            return items;
        }

        public Object[] rawBufferSnapshot() {
            Object[] copy = new Object[capacity];
            for (int i = 0; i < capacity; i++) {
                copy[i] = buffer[i];
            }
            return copy;
        }
    }

    /**
     * 3. Singly Linked List maintaining head, tail, and size.
     */
    public static final class SinglyLinkedList<T> {
        public static final class Node<T> {
            public final T value;
            public Node<T> next;

            public Node(T value) {
                this.value = value;
            }
        }

        private Node<T> head;
        private Node<T> tail;
        private int size;

        public boolean isEmpty() {
            return size == 0;
        }

        public int size() {
            return size;
        }

        public void prepend(T value) {
            if (value == null) {
                return;
            }
            Node<T> node = new Node<>(value);
            node.next = head;
            head = node;
            if (tail == null) {
                tail = node;
            }
            size++;
        }

        public void append(T value) {
            if (value == null) {
                return;
            }
            Node<T> node = new Node<>(value);
            if (tail == null) {
                head = node;
                tail = node;
            } else {
                tail.next = node;
                tail = node;
            }
            size++;
        }

        public T findFirst(Predicate<T> predicate) {
            Node<T> curr = head;
            while (curr != null) {
                if (predicate.test(curr.value)) {
                    return curr.value;
                }
                curr = curr.next;
            }
            return null;
        }

        public Object[] filter(Predicate<T> predicate) {
            int matchCount = 0;
            Node<T> curr = head;
            while (curr != null) {
                if (predicate.test(curr.value)) {
                    matchCount++;
                }
                curr = curr.next;
            }
            Object[] matches = new Object[matchCount];
            int idx = 0;
            curr = head;
            while (curr != null) {
                if (predicate.test(curr.value)) {
                    matches[idx++] = curr.value;
                }
                curr = curr.next;
            }
            return matches;
        }

        public T removeFirst(Predicate<T> predicate) {
            Node<T> prev = null;
            Node<T> curr = head;
            while (curr != null) {
                if (predicate.test(curr.value)) {
                    if (prev == null) {
                        head = curr.next;
                    } else {
                        prev.next = curr.next;
                    }
                    if (curr == tail) {
                        tail = prev;
                    }
                    size--;
                    return curr.value;
                }
                prev = curr;
                curr = curr.next;
            }
            return null;
        }

        public Object[] snapshot() {
            Object[] items = new Object[size];
            Node<T> curr = head;
            int idx = 0;
            while (curr != null) {
                items[idx++] = curr.value;
                curr = curr.next;
            }
            return items;
        }
    }

    /**
     * 4. LIFO Stack built on FixedArray with a top counter.
     */
    public static final class ArrayStack<T> {
        private final FixedArray<T> storage;
        private int top;

        public ArrayStack(int capacity) {
            this.storage = new FixedArray<>(capacity);
            this.top = 0;
        }

        public boolean isEmpty() {
            return top == 0;
        }

        public boolean isFull() {
            return top == storage.capacity();
        }

        public int size() {
            return top;
        }

        public int capacity() {
            return storage.capacity();
        }

        public int getTopIndex() {
            return top;
        }

        public boolean push(T item) {
            if (item == null || isFull()) {
                return false;
            }
            storage.set(top, item);
            top++;
            return true;
        }

        public T pop() {
            if (isEmpty()) {
                return null;
            }
            top--;
            T item = storage.get(top);
            storage.clear(top);
            return item;
        }

        public T peek() {
            if (isEmpty()) {
                return null;
            }
            return storage.get(top - 1);
        }

        public void clear() {
            for (int i = 0; i < top; i++) {
                storage.clear(i);
            }
            top = 0;
        }

        /**
         * Removes the bottom-most (oldest) item so a full undo stack can accept a new record.
         */
        public T dropOldest() {
            if (isEmpty()) {
                return null;
            }
            T oldest = storage.get(0);
            for (int i = 1; i < top; i++) {
                storage.set(i - 1, storage.get(i));
            }
            top--;
            storage.clear(top);
            return oldest;
        }

        public Object[] snapshotTopToBottom() {
            Object[] items = new Object[top];
            for (int i = 0; i < top; i++) {
                items[i] = storage.get(top - 1 - i);
            }
            return items;
        }

        public Object[] rawStorageSnapshot() {
            return storage.snapshot();
        }
    }

    // -------------------------------------------------------------------------
    // Parking Lot Service State & Operations
    // -------------------------------------------------------------------------

    private final FixedArray<Vehicle> slots = new FixedArray<>(SLOT_COUNT);
    private final CircularQueue<Vehicle> waitingQueue = new CircularQueue<>(QUEUE_CAPACITY);
    private final SinglyLinkedList<ParkingSession> historyList = new SinglyLinkedList<>();
    private final SinglyLinkedList<String> activityLog = new SinglyLinkedList<>();
    private final ArrayStack<UndoRecord> undoStack = new ArrayStack<>(UNDO_CAPACITY);

    private long nextRegistrationId = 1L;
    private long nextSessionId = 1L;
    private int totalCheckIns = 0;
    private int totalCheckOuts = 0;
    private long totalRevenueRs = 0L;

    public static String normalizePlate(String rawPlate) {
        if (rawPlate == null) {
            return "";
        }
        return rawPlate.trim().toUpperCase();
    }

    public static boolean isValidPlate(String normalizedPlate) {
        if (normalizedPlate == null || normalizedPlate.length() < 2 || normalizedPlate.length() > 15) {
            return false;
        }
        boolean hasAlphanumeric = false;
        for (int i = 0; i < normalizedPlate.length(); i++) {
            char ch = normalizedPlate.charAt(i);
            boolean isAlphaNum = (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9');
            if (isAlphaNum) {
                hasAlphanumeric = true;
            } else if (ch != '-') {
                return false;
            }
        }
        return hasAlphanumeric;
    }

    public OperationResult registerVehicle(String rawPlate, VehicleType type) {
        if (type == null) {
            return new OperationResult(false, "Invalid vehicle type. Choose Bike, Car, or Truck.");
        }
        String plate = normalizePlate(rawPlate);
        if (!isValidPlate(plate)) {
            return new OperationResult(false,
                    "Invalid plate number. Use 2-15 characters (A-Z, 0-9, '-') with at least one letter or digit.");
        }

        int existingSlotIndex = slots.findFirstIndex(v -> v.plate.equals(plate));
        if (existingSlotIndex >= 0) {
            return new OperationResult(false,
                    "Duplicate plate rejected: " + plate + " is already parked in Slot #" + (existingSlotIndex + 1) + ".");
        }
        int existingQueuePos = waitingQueue.indexOf(v -> v.plate.equals(plate));
        if (existingQueuePos >= 0) {
            return new OperationResult(false,
                    "Duplicate plate rejected: " + plate + " is already waiting at Queue Position #" + (existingQueuePos + 1) + ".");
        }

        LocalDateTime now = LocalDateTime.now();
        int freeSlotIdx = slots.findFirstEmpty();

        if (freeSlotIdx >= 0) {
            long regId = nextRegistrationId++;
            Vehicle vehicle = new Vehicle(regId, plate, type, now);
            slots.set(freeSlotIdx, vehicle);
            totalCheckIns++;
            pushUndoRecord(new UndoRecord(regId, plate, type, false, freeSlotIdx + 1, now));
            logActivity("REGISTER: " + plate + " (" + type.getLabel() + ") parked in Slot #" + (freeSlotIdx + 1));
            return new OperationResult(true,
                    "Vehicle " + plate + " (" + type.getLabel() + ") assigned to Slot #" + (freeSlotIdx + 1) + ".");
        }

        if (!waitingQueue.isFull()) {
            long regId = nextRegistrationId++;
            Vehicle vehicle = new Vehicle(regId, plate, type, now);
            waitingQueue.enqueue(vehicle);
            totalCheckIns++;
            int queuePosition = waitingQueue.size();
            pushUndoRecord(new UndoRecord(regId, plate, type, true, 0, now));
            logActivity("QUEUE: Lot full; " + plate + " (" + type.getLabel() + ") added at Queue Position #" + queuePosition);
            return new OperationResult(true,
                    "Parking lot is full. " + plate + " (" + type.getLabel()
                            + ") added to Waiting Queue at Position #" + queuePosition + ".");
        }

        logActivity("REJECTED: Lot and Waiting Queue both full for " + plate);
        return new OperationResult(false,
                "Registration rejected: both the parking lot (20/20) and waiting queue (20/20) are full.");
    }

    public SearchResult searchVehicle(String rawPlate) {
        String plate = normalizePlate(rawPlate);
        if (!isValidPlate(plate)) {
            return SearchResult.notFound();
        }
        LocalDateTime now = LocalDateTime.now();

        int slotIdx = slots.findFirstIndex(v -> v.plate.equals(plate));
        if (slotIdx >= 0) {
            Vehicle vehicle = slots.get(slotIdx);
            long elapsed = Math.max(0L, Duration.between(vehicle.arrivalTime, now).toMinutes());
            long estFee = vehicle.type.calculateFee(elapsed);
            return SearchResult.found(true, slotIdx + 1, vehicle, elapsed, estFee);
        }

        int queueIdx = waitingQueue.indexOf(v -> v.plate.equals(plate));
        if (queueIdx >= 0) {
            Vehicle vehicle = waitingQueue.findFirst(v -> v.plate.equals(plate));
            long elapsed = Math.max(0L, Duration.between(vehicle.arrivalTime, now).toMinutes());
            long estFee = vehicle.type.calculateFee(elapsed);
            return SearchResult.found(false, queueIdx + 1, vehicle, elapsed, estFee);
        }

        return SearchResult.notFound();
    }

    /**
     * Checks out a parked vehicle, calculates its fee, records the session in history,
     * and promotes the first waiting vehicle (retaining its original arrival time).
     */
    public OperationResult checkoutVehicle(String rawPlate, Long demoMinutesOverride) {
        String plate = normalizePlate(rawPlate);
        if (!isValidPlate(plate)) {
            return new OperationResult(false, "Invalid plate number.");
        }
        if (demoMinutesOverride != null && demoMinutesOverride < 0L) {
            return new OperationResult(false, "Demo minutes cannot be negative.");
        }

        int slotIdx = slots.findFirstIndex(v -> v.plate.equals(plate));
        if (slotIdx < 0) {
            int queuePos = waitingQueue.indexOf(v -> v.plate.equals(plate));
            if (queuePos >= 0) {
                return new OperationResult(false,
                        plate + " is currently in the Waiting Queue at Position #" + (queuePos + 1)
                                + ", not parked in a slot. Use Undo Registration to cancel a queued vehicle.");
            }
            return new OperationResult(false, "Vehicle " + plate + " is not currently active.");
        }

        Vehicle departing = slots.get(slotIdx);
        LocalDateTime exitTime = LocalDateTime.now();
        long durationMinutes = (demoMinutesOverride != null)
                ? demoMinutesOverride
                : Math.max(0L, Duration.between(departing.arrivalTime, exitTime).toMinutes());
        long billedHours = departing.type.calculateBilledHours(durationMinutes);
        long feeRs = departing.type.calculateFee(durationMinutes);

        slots.clear(slotIdx);

        ParkingSession session = new ParkingSession(
                nextSessionId++,
                departing.registrationId,
                departing.plate,
                departing.type,
                slotIdx + 1,
                departing.arrivalTime,
                exitTime,
                durationMinutes,
                billedHours,
                feeRs);
        historyList.prepend(session);
        totalCheckOuts++;
        totalRevenueRs += feeRs;

        logActivity("CHECKOUT: " + departing.plate + " left Slot #" + (slotIdx + 1)
                + " (" + durationMinutes + " min, " + billedHours + " hr, Rs. " + feeRs + ")");

        StringBuilder msg = new StringBuilder();
        msg.append("Checked out ").append(departing.plate)
                .append(" from Slot #").append(slotIdx + 1)
                .append(" | Duration: ").append(durationMinutes).append(" min (billed ")
                .append(billedHours).append(" hr) | Fee: Rs. ").append(feeRs).append(".");

        if (!waitingQueue.isEmpty()) {
            Vehicle promoted = waitingQueue.dequeue();
            slots.set(slotIdx, promoted);
            logActivity("PROMOTE: " + promoted.plate + " moved from Queue to Slot #" + (slotIdx + 1)
                    + " (arrival time retained: " + promoted.arrivalTime.format(TIME_FMT) + ")");
            msg.append(" Promoted ").append(promoted.plate)
                    .append(" from Waiting Queue into Slot #").append(slotIdx + 1)
                    .append(" (original arrival time retained).");
        }

        return new OperationResult(true, msg.toString(), session);
    }

    /**
     * Pops the latest registration record. Cancels it if still active;
     * discards it safely if the vehicle has already exited.
     */
    public OperationResult undoLastRegistration() {
        if (undoStack.isEmpty()) {
            return new OperationResult(false, "Nothing to undo: registration undo stack is empty.");
        }

        UndoRecord rec = undoStack.pop();

        int slotIdx = slots.findFirstIndex(v -> v.registrationId == rec.registrationId);
        if (slotIdx >= 0) {
            slots.clear(slotIdx);
            if (totalCheckIns > 0) {
                totalCheckIns--;
            }
            logActivity("UNDO: Cancelled active registration " + rec.plate + " (#" + rec.registrationId
                    + ") in Slot #" + (slotIdx + 1));

            StringBuilder msg = new StringBuilder();
            msg.append("Undid registration for ").append(rec.plate)
                    .append(" (#").append(rec.registrationId).append(") from Slot #").append(slotIdx + 1).append(".");

            if (!waitingQueue.isEmpty()) {
                Vehicle promoted = waitingQueue.dequeue();
                slots.set(slotIdx, promoted);
                logActivity("PROMOTE: " + promoted.plate + " moved from Queue to freed Slot #" + (slotIdx + 1));
                msg.append(" Promoted ").append(promoted.plate)
                        .append(" from Waiting Queue into Slot #").append(slotIdx + 1).append(".");
            }
            return new OperationResult(true, msg.toString());
        }

        Vehicle removedFromQueue = waitingQueue.removeFirst(v -> v.registrationId == rec.registrationId);
        if (removedFromQueue != null) {
            if (totalCheckIns > 0) {
                totalCheckIns--;
            }
            logActivity("UNDO: Cancelled queued registration " + rec.plate + " (#" + rec.registrationId + ")");
            return new OperationResult(true,
                    "Undid queued registration for " + rec.plate + " (#" + rec.registrationId
                            + ") and removed it from the Waiting Queue.");
        }

        logActivity("UNDO DISCARDED: Registration #" + rec.registrationId + " (" + rec.plate + ") already exited");
        return new OperationResult(true,
                "Outdated undo entry for " + rec.plate + " (#" + rec.registrationId
                        + ") was discarded because that registration has already checked out.");
    }

    public Object[] getHistoryMatchingPlate(String query) {
        String cleaned = (query == null) ? "" : query.trim().toUpperCase();
        if (cleaned.isEmpty()) {
            return historyList.snapshot();
        }
        return historyList.filter(session -> session.plate.contains(cleaned));
    }

    /**
     * Deletes a history record without affecting revenue or live occupancy.
     */
    public OperationResult deleteHistoryRecord(long sessionId) {
        ParkingSession removed = historyList.removeFirst(s -> s.sessionId == sessionId);
        if (removed == null) {
            return new OperationResult(false, "No history record found with Session ID #" + sessionId + ".");
        }
        logActivity("HISTORY DELETE: Removed Session #" + sessionId + " (" + removed.plate
                + "); revenue and occupancy unchanged.");
        return new OperationResult(true,
                "Deleted History Session #" + sessionId + " (" + removed.plate
                        + "). Total revenue and live occupancy remain unchanged.");
    }

    // -------------------------------------------------------------------------
    // Snapshot Getters for UI / Visualizer
    // -------------------------------------------------------------------------

    public int getOccupiedSlotCount() {
        return slots.countOccupied();
    }

    public int getFreeSlotCount() {
        return SLOT_COUNT - slots.countOccupied();
    }

    public int getWaitingCount() {
        return waitingQueue.size();
    }

    public int getTotalCheckIns() {
        return totalCheckIns;
    }

    public int getTotalCheckOuts() {
        return totalCheckOuts;
    }

    public long getTotalRevenueRs() {
        return totalRevenueRs;
    }

    public Object[] getSlotSnapshot() {
        return slots.snapshot();
    }

    public Object[] getQueueLogicalSnapshot() {
        return waitingQueue.toLogicalArray();
    }

    public Object[] getQueueRawBufferSnapshot() {
        return waitingQueue.rawBufferSnapshot();
    }

    public int getQueueHeadIndex() {
        return waitingQueue.getHeadIndex();
    }

    public int getQueueTailIndex() {
        return waitingQueue.getTailIndex();
    }

    public Object[] getHistorySnapshot() {
        return historyList.snapshot();
    }

    public int getHistorySize() {
        return historyList.size();
    }

    public Object[] getActivitySnapshot() {
        return activityLog.snapshot();
    }

    public int getActivitySize() {
        return activityLog.size();
    }

    public Object[] getUndoStackTopToBottom() {
        return undoStack.snapshotTopToBottom();
    }

    public Object[] getUndoStackRawSnapshot() {
        return undoStack.rawStorageSnapshot();
    }

    public int getUndoStackTopIndex() {
        return undoStack.getTopIndex();
    }

    private void pushUndoRecord(UndoRecord record) {
        if (undoStack.isFull()) {
            undoStack.dropOldest();
        }
        undoStack.push(record);
    }

    private void logActivity(String message) {
        String timestamp = LocalDateTime.now().format(TIME_FMT);
        activityLog.prepend("[" + timestamp + "] " + message);
    }
}
