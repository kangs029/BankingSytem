import java.util.*;

/**
 * Key-Value Database System
 * 
 * Level 1: Basic operations - Set, Get, Delete
 * Level 2: Scan operations - Scan, ScanByPrefix
 * Level 3: Time-based operations with TTL support
 * Level 4: Undo and Redo functionality
 */
public class KeyValueDatabase {
    
    // Map: key -> (field -> value) - for Level 1 & 2 (current state)
    private final Map<String, Map<String, String>> database;
    
    // Map: key -> (field -> TreeMap<timestamp, FieldValue>) - for Level 3 (historical state)
    // TreeMap stores timestamp -> FieldValue to enable efficient time-based queries
    private final Map<String, Map<String, TreeMap<Integer, FieldValue>>> fieldHistory;
    
    // Level 4: Undo/Redo support
    private final Stack<DatabaseState> undoStack;
    private final Stack<DatabaseState> redoStack;
    
    // Helper class to store field value with optional TTL
    private static class FieldValue {
        final String value;
        final Integer ttlExpiry; // null if no TTL, otherwise timestamp + ttl
        
        FieldValue(String value, Integer ttlExpiry) {
            this.value = value;
            this.ttlExpiry = ttlExpiry;
        }
        
        boolean isExpiredAt(int timestamp) {
            return ttlExpiry != null && timestamp > ttlExpiry;
        }
        
        // Deep copy constructor
        FieldValue(FieldValue other) {
            this.value = other.value;
            this.ttlExpiry = other.ttlExpiry;
        }
    }
    
    // Helper class to store database state snapshot for undo/redo
    private static class DatabaseState {
        final Map<String, Map<String, String>> databaseSnapshot;
        final Map<String, Map<String, TreeMap<Integer, FieldValue>>> historySnapshot;
        
        DatabaseState(Map<String, Map<String, String>> db, 
                     Map<String, Map<String, TreeMap<Integer, FieldValue>>> hist) {
            // Deep copy database
            this.databaseSnapshot = deepCopyDatabase(db);
            // Deep copy history
            this.historySnapshot = deepCopyHistory(hist);
        }
        
        private static Map<String, Map<String, String>> deepCopyDatabase(
                Map<String, Map<String, String>> original) {
            Map<String, Map<String, String>> copy = new HashMap<>();
            for (Map.Entry<String, Map<String, String>> entry : original.entrySet()) {
                copy.put(entry.getKey(), new HashMap<>(entry.getValue()));
            }
            return copy;
        }
        
        private static Map<String, Map<String, TreeMap<Integer, FieldValue>>> deepCopyHistory(
                Map<String, Map<String, TreeMap<Integer, FieldValue>>> original) {
            Map<String, Map<String, TreeMap<Integer, FieldValue>>> copy = new HashMap<>();
            for (Map.Entry<String, Map<String, TreeMap<Integer, FieldValue>>> keyEntry : original.entrySet()) {
                Map<String, TreeMap<Integer, FieldValue>> fieldMap = new HashMap<>();
                for (Map.Entry<String, TreeMap<Integer, FieldValue>> fieldEntry : keyEntry.getValue().entrySet()) {
                    TreeMap<Integer, FieldValue> timeline = new TreeMap<>();
                    for (Map.Entry<Integer, FieldValue> timeEntry : fieldEntry.getValue().entrySet()) {
                        timeline.put(timeEntry.getKey(), new FieldValue(timeEntry.getValue()));
                    }
                    fieldMap.put(fieldEntry.getKey(), timeline);
                }
                copy.put(keyEntry.getKey(), fieldMap);
            }
            return copy;
        }
    }
    
    public KeyValueDatabase() {
        this.database = new HashMap<>();
        this.fieldHistory = new HashMap<>();
        this.undoStack = new Stack<>();
        this.redoStack = new Stack<>();
    }
    
    // Helper method to save current state for undo
    private void saveStateForUndo() {
        undoStack.push(new DatabaseState(database, fieldHistory));
        // Clear redo stack when new operation is performed
        redoStack.clear();
    }
    
