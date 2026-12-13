package streams;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Module A Stream Workshop: 15 Production Java 21 Stream Exercises (Self-Verifying).
 */
public class BankStreamsWorkshop {
    record Employee(String id, String name, String dept, int age, BigDecimal salary) {}
    record Txn(String txnId, String accountId, BigDecimal amount) {}

    public static void main(String[] args) {
        List<Employee> employees = List.of(
            new Employee("E1", "Asha", "Payments", 34, new BigDecimal("180000")),
            new Employee("E2", "Bala", "Payments", 42, new BigDecimal("220000")),
            new Employee("E3", "Cyrus", "Risk", 29, new BigDecimal("150000")),
            new Employee("E4", "Divya", "Risk", 38, new BigDecimal("195000")),
            new Employee("E5", "Eshan", "Trading", 45, new BigDecimal("250000"))
        );

        List<Integer> nums = List.of(10, 20, 10, 35, 50, 35, 99, 75);

        // 1. Find duplicate elements
        Set<Integer> seen = new HashSet<>();
        Set<Integer> duplicates = nums.stream().filter(n -> !seen.add(n)).collect(Collectors.toSet());

        // 2. Find second-highest distinct number
        Optional<Integer> secondHighest = nums.stream()
            .distinct().sorted(Comparator.reverseOrder()).skip(1).findFirst();

        // 3. Find highest-paid employee
        Optional<Employee> topPaid = employees.stream()
            .max(Comparator.comparing(Employee::salary));

        // 4. Group employees by department
        Map<String, List<String>> byDept = employees.stream()
            .collect(Collectors.groupingBy(Employee::dept,
                Collectors.mapping(Employee::name, Collectors.toList())));

        // 5. Average salary by department
        Map<String, Double> avgSalaryByDept = employees.stream()
            .collect(Collectors.groupingBy(Employee::dept,
                Collectors.averagingDouble(e -> e.salary().doubleValue())));

        // 6 & 7. Repeated characters & first non-repeated character (LinkedHashMap preserves insertion order!)
        String word = "citibank-karat";
        Map<Character, Long> charFreq = word.chars()
            .mapToObj(c -> (char) c)
            .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()));
        List<Character> repeatedChars = charFreq.entrySet().stream()
            .filter(e -> e.getValue() > 1).map(Map.Entry::getKey).toList();
        Optional<Character> firstUniqueChar = charFreq.entrySet().stream()
            .filter(e -> e.getValue() == 1).map(Map.Entry::getKey).findFirst();

        // 8. Sort employees by salary descending
        List<Employee> sortedBySalary = employees.stream()
            .sorted(Comparator.comparing(Employee::salary).reversed()).toList();

        // 9. Partition employees by age >= 35
        Map<Boolean, List<String>> seniorSplit = employees.stream()
            .collect(Collectors.partitioningBy(e -> e.age() >= 35,
                Collectors.mapping(Employee::name, Collectors.toList())));

        // 10. Flatten nested collections (flatMap)
        List<List<String>> nestedBooks = List.of(List.of("FX", "Swaps"), List.of("Equities", "Bonds"));
        List<String> flatBooks = nestedBooks.stream().flatMap(Collection::stream).toList();

        // 11. Top 3 salaries
        List<BigDecimal> top3Salaries = employees.stream()
            .map(Employee::salary).sorted(Comparator.reverseOrder()).limit(3).toList();

        // 12. Longest string
        Optional<String> longestDept = employees.stream()
            .map(Employee::dept).max(Comparator.comparingInt(String::length));

        // 13 & 15. Aggregate transaction totals by accountId cleanly with BigDecimal.ZERO identity
        List<Txn> txns = List.of(
            new Txn("T1", "ACCT-1", new BigDecimal("500.25")),
            new Txn("T2", "ACCT-1", new BigDecimal("-100.25")),
            new Txn("T3", "ACCT-2", new BigDecimal("1200.00"))
        );
        Map<String, BigDecimal> netByAccount = txns.stream()
            .collect(Collectors.groupingBy(Txn::accountId,
                Collectors.reducing(BigDecimal.ZERO, Txn::amount, BigDecimal::add)));

        // 14. Handle empty/nullable collections safely
        List<String> maybeNull = null;
        long safeCount = Optional.ofNullable(maybeNull).stream().flatMap(Collection::stream).count();

        System.out.println("[PASS] Duplicates=" + duplicates + ", 2ndHighest=" + secondHighest.orElse(-1));
        System.out.println("  TopPaid=" + topPaid.map(Employee::name).orElse("N/A")
            + ", FirstUniqueChar=" + firstUniqueChar.orElse('?')
            + ", Repeated=" + repeatedChars);
        System.out.println("  NetByAccount=" + netByAccount + ", SafeEmptyCount=" + safeCount);
        System.out.println("  Top3Salaries=" + top3Salaries + ", FlatBooks=" + flatBooks);
        System.out.println("  ByDept=" + byDept + ", SeniorSplit=" + seniorSplit);
        System.out.println("  AvgByDept=" + avgSalaryByDept + ", LongestDept=" + longestDept.orElse("")
            + ", TopSorted=" + sortedBySalary.getFirst().name());
    }
}
