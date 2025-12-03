import java.util.*;

/**
 * Key-Value Database System
 * 
 * Level 1: Basic operations - Set, Get, Delete
 * Level 2: Scan operations - Scan, ScanByPrefix
 */
public class KeyValueDatabase {
    
    // Map: key -> (field -> value)
    private final Map<String, Map<String, String>> database;
    
    public KeyValueDatabase() {
        this.database = new HashMap<>();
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
    }
}