    // Helper method to restore state
    private void restoreState(DatabaseState state) {
        database.clear();
        database.putAll(state.databaseSnapshot);
        fieldHistory.clear();
        fieldHistory.putAll(state.historySnapshot);
    }
    
    /**
     * Level 1: Set operation
     * Inserts a field-value pair to the record associated with key.
     * If the field in the record already exists, replace the existing value with the specified value.
     * If record doesn't exist, create a new one.
     * 
     * @param key The key of the record
     * @param field The field name
     * @param value The value to set
     */
    public void set(String key, String field, String value) {
        if (key == null || field == null || value == null) {
            throw new IllegalArgumentException("key, field, and value cannot be null");
        }
        
        saveStateForUndo();
        database.computeIfAbsent(key, k -> new HashMap<>()).put(field, value);
    }
    
    /**
     * Level 1: Get operation
     * Returns the value contained within field of record associated with key.
     * If record or field doesn't exist, should return null.
     * 
     * @param key The key of the record
     * @param field The field name
     * @return The value of the field, or null if key or field doesn't exist
     */
    public String get(String key, String field) {
        if (key == null || field == null) {
            return null;
        }
        
        Map<String, String> record = database.get(key);
        if (record == null) {
            return null;
        }
        
        return record.get(field);
    }
    
    /**
     * Level 1: Delete operation
     * Removes the field from the record associated with key.
     * Returns true if the field was successfully deleted, and false if the key or the field do not exist in the database.
     * 
     * @param key The key of the record
     * @param field The field name to delete
     * @return true if field was deleted, false if key or field doesn't exist
     */
    public boolean delete(String key, String field) {
        if (key == null || field == null) {
            return false;
        }
        
        Map<String, String> record = database.get(key);
        if (record == null) {
            return false;
        }
        
        if (!record.containsKey(field)) {
            return false;
        }
        
        saveStateForUndo();
        String removed = record.remove(field);
        return removed != null;
    }
    
    /**
     * Level 2: Scan operation
     * Returns a list of strings representing the fields of a record associated with the key.
     * The returned list should be in the following format ["field1(value1)", "field2(value2)", ...]
     * where the fields are lexicographically sorted.
     * If specified record doesn't exist, return empty list.
     * 
     * @param key The key of the record
     * @return List of strings in format "field(value)", sorted lexicographically by field name
     */
    public List<String> scan(String key) {
        if (key == null) {
            return new ArrayList<>();
        }
        
        Map<String, String> record = database.get(key);
        if (record == null || record.isEmpty()) {
            return new ArrayList<>();
        }
        
        List<String> result = new ArrayList<>();
        List<String> fields = new ArrayList<>(record.keySet());
        Collections.sort(fields); // Lexicographical sort
        
        for (String field : fields) {
            String value = record.get(field);
            result.add(field + "(" + value + ")");
        }
        
        return result;
    }
    
    /**
     * Level 2: ScanByPrefix operation
     * Returns a list of strings representing some fields of a record associated with the key.
     * Specifically, only fields that start with the prefix should be included.
     * The returned list should be the same format as the Scan operation with the fields sorted in lexicographical order.
     * 
     * @param key The key of the record
     * @param prefix The prefix to match
     * @return List of strings in format "field(value)", sorted lexicographically by field name
     */
    public List<String> scanByPrefix(String key, String prefix) {
        if (key == null || prefix == null) {
            return new ArrayList<>();
        }
        
        Map<String, String> record = database.get(key);
        if (record == null || record.isEmpty()) {
            return new ArrayList<>();
        }
        
        List<String> result = new ArrayList<>();
        List<String> matchingFields = new ArrayList<>();
        
        // Find all fields that start with prefix
        for (String field : record.keySet()) {
            if (field.startsWith(prefix)) {
                matchingFields.add(field);
            }
        }
        
        Collections.sort(matchingFields); // Lexicographical sort
        
        for (String field : matchingFields) {
            String value = record.get(field);
            result.add(field + "(" + value + ")");
        }
        
        return result;
    }
    
