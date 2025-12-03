import java.util.*;

public class BankingSystem {

    public static class Account {
        private final String accountId;
        private int balance;
        private int outgoing;  
        private final TreeMap<Integer, Integer> balanceLog; // timestamp -> balance snapshot

        public Account(String accountId, int createdAt) {
            this.accountId = accountId;
            this.balance = 0;
            this.outgoing = 0;
            this.balanceLog = new TreeMap<>();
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

    public static class ScheduledPayment {
        public final String id;
        public String accountId;
        public final int amount;
        public final int executeAt;
        public final int createdAt;
        public boolean cancelled;
        public boolean executed;

        public ScheduledPayment(String id, String accountId, int amount, int executeAt, int createdAt) {
            this.id = id;
            this.accountId = accountId;
            this.amount = amount;
            this.executeAt = executeAt;
            this.createdAt = createdAt;
            this.cancelled = false;
            this.executed = false;
        }
    }
  
    private final Map<String, Account> accounts = new HashMap<>();

    private final TreeMap<Integer, List<ScheduledPayment>> scheduledByTime = new TreeMap<>(); //execution time -> schedulaedPayment
    private final Map<String, ScheduledPayment> scheduledById = new HashMap<>(); // lookup by payment id
    private int paymentId = 1;

    /**
     * Create account with balance 0. Returns true if created, false if already exists.
     */
    public boolean createAccount(int timestamp, String accountId) {
        processScheduledPayments(timestamp);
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
        processScheduledPayments(timestamp);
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
        processScheduledPayments(timestamp);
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
        processScheduledPayments(timestamp);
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
    /**
        -> Schedule a payment to be performed at timestamp + delay.
        -> Returns "payment<N>" or null if account doesn't exist.

        IMPORTANT: 
        ->Successful payments should be considered outgoing transactions and include in TopSpenders operation.
        ->Scheduled payments should be processed before any other transactions at the given timestamp.
        ->If an account needs to perform several scheduled payments simultaneously,they should be processed in order of creation
         - e.g., "payment1"should be processed before "payment2"
     */
    public Optional<String> schedulePayment(int timestamp, String accountId, int amount, int delay) {
        processScheduledPayments(timestamp);

        if (accountId == null || amount < 0 || delay < 0) return null;
        Account a = accounts.get(accountId);
        if (a == null) return null;

        String pid = "payment" + paymentId++;
        int executeAt = timestamp + delay;
        ScheduledPayment sp = new ScheduledPayment(pid, accountId, amount, executeAt, timestamp);

        //sorted by i)secheuledtimeStamp since treeMap else ii)by creationid since pid is incremeting
        scheduledByTime.computeIfAbsent(executeAt, k -> new ArrayList<>()).add(sp);
        scheduledById.put(pid, sp);
        return  Optional.of(pid);
    }

    private void processScheduledPayments(int currentTimestamp) {
        List<ScheduledPayment> list = scheduledByTime.get(currentTimestamp);
        if (list == null || list.isEmpty()) return;

        for (ScheduledPayment sp : list) {
            if (sp.executed) continue; 
            if (sp.cancelled) {
                sp.executed = true;
                continue;
            }
            Account acc = accounts.get(sp.accountId);
            if(acc==null){
                sp.executed = true;
                continue;
            } 
            acc.withdraw(currentTimestamp, sp.amount);
            sp.executed = true;
        }
        // All processed for currentTimeStamp -> remove from map
        scheduledByTime.remove(currentTimestamp);
    }

    /**
       ->Cancel a scheduled payment. Returns true if canceled successfully.
       ->Returns false if payment doesn't exist, already cancelled or executed, or accountId mismatches.
     
        Note:
        -> scheduled payments at timestamp T are processed before any CancelPayment with timestamp T,
     */
    public boolean cancelPayment(int timestamp, String accountId, String cancelPaymentId) {
        processScheduledPayments(timestamp);

        ScheduledPayment sp = scheduledById.get(cancelPaymentId);
        if (sp == null) return false;
        if (sp.executed) return false;
        if (sp.cancelled) return false;
        if (!sp.accountId.equals(accountId)) return false;

        sp.cancelled = true;
        return true;
    }

    /*
      Returns true if merge is successful, otherwise false.
     
      Failure cases:
       - accountId1 equals accountId2
       - either account does not exist
     
      Merge rules:
       - Balance of accountId2 is added to balance of accountId1
       - Outgoing of both accounts is combined under accountId1
       - Balance history (balanceLog) of accountId2 is inherited by accountId1
       - All pending scheduled payments for accountId2 are reassigned to accountId1
       - After merge, accountId2 is removed from the system
       - Past scheduled payments referencing accountId2 must be queryable via accountId1
     
      topSpenders should treat the merged account as a single combined account.
     */
    public boolean mergeAccounts(int timestamp, String accountId1, String accountId2) {
        processScheduledPayments(timestamp);

        if (accountId1 == null || accountId2 == null) return false;
        if (accountId1.equals(accountId2)) return false;

        Account acc1 = accounts.get(accountId1);
        Account acc2 = accounts.get(accountId2);

        if (acc1 == null || acc2 == null) return false;

        acc1.balance += acc2.balance;
        acc1.outgoing += acc2.outgoing;
    
        // only overwrite if acc1 had no logged entry at this timestamp
        for (Map.Entry<Integer, Integer> entry : acc2.balanceLog.entrySet()) {
            acc1.balanceLog.putIfAbsent(entry.getKey(), entry.getValue());
        }

        //Move all scheduled payments from acc2 → acc1
        for (List<ScheduledPayment> list : scheduledByTime.values()) {
            for (ScheduledPayment sp : list) {
                if (sp.accountId.equals(acc2.accountId) && !sp.executed) {
                    sp.accountId = acc1.accountId;
                }
            }
        }

        //Update scheduledById lookup as well
        for (ScheduledPayment sp : scheduledById.values()) {
            if (sp.accountId.equals(acc2.accountId) && !sp.executed) {
                sp.accountId = acc1.accountId;
            }
        }
        //Remove acc2
        accounts.remove(accountId2);
        return true;
    }

    /*
      Returns the account balance for the given accountId at a historical time 'timeAt'.
     
      Behavior:
       - If the account never existed at timeAt, returns null
       - Returns the balance AFTER all operations at timeAt have been processed
       - Finds the most recent balanceLog entry <= timeAt
       - If the account was merged into another account, the merged account inherits the full balance history and must return correct historical balances
     */
    public Integer getBalance(int timestamp, String accountId, int timeAt) {
        processScheduledPayments(timestamp);

        Account acc = accounts.get(accountId);
        if (acc == null) return null;

        Map.Entry<Integer, Integer> entry = acc.balanceLog.floorEntry(timeAt);
        if (entry == null) return null;
        return entry.getValue();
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

        Optional<String> p1 = bank.schedulePayment(16, "alice", 200, 5);
        System.out.println("schedulePayment for alice at 21 -> " + p1);

        Optional<String> p2 = bank.schedulePayment(17, "bob", 300, 6);
        System.out.println("schedulePayment for alice at 23 -> " + p2);

        Optional<String> p3 = bank.schedulePayment(18, "alice", 100, 3);
        System.out.println("schedulePayment for alice at 21 -> " + p3);

        Optional<String> p4 = bank.schedulePayment(19, "carol", 150, 1);
        System.out.println("schedulePayment for carol at 20 -> " + p4);

        Optional<String> pX = bank.schedulePayment(20, "dave", 50, 1);
        System.out.println("schedulePayment for dave -> " + pX + " (account doesn't exist)");

        boolean cancelP2Before = bank.cancelPayment(21, "bob", p2.get());
        System.out.println("cancelPayment(21, bob, p2) -> " + cancelP2Before + " (expected true)");

        // Scheduled payments at 20 are executed BEFORE this deposit.
        System.out.println("deposit(20, alice, 0) -> " + bank.deposit(20, "alice", 10));

        // should be false (processed before Cancel)
        boolean cancelP4AtExec = bank.cancelPayment(20, "carol", p4.get());
        System.out.println("cancelPayment(20, carol, p4) -> " + cancelP4AtExec + " (expected false if p4 already executed)");

        // should be processed in creation order:p1 executes before p3
        System.out.println("deposit(21, alice, 0) -> " + bank.deposit(21, "alice", 0));

        //try cancelling p1 after it's executed -> should be false
        boolean cancelP1After = p1.isPresent() && bank.cancelPayment(22, "alice", p1.get());
        System.out.println("cancelPayment(22, alice, p1) -> " + cancelP1After + " (expected false, already executed)");


        System.out.println("\nTop spenders at 24: " + bank.topSpenders(24, 3));

        System.out.println("\nMerging bob into alice at t=30 => " + bank.mergeAccounts(30, "alice", "bob"));

        System.out.println("alice balance after merge: " + bank.getBalance(31, "alice", 31));

        System.out.println("bob should no longer exist => " + bank.getBalance(31, "bob", 31));

        System.out.println("\nCheck historical balance of bob (inherited by alice):");
        System.out.println("balance at t=6 (bob deposit 500) => " + bank.getBalance(32, "alice", 6));

        System.out.println("\nTop spenders after merge: "+bank.topSpenders(33, 3));

    }
}


