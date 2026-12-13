package debugging;

import java.math.BigDecimal;
import java.util.*;

/**
 * KARAT PRACTICE MODE — DEBUGGING EXERCISE 01 (DO NOT PEEK SOLUTIONS BEFORE ATTEMPTING!)
 *
 * Symptom reported in production:
 * 1) Customers report withdrawals return true/succeed on the receipt, yet balance never drops!
 * 2) Duplicate accounts appear in Set<BankAccount> even when accountNumber is identical.
 * 3) Calling getLastTransactionAmount(acct) throws NullPointerException on newly opened accounts.
 *
 * Task: Spot ALL bugs across these interacting classes, state your hypothesis aloud,
 * explain why each happens, and propose the minimal Java 21 fix + unit test cases.
 */
public class PracticeBrokenAccountService {

    static class BankAccount {
        private final String accountNumber;
        private BigDecimal balance;
        private final List<BigDecimal> transactions = new ArrayList<>();

        BankAccount(String accountNumber, BigDecimal openingBalance) {
            this.accountNumber = accountNumber;
            this.balance = openingBalance;
        }

        public String getAccountNumber() { return accountNumber; }
        public BigDecimal getBalance() { return balance; }
        public List<BigDecimal> getTransactions() { return transactions; }

        public void deposit(BigDecimal amount) {
            balance.add(amount); // BUG HINT 1: Look closely at BigDecimal immutability!
            transactions.add(amount);
        }

        public boolean withdraw(BigDecimal amount) {
            if (amount.compareTo(balance) > 0) {
                return false;
            }
            balance.subtract(amount); // BUG HINT 2!
            transactions.add(amount.negate());
            return true;
        }

        // BUG HINT 3: equals implemented WITHOUT hashCode, plus check case/null!
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BankAccount that)) return false;
            return accountNumber.equals(that.accountNumber);
        }
    }

    static BigDecimal getLastTransactionAmount(BankAccount account) {
        return account.getTransactions().stream()
            .reduce((first, second) -> second)
            .orElse(null) // BUG HINT 4: returning null causes caller .abs() to NPE!
            .abs();
    }

    public static void main(String[] args) {
        BankAccount a1 = new BankAccount("CITI-001", new BigDecimal("1000.00"));
        BankAccount a2 = new BankAccount("CITI-001", new BigDecimal("1000.00"));

        a1.withdraw(new BigDecimal("250.00"));
        System.out.println("Expected balance 750.00, Actual = " + a1.getBalance());

        Set<BankAccount> accounts = new HashSet<>();
        accounts.add(a1);
        accounts.add(a2);
        System.out.println("Expected Set size 1, Actual = " + accounts.size());

        BankAccount emptyAcct = new BankAccount("CITI-002", BigDecimal.ZERO);
        System.out.println("About to trigger NPE on emptyAcct...");
        System.out.println(getLastTransactionAmount(emptyAcct));
    }
}