    /**
     * Level 3: Helper method to get field value at a specific timestamp
     * Returns the most recent value set before or at the given timestamp, considering TTL
     */
    private String getFieldValueAt(String key, String field, int timestamp) {
        if (key == null || field == null) {
            return null;
        }
        
        Map<String, TreeMap<Integer, FieldValue>> recordHistory = fieldHistory.get(key);
        if (recordHistory == null) {
            return null;
        }
        
        TreeMap<Integer, FieldValue> fieldTimeline = recordHistory.get(field);
        if (fieldTimeline == null || fieldTimeline.isEmpty()) {
            return null;
        }
        
        // Find the most recent entry <= timestamp
        Map.Entry<Integer, FieldValue> entry = fieldTimeline.floorEntry(timestamp);
        if (entry == null) {
            return null;
        }
        
        FieldValue fv = entry.getValue();
        // Check if expired at this timestamp
        if (fv.isExpiredAt(timestamp)) {
            return null;
        }
        
        return fv.value;
    }
    
    /**
     * Level 3: SetAt operation
     * Inserts a field-value pair or updates the value of the field in the record associated with key at the given timestamp.
     * Returns a list of strings representing the fields after the operation (similar to Scan format).
     * 
     * @param key The key of the record
     * @param field The field name
     * @param value The value to set
     * @param timestamp The timestamp of the operation
     * @return List of strings in format "field(value)" after the operation
     */
    public List<String> setAt(String key, String field, String value, int timestamp) {
        if (key == null || field == null || value == null) {
            return new ArrayList<>();
        }
        
        saveStateForUndo();
        
        // Update current database (Level 1 & 2)
        database.computeIfAbsent(key, k -> new HashMap<>()).put(field, value);
        
        // Update history (Level 3)
        Map<String, TreeMap<Integer, FieldValue>> recordHistory = 
            fieldHistory.computeIfAbsent(key, k -> new HashMap<>());
        TreeMap<Integer, FieldValue> fieldTimeline = 
            recordHistory.computeIfAbsent(field, f -> new TreeMap<>());
        fieldTimeline.put(timestamp, new FieldValue(value, null)); // No TTL
        
        // Return scan result at current timestamp
        return scanAt(key, timestamp);
    }
    
    /**
     * Level 3: SetAtWithTtl operation
     * Inserts a field-value pair or updates the value of the field in the record associated with key.
     * Also sets its Time-to-Live starting at timestamp to be ttl.
     * The ttl is the amount of time that this field-value pair should exist in the database,
     * meaning it will be available during the interval: [timestamp, timestamp + ttl]
     * 
     * @param key The key of the record
     * @param field The field name
     * @param value The value to set
     * @param timestamp The timestamp of the operation
     * @param ttl Time-to-live duration
     * @return List of strings in format "field(value)" after the operation
     */
    public List<String> setAtWithTtl(String key, String field, String value, int timestamp, int ttl) {
        if (key == null || field == null || value == null) {
            return new ArrayList<>();
        }
        
        saveStateForUndo();
        
        // Update current database if not expired
        if (timestamp + ttl >= timestamp) { // Valid TTL
            database.computeIfAbsent(key, k -> new HashMap<>()).put(field, value);
        }
        
        // Update history with TTL
        Map<String, TreeMap<Integer, FieldValue>> recordHistory = 
            fieldHistory.computeIfAbsent(key, k -> new HashMap<>());
        TreeMap<Integer, FieldValue> fieldTimeline = 
            recordHistory.computeIfAbsent(field, f -> new TreeMap<>());
        fieldTimeline.put(timestamp, new FieldValue(value, timestamp + ttl));
        
        // Return scan result at current timestamp
        return scanAt(key, timestamp);
    }
    
