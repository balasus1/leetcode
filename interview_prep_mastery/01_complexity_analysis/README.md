# Section 1: Complexity Analysis & Big-O Mastery

Understanding computational complexity is the foundational skill tested in every FAANG/Tier-1 technical interview. Interviewers expect you to proactively state Time and Space complexity for both brute-force and optimal solutions, derive them using mathematical invariants, and discuss trade-offs (e.g., CPU cache locality, auxiliary memory vs. in-place modification).

---

## 1. Introduction to Asymptotic Analysis & Big-O

### The Big-Three Asymptotic Notations
1. **Big O ($O$) - Asymptotic Upper Bound**: Represents the worst-case scenario (upper limit on growth rate). E.g., $f(n) = O(g(n))$ if $\exists c > 0, n_0 \ge 0$ such that $f(n) \le c \cdot g(n)$ for all $n \ge n_0$.
2. **Big Omega ($\Omega$) - Asymptotic Lower Bound**: Represents the best-case scenario.
3. **Big Theta ($\Theta$) - Asymptotic Tight Bound**: When an algorithm's upper and lower bounds grow at the same rate ($f(n) = \Theta(g(n)) \iff f(n) = O(g(n)) \text{ and } f(n) = \Omega(g(n))$).

### Common Complexity Classes (Ordered from Fastest to Slowest)
| Notation | Name | Typical Example |
| :--- | :--- | :--- |
| $O(1)$ | Constant | Array index lookup, Hash table lookup (average), push/pop on stack |
| $O(\log n)$ | Logarithmic | Binary search, balanced BST search, GCD Euclidean algorithm |
| $O(\sqrt{n})$ | Square Root | Primality test, integer factorization |
| $O(n)$ | Linear | Single pass scan, string reversal, array search |
| $O(n \log n)$ | Linearithmic | Merge Sort, QuickSort (average), Heap Sort |
| $O(n^2)$ | Quadratic | Nested loops, Bubble/Selection/Insertion sort, naive pairs comparison |
| $O(n^3)$ | Cubic | Matrix multiplication (naive), all triplets search |
| $O(2^n)$ | Exponential | Recursive Fibonacci, generating all subsets (power set) |
| $O(n!)$ | Factorial | Generating all string permutations, Traveling Salesperson (brute-force) |

---

## 2. Deep Dive: Nested Loop Challenges (Mathematical Derivations)

### Challenge 1: Nested Loop with Addition
```java
for (int i = 0; i < n; i++) {
    for (int j = 0; j < n; j++) {
        // O(1) statement
    }
}
```
- **Derivation**: Outer loop executes $n$ times. For every iteration of $i$, inner loop executes $n$ times.
$$\text{Total operations} = \sum_{i=0}^{n-1} n = n \times n = n^2 \implies \mathbf{O(n^2)}$$

---

### Challenge 2: Nested Loop with Subtraction (Dependent Bound)
```java
for (int i = 0; i < n; i++) {
    for (int j = i; j < n; j++) {
        // O(1) statement
    }
}
```
- **Derivation**: When $i = 0$, inner loop runs $n$ times; when $i = 1$, $n-1$ times $\dots$ when $i = n-1$, $1$ time.
$$\text{Total operations} = n + (n-1) + (n-2) + \dots + 1 = \frac{n(n+1)}{2} = \frac{n^2}{2} + \frac{n}{2} \implies \mathbf{O(n^2)}$$

---

### Challenge 3: Nested Loop with Multiplication (Logarithmic Inner Loop)
```java
for (int i = 1; i <= n; i++) {
    for (int j = 1; j <= n; j *= 2) {
        // O(1) statement
    }
}
```
- **Derivation**: Outer loop runs $n$ times. In the inner loop, $j$ takes values $1, 2, 4, 8, \dots, 2^k \le n$. Thus $k = \lfloor \log_2 n \rfloor + 1$ iterations.
$$\text{Total operations} = n \times (\log_2 n + 1) \implies \mathbf{O(n \log n)}$$

---

### Challenge 4: Nested Loop with Multiplication - Basic (Logarithmic Outer & Inner)
```java
for (int i = 1; i <= n; i *= 2) {
    for (int j = 1; j <= n; j *= 2) {
        // O(1) statement
    }
}
```
- **Derivation**: Outer loop runs $\log_2 n$ times. Inner loop runs $\log_2 n$ times for each outer step.
$$\text{Total operations} = (\log_2 n) \times (\log_2 n) = (\log_2 n)^2 \implies \mathbf{O(\log^2 n)}$$

---

### Challenge 5: Nested Loop with Multiplication - Intermediate (Dependent Multiplication)
```java
for (int i = 1; i <= n; i *= 2) {
    for (int j = 1; j <= i; j++) {
        // O(1) statement
    }
}
```
- **Derivation**: $i$ takes values $1, 2, 4, 8, \dots, 2^k$ where $2^k \le n$. The inner loop runs $i$ times.
$$\text{Total operations} = 1 + 2 + 4 + 8 + \dots + 2^k = 2^{k+1} - 1 < 2 \cdot n \implies \mathbf{O(n)}$$
*Key Interview Insight*: Even though there is a nested loop, the geometric series sum converges to $2n - 1$, making it linear $O(n)$, NOT $O(n \log n)$.

