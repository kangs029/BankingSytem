import java.util.*;

/**
 * Key-Value Database System
 * 
 * Level 1: Basic operations - Set, Get, Delete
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
    }
}