    /**
     * Level 3: DeleteAt operation
     * The same as Delete, but with timestamp of the operation specified.
     * Should return true if the field existed and was successfully deleted and false if the key didn't exist.
     * 
     * @param key The key of the record
     * @param field The field name to delete
     * @param timestamp The timestamp of the operation
     * @return true if field was deleted, false if key doesn't exist
     */
    public boolean deleteAt(String key, String field, int timestamp) {
        if (key == null || field == null) {
            return false;
        }
        
        Map<String, TreeMap<Integer, FieldValue>> recordHistory = fieldHistory.get(key);
        if (recordHistory == null) {
            return false;
        }
        
        TreeMap<Integer, FieldValue> fieldTimeline = recordHistory.get(field);
        if (fieldTimeline == null || fieldTimeline.isEmpty()) {
            return false;
        }
        
        // Check if field exists at this timestamp
        Map.Entry<Integer, FieldValue> entry = fieldTimeline.floorEntry(timestamp);
        if (entry == null) {
            return false;
        }
        
        FieldValue fv = entry.getValue();
        if (fv.isExpiredAt(timestamp)) {
            return false; // Already expired
        }
        
        saveStateForUndo();
        
        // Mark as deleted by setting a deletion marker (or remove from current database)
        database.computeIfAbsent(key, k -> new HashMap<>()).remove(field);
        
        // Store deletion marker in history
        fieldTimeline.put(timestamp, new FieldValue(null, null)); // null value indicates deletion
        
        return true;
    }
    
    /**
     * Level 3: GetAt operation
     * The same as Get, but with timestamp of the operation specified.
     * 
     * @param key The key of the record
     * @param field The field name
     * @param timestamp The timestamp to query at
     * @return The value of the field at the given timestamp, or null if not found/expired
     */
    public String getAt(String key, String field, int timestamp) {
        return getFieldValueAt(key, field, timestamp);
    }
    
    /**
     * Level 3: ScanAt operation
     * The same as Scan, but with the timestamp of the operation specified.
     * 
     * @param key The key of the record
     * @param timestamp The timestamp to query at
     * @return List of strings in format "field(value)", sorted lexicographically
     */
    public List<String> scanAt(String key, int timestamp) {
        if (key == null) {
            return new ArrayList<>();
        }
        
        Map<String, TreeMap<Integer, FieldValue>> recordHistory = fieldHistory.get(key);
        if (recordHistory == null || recordHistory.isEmpty()) {
            return new ArrayList<>();
        }
        
        // Collect all fields that exist at this timestamp
        Map<String, String> fieldsAtTimestamp = new HashMap<>();
        
        for (Map.Entry<String, TreeMap<Integer, FieldValue>> entry : recordHistory.entrySet()) {
            String field = entry.getKey();
            TreeMap<Integer, FieldValue> fieldTimeline = entry.getValue();
            
            Map.Entry<Integer, FieldValue> latestEntry = fieldTimeline.floorEntry(timestamp);
            if (latestEntry != null) {
                FieldValue fv = latestEntry.getValue();
                // Check if expired
                if (!fv.isExpiredAt(timestamp) && fv.value != null) {
                    fieldsAtTimestamp.put(field, fv.value);
                }
            }
        }
        
        // Format and sort
        List<String> result = new ArrayList<>();
        List<String> fields = new ArrayList<>(fieldsAtTimestamp.keySet());
        Collections.sort(fields);
        
        for (String field : fields) {
            String value = fieldsAtTimestamp.get(field);
            result.add(field + "(" + value + ")");
        }
        
        return result;
    }
    
    /**
     * Level 3: ScanPrefixAt operation
     * The same as ScanByPrefix, but with the timestamp of the operation specified.
     * 
     * @param key The key of the record
     * @param prefix The prefix to match
     * @param timestamp The timestamp to query at
     * @return List of strings in format "field(value)", sorted lexicographically
     */
    public List<String> scanPrefixAt(String key, String prefix, int timestamp) {
        if (key == null || prefix == null) {
            return new ArrayList<>();
        }
        
        Map<String, TreeMap<Integer, FieldValue>> recordHistory = fieldHistory.get(key);
        if (recordHistory == null || recordHistory.isEmpty()) {
            return new ArrayList<>();
        }
        
        // Collect fields that start with prefix and exist at this timestamp
        Map<String, String> matchingFields = new HashMap<>();
        
        for (Map.Entry<String, TreeMap<Integer, FieldValue>> entry : recordHistory.entrySet()) {
            String field = entry.getKey();
            if (!field.startsWith(prefix)) {
                continue;
            }
            
            TreeMap<Integer, FieldValue> fieldTimeline = entry.getValue();
            Map.Entry<Integer, FieldValue> latestEntry = fieldTimeline.floorEntry(timestamp);
            if (latestEntry != null) {
                FieldValue fv = latestEntry.getValue();
                // Check if expired
                if (!fv.isExpiredAt(timestamp) && fv.value != null) {
                    matchingFields.put(field, fv.value);
                }
            }
        }
        
        // Format and sort
        List<String> result = new ArrayList<>();
        List<String> fields = new ArrayList<>(matchingFields.keySet());
        Collections.sort(fields);
        
        for (String field : fields) {
            String value = matchingFields.get(field);
            result.add(field + "(" + value + ")");
        }
        
        return result;
    }
    