---

### Challenge 6: Nested Loop with Multiplication - Advanced (Inverse Step)
```java
for (int i = n; i > 0; i /= 2) {
    for (int j = 0; j < i; j++) {
        // O(1) statement
    }
}
```
- **Derivation**: $i$ starts at $n$, then $n/2, n/4, \dots, 1$.
$$\text{Total operations} = n + \frac{n}{2} + \frac{n}{4} + \dots + 1 = n \left(1 + \frac{1}{2} + \frac{1}{4} + \dots\right) \le 2n \implies \mathbf{O(n)}$$

---

### Challenge 7: Nested Loop with Multiplication - Pro (Square Step)
```java
for (int i = 2; i <= n; i = i * i) {
    for (int j = 1; j <= n; j++) {
        // O(1) statement
    }
}
```
- **Derivation**: $i$ sequences as $2, 2^2, 2^4, 2^8, \dots, 2^{2^k} \le n$. Taking logarithm twice: $2^k \le \log_2 n \implies k \le \log_2(\log_2 n)$.
- Outer loop runs $O(\log \log n)$ times. Inner loop runs $n$ times.
$$\text{Total operations} = n \cdot \log(\log n) \implies \mathbf{O(n \log \log n)}$$

---

## 3. Complexity Interview Cheat Sheet

### Common Algorithm Complexities
- **Array Access / Modification**: $O(1)$ Time, $O(1)$ Space
- **Binary Search**: $O(\log n)$ Time, $O(1)$ Iterative / $O(\log n)$ Recursive Space
- **Merge Sort**: $O(n \log n)$ Time (Best/Avg/Worst), $O(n)$ Auxiliary Space
- **QuickSort**: $O(n \log n)$ Avg, $O(n^2)$ Worst (pivot imbalance), $O(\log n)$ call stack space
- **Tree Traversals (DFS/BFS)**: $O(V + E)$ or $O(N)$ Time, $O(H)$ or $O(W)$ Space
- **Graph BFS / DFS (Adj List)**: $O(V + E)$ Time, $O(V)$ Space
- **Dijkstra with Min-Heap**: $O((V + E) \log V)$ Time, $O(V)$ Space
- **Topological Sort**: $O(V + E)$ Time, $O(V)$ Space
- **Subsets / Combinations ($2^n$)**: $O(n \cdot 2^n)$ Time & Space
- **Permutations ($n!$)**: $O(n \cdot n!)$ Time & Space

---

## 4. Complexity Interview Questions & Probing Scenarios

Interviewers rarely fail candidates on textbook Big-O definitions—they fail them when hidden allocations turn linear loops quadratic. First, concatenating strings in a loop with `s += c` allocates a new String of length k each iteration, summing 1 through n into O(n^2) time, whereas `StringBuilder` uses amortized doubling array resizes for O(n) total time. Second, recursive algorithms cannot achieve O(1) auxiliary space in Java—unless rewritten iteratively or tail-call optimized in specific runtimes—because every active frame consumes O(d) stack memory for recursion depth d. Finally, `ArrayList` achieves amortized O(1) insertion because doubling capacity from C to 2C copies 1 + 2 + 4 + ... + n = 2n, or O(n) total elements across n inserts, averaging O(n) divided by n, or O(1) per insert.

---

## 🧠 Visual Mental Model

```mermaid
flowchart LR
    O1["O(1) Constant (Hash Lookup)"] --> Olog["O(log n) Binary Search"]
    Olog --> On["O(n) Linear Two-Pointers"]
    On --> Onlogn["O(n log n) Merge / Heap Sort"]
    Onlogn --> On2["O(n^2) Nested Loop (Avoid > 10^4)"]
```

---

## 5. Problem-by-Problem Deep Dive

### Challenge 1: Nested Loop with Addition (`challenge1_NestedAddition`)
- **Approach**: Two independent linear loops (`i = 0..n-1` and `j = 0..n-1`) multiply their iteration counts.
- **Step-by-Step**:
  1. Return `0` immediately if `n <= 0`.
  2. Iterate outer index `i` from `0` to `n - 1`.
  3. For each `i`, iterate inner index `j` from `0` to `n - 1` and increment `stepCount`.
  4. Total steps equal `n * n`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(1)$.

```mermaid
flowchart TD
    C1A["Start: n > 0"] --> C1B["Outer loop: i = 0 to n - 1 (n steps)"]
    C1B --> C1C["Inner loop: j = 0 to n - 1 (n steps each)"]
    C1C --> C1D["Total work = n * n = O(n^2)"]
```

---

### Challenge 2: Nested Loop with Subtraction / Dependent Bound (`challenge2_NestedSubtraction`)
- **Approach**: The inner loop starts at `j = i`, forming a triangular matrix of iterations.
- **Step-by-Step**:
  1. Return `0` if `n <= 0`.
  2. Iterate `i` from `0` to `n - 1`.
  3. Iterate `j` from `i` to `n - 1`, executing `n - i` times per outer step.
  4. Sum `n + (n - 1) + ... + 1 = n(n + 1) / 2`.
