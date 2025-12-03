import java.util.*;

public class BankingSystem {

    public static class Account {
        private final String accountId;
        private int balance;
        private int outgoing;  
        private final Map<Integer, Integer> balanceLog; // timestamp -> balance snapshot

        public Account(String accountId, int createdAt) {
            this.accountId = accountId;
            this.balance = 0;
            this.outgoing = 0;
            this.balanceLog = new HashMap<>();
            this.balanceLog.put(createdAt, this.balance);
        }

        public String getAccountId() {
             return accountId; 
        }
        public int getBalance() {
             return balance; 
        }
        public int getOutgoing() {
            return outgoing; 
        }

        public void deposit(int timestamp, int amount) {
            if (amount < 0) throw new IllegalArgumentException("amount must be non-negative");
            this.balance += amount;
            this.balanceLog.put(timestamp, this.balance);
        }

        public boolean withdraw(int timestamp, int amount) {
            if (amount < 0) throw new IllegalArgumentException("amount must be non-negative");
            if (this.balance < amount) return false;
            this.balance -= amount;
            this.outgoing += amount;
            this.balanceLog.put(timestamp, this.balance);
            return true;
        }
    }

    public static class AccountSummary{
        final String accountId;
        final long outgoing;

        public AccountSummary(String accountId, int outgoing) {
            this.accountId = accountId;
            this.outgoing = outgoing;
        }
        @Override
        public String toString() {
            return accountId + "(" + outgoing + ")";
        }
    }
    /*
    Comparator to sort AccountSummary:
        - Primary: outgoing desc
        - Secondary: accountId asc (alphabetical)
     */ 
    public static class topSpendersComparator implements Comparator<AccountSummary>{

        @Override
        public int compare(AccountSummary acc1, AccountSummary acc2) {
            if(acc1.outgoing>acc2.outgoing){
                return -1;
            }else if(acc1.outgoing<acc2.outgoing){
                return 1;
            }else{
                return acc1.accountId.compareTo(acc2.accountId);
            }
        }
    }
  
    private final Map<String, Account> accounts = new HashMap<>();

    /**
     * Create account with balance 0. Returns true if created, false if already exists.
     */
    public boolean createAccount(int timestamp, String accountId) {
        if (accountId == null) return false;
        if (accounts.containsKey(accountId)) return false;

        Account a = new Account(accountId, timestamp);
        accounts.put(accountId, a);
        return true;
    }

    /**
     * Deposit amount into account. Returns new balance or null if account missing.
     */
    public Integer deposit(int timestamp, String accountId, int amount) {
        if (accountId == null || amount < 0) return null;
        if(!accounts.containsKey(accountId)) return null;

        Account acc = accounts.get(accountId);
        if (acc == null) return null;

        acc.deposit(timestamp, amount);
        return acc.getBalance();
    }

    /**
     * Transfer amount from source to target. Returns new source balance or null on failure.
     */
    public Integer transfer(int timestamp, String sourceId, String targetId, int amount) {
        if (sourceId == null || targetId == null) return null;
        if (sourceId.equals(targetId)) return null;
        if (amount < 0) return null;

        Account src = accounts.get(sourceId);
        Account tgt = accounts.get(targetId);
        if (src == null || tgt == null) return null;
        if (src.getBalance() < amount) return null;

        src.withdraw(timestamp, amount);
        tgt.deposit(timestamp, amount);
        return src.getBalance();
    }

       /**
     * Returns top n spenders formatted as "<accountId>(<outgoing>)".
     * If less than n accounts exist, return all.
     */
    public List<String> topSpenders(int timestamp, int n) {
        List<AccountSummary> summaries = new ArrayList<>();
        for (Account a : accounts.values()) {
            summaries.add(new AccountSummary(a.getAccountId(), a.getOutgoing()));
        }

        summaries.sort(new topSpendersComparator());

        List<String> result = new ArrayList<>();
        int limit = Math.min(n, summaries.size());
        for (int i = 0; i < limit; i++) {
            result.add(summaries.get(i).toString());
        }
        return result;
    }

    // Simple demo
    public static void main(String[] args) {
        BankingSystem bank = new BankingSystem();

        System.out.println(bank.createAccount(1, "alice"));
        System.out.println(bank.createAccount(2, "bob"));
        System.out.println(bank.createAccount(3, "carol"));
        System.out.println(bank.createAccount(4, "carol"));//acc already exist

        System.out.println(bank.deposit(5, "alice", 1000));
        System.out.println(bank.deposit(6, "bob", 500));
        System.out.println(bank.deposit(7, "carol", 200));
        System.out.println(bank.deposit(8, "shyam", 200));//acc doesn't exits

        System.out.println(bank.transfer(9, "alice", "bob", 300));
        System.out.println(bank.transfer(10, "alice", "carol", 200));
        System.out.println(bank.transfer(11, "bob", "carol", 100));  
        System.out.println(bank.transfer(12, "bob", "shyam", 100)); //acc doesn't exits
        System.out.println(bank.transfer(13, "bob", "carol", 800));  //src amount is less
        System.out.println(bank.transfer(14, "bob", "bob", 100));  //src and target same account

        System.out.println(bank.topSpenders(15,2));

    }
}