    /**
     * Level 4: Undo operation
     * Restores the database to the previous state before the last operation.
     * 
     * @return true if undo was successful, false if there's nothing to undo
     */
    public boolean undo() {
        if (undoStack.isEmpty()) {
            return false;
        }
        
        // Save current state to redo stack
        redoStack.push(new DatabaseState(database, fieldHistory));
        
        // Restore previous state
        DatabaseState previousState = undoStack.pop();
        restoreState(previousState);
        
        return true;
    }
    
    /**
     * Level 4: Redo operation
     * Restores the database to the state after the last undo operation.
     * 
     * @return true if redo was successful, false if there's nothing to redo
     */
    public boolean redo() {
        if (redoStack.isEmpty()) {
            return false;
        }
        
        // Save current state to undo stack
        undoStack.push(new DatabaseState(database, fieldHistory));
        
        // Restore next state
        DatabaseState nextState = redoStack.pop();
        restoreState(nextState);
        
        return true;
    }
    
    // Test/demo method
    public static void main(String[] args) {
        KeyValueDatabase db = new KeyValueDatabase();
        
        // Test Level 1 operations
        System.out.println("=== Level 1 Tests ===");
        
        // Test Set
        db.set("user1", "name", "Alice");
        db.set("user1", "email", "alice@example.com");
        db.set("user2", "name", "Bob");
        
        // Test Get
        System.out.println("get(user1, name): " + db.get("user1", "name")); // Should print: Alice
        System.out.println("get(user1, email): " + db.get("user1", "email")); // Should print: alice@example.com
        System.out.println("get(user1, age): " + db.get("user1", "age")); // Should print: null
        System.out.println("get(user3, name): " + db.get("user3", "name")); // Should print: null
        
        // Test Set (update existing field)
        db.set("user1", "name", "Alice Updated");
        System.out.println("get(user1, name) after update: " + db.get("user1", "name")); // Should print: Alice Updated
        
        // Test Delete
        System.out.println("delete(user1, email): " + db.delete("user1", "email")); // Should print: true
        System.out.println("get(user1, email) after delete: " + db.get("user1", "email")); // Should print: null
        System.out.println("delete(user1, age): " + db.delete("user1", "age")); // Should print: false (field doesn't exist)
        System.out.println("delete(user3, name): " + db.delete("user3", "name")); // Should print: false (key doesn't exist)
        
        // Test Level 2 operations
        System.out.println("\n=== Level 2 Tests ===");
        
        // Set up test data
        db.set("user1", "name", "Alice");
        db.set("user1", "email", "alice@example.com");
        db.set("user1", "age", "30");
        db.set("user1", "address", "123 Main St");
        db.set("user1", "phone", "555-1234");
        
        // Test Scan
        List<String> scanResult = db.scan("user1");
        System.out.println("scan(user1): " + scanResult);
        // Should print: [address(123 Main St), age(30), email(alice@example.com), name(Alice), phone(555-1234)]
        
        // Test Scan with non-existent key
        List<String> emptyScan = db.scan("user999");
        System.out.println("scan(user999): " + emptyScan); // Should print: []
        
        // Test ScanByPrefix
        List<String> prefixResult = db.scanByPrefix("user1", "a");
        System.out.println("scanByPrefix(user1, 'a'): " + prefixResult);
        // Should print: [address(123 Main St), age(30)]
        
        List<String> prefixResult2 = db.scanByPrefix("user1", "e");
        System.out.println("scanByPrefix(user1, 'e'): " + prefixResult2);
        // Should print: [email(alice@example.com)]
        
        List<String> prefixResult3 = db.scanByPrefix("user1", "xyz");
        System.out.println("scanByPrefix(user1, 'xyz'): " + prefixResult3);
        // Should print: []
        
        // Test Level 3 operations
        System.out.println("\n=== Level 3 Tests ===");
        
        KeyValueDatabase db3 = new KeyValueDatabase();
        
        // Test SetAt
        List<String> setAtResult = db3.setAt("user1", "name", "Alice", 10);
        System.out.println("setAt(user1, name, Alice, 10): " + setAtResult);
        
        db3.setAt("user1", "email", "alice@example.com", 15);
        db3.setAt("user1", "age", "30", 20);
        
        // Test GetAt
        System.out.println("getAt(user1, name, 10): " + db3.getAt("user1", "name", 10)); // Should print: Alice
        System.out.println("getAt(user1, name, 5): " + db3.getAt("user1", "name", 5)); // Should print: null (before creation)
        System.out.println("getAt(user1, email, 20): " + db3.getAt("user1", "email", 20)); // Should print: alice@example.com
        
        // Test ScanAt
        List<String> scanAtResult = db3.scanAt("user1", 25);
        System.out.println("scanAt(user1, 25): " + scanAtResult);
        // Should print: [age(30), email(alice@example.com), name(Alice)]
        
        // Test SetAtWithTtl
        db3.setAtWithTtl("user1", "temp", "temporary", 30, 10); // Expires at 40
        System.out.println("getAt(user1, temp, 35): " + db3.getAt("user1", "temp", 35)); // Should print: temporary
        System.out.println("getAt(user1, temp, 45): " + db3.getAt("user1", "temp", 45)); // Should print: null (expired)
        
        // Test ScanPrefixAt
        List<String> scanPrefixResult = db3.scanPrefixAt("user1", "a", 25);
        System.out.println("scanPrefixAt(user1, 'a', 25): " + scanPrefixResult);
        // Should print: [age(30)] (only fields starting with 'a')
        
        // Test DeleteAt
        System.out.println("deleteAt(user1, email, 50): " + db3.deleteAt("user1", "email", 50)); // Should print: true
        System.out.println("getAt(user1, email, 55): " + db3.getAt("user1", "email", 55)); // Should print: null (deleted)
        System.out.println("getAt(user1, email, 45): " + db3.getAt("user1", "email", 45)); // Should print: alice@example.com (before deletion)
        
        // Test Level 4 operations
        System.out.println("\n=== Level 4 Tests ===");
        
        KeyValueDatabase db4 = new KeyValueDatabase();
        
        db4.set("user1", "name", "Alice");
        db4.set("user1", "email", "alice@example.com");
        System.out.println("After setting name and email:");
        System.out.println("  get(user1, name): " + db4.get("user1", "name"));
        System.out.println("  get(user1, email): " + db4.get("user1", "email"));
        
        // Test Undo
        System.out.println("\nUndo last operation (delete email):");
        boolean undoResult = db4.undo();
        System.out.println("  undo(): " + undoResult);
        System.out.println("  get(user1, name): " + db4.get("user1", "name"));
        System.out.println("  get(user1, email): " + db4.get("user1", "email"));
        
        // Test Redo
        System.out.println("\nRedo (restore email):");
        boolean redoResult = db4.redo();
        System.out.println("  redo(): " + redoResult);
        System.out.println("  get(user1, name): " + db4.get("user1", "name"));
        System.out.println("  get(user1, email): " + db4.get("user1", "email"));
        
        // Test multiple undos
        System.out.println("\nUndo again (remove email):");
        db4.undo();
        System.out.println("  get(user1, email): " + db4.get("user1", "email"));
        
        System.out.println("\nUndo again (remove name):");
        db4.undo();
        System.out.println("  get(user1, name): " + db4.get("user1", "name"));
        
        System.out.println("\nTry undo when nothing to undo:");
        System.out.println("  undo(): " + db4.undo());
    }
}