- **Time & Space Complexity**: Time $O(n^2)$, Space $O(1)$.

```mermaid
flowchart TD
    C2A["i = 0 -> n inner steps"] --> C2B["i = 1 -> n - 1 inner steps"]
    C2B --> C2C["i = n - 1 -> 1 inner step"]
    C2C --> C2D["Sum = n(n + 1) / 2 = O(n^2)"]
```

---

### Challenge 3: Nested Loop with Multiplication (`challenge3_NestedMultiplication`)
- **Approach**: Linear outer loop paired with a doubling inner loop (`j *= 2`).
- **Step-by-Step**:
  1. Return `0` if `n <= 0`.
  2. Run outer loop `i = 1..n` (`n` iterations).
  3. Double `j` (`1, 2, 4, ..., <= n`) for `floor(log2(n)) + 1` inner steps per `i`.
  4. Multiply `n * (floor(log2(n)) + 1)`.
- **Time & Space Complexity**: Time $O(n \log n)$, Space $O(1)$.

```mermaid
flowchart LR
    C3A["Outer: i = 1..n (Linear n)"] --> C3B["Inner: j = 1, 2, 4, ... <= n (log n)"]
    C3B --> C3C["Product = O(n log n)"]
```

---

### Challenge 4: Nested Loop with Multiplication - Basic (`challenge4_MultiplicationBasic`)
- **Approach**: Both outer and inner loops double their index each step (`i *= 2`, `j *= 2`).
- **Step-by-Step**:
  1. Return `0` if `n <= 0`.
  2. Outer loop runs `floor(log2(n)) + 1` times.
  3. Inner loop independently runs `floor(log2(n)) + 1` times per outer step.
  4. Total steps equal `(log2(n) + 1)^2`.
- **Time & Space Complexity**: Time $O(\log^2 n)$, Space $O(1)$.

```mermaid
flowchart LR
    C4A["Outer: i *= 2 (log n steps)"] --> C4B["Inner: j *= 2 (log n steps)"]
    C4B --> C4C["Total = (log n)^2 = O(log^2 n)"]
```

---

### Challenge 5: Nested Loop with Multiplication - Intermediate (`challenge5_MultiplicationIntermediate`)
- **Approach**: Outer loop doubles `i`, and inner loop runs `i` times, producing a convergent geometric series.
- **Step-by-Step**:
  1. Return `0` if `n <= 0`.
  2. Outer `i` takes values `1, 2, 4, ..., 2^k <= n`.
  3. Inner `j` runs `1..i` times for each `i`.
  4. Sum `1 + 2 + 4 + ... + 2^k = 2^(k+1) - 1 < 2n`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart TD
    C5A["i = 1 (1 step)"] --> C5B["i = 2 (2 steps)"]
    C5B --> C5C["i = 4 (4 steps)"]
    C5C --> C5D["i = 2^k <= n (2^k steps)"]
    C5D --> C5E["Geometric Sum < 2n -> O(n)"]
```

---

### Challenge 6: Nested Loop with Multiplication - Advanced (`challenge6_MultiplicationAdvanced`)
- **Approach**: Outer loop halves `i` (`n, n/2, n/4, ..., 1`), and inner loop runs `i` times.
- **Step-by-Step**:
  1. Return `0` if `n <= 0`.
  2. Outer `i` starts at `n` and divides by `2` until `0`.
  3. Inner `j` runs `0..i-1` times per outer step.
  4. Sum `n + n/2 + n/4 + ... + 1 <= 2n`.
- **Time & Space Complexity**: Time $O(n)$, Space $O(1)$.

```mermaid
flowchart TD
    C6A["i = n (n steps)"] --> C6B["i = n/2 (n/2 steps)"]
    C6B --> C6C["i = n/4 (n/4 steps)"]
    C6C --> C6D["Inverse Geometric Sum <= 2n -> O(n)"]
```

---

### Challenge 7: Nested Loop with Multiplication - Pro (`challenge7_MultiplicationPro`)
- **Approach**: Outer loop squares `i` (`i = i * i`), reaching `n` in `O(log log n)` steps, while inner loop runs `n` times.
- **Step-by-Step**:
  1. Return `0` if `n <= 1` (since `i` starts at `2`).
  2. Outer `i` progresses `2, 4, 16, 256, ..., 2^(2^k) <= n` (`O(log log n)` steps).
  3. Inner `j` runs `1..n` times for each outer step.
  4. Total work is `n * (log2(log2(n)) + 1)`.
- **Time & Space Complexity**: Time $O(n \log \log n)$, Space $O(1)$.

```mermaid
flowchart LR
    C7A["Outer: i = 2, 4, 16, 256, ... <= n"] --> C7B["2^(2^k) <= n -> O(log log n) steps"]
    C7B --> C7C["Inner: j = 1..n (n steps each)"]
    C7C --> C7D["Total = O(n log log n)"]
```
