package interview_prep_mastery._05_stacks_and_queues;

import java.util.*;

/**
 * ============================================================================
 * MODULE 05: STACKS & QUEUES - CHALLENGES
 * Topics:
 * - Challenge 1: Generate Binary Numbers from 1 to n using Queue
 * - Challenge 3: Reversing First k Elements of a Queue
 * - Challenge 5: Sort Values in a Stack
 * - Challenge 6: Evaluate Postfix Expressions using Stacks
 * - Challenge 7: Next Greater Element using Stack
 * - Challenge 8: Celebrity Problem using a Stack
 * - Challenge 9: Check for Balanced Parentheses using a Stack
 * ============================================================================
 */
public class StackQueueChallenges {

    // ------------------------------------------------------------------------
    // Challenge 1: Generate Binary Numbers from 1 to n using a Queue (BFS)
    // ------------------------------------------------------------------------
    /**
     * Generates binary string representations from 1 to n in order.
     *
     * Approach: BFS level-order generation using a Queue. Seed with "1"; at each
     * step poll curr, record it, and enqueue curr + "0" and curr + "1".
     *
     * Time Complexity: O(n)
     * Space Complexity: O(n) for the queue and resulting array
     *
     * @param n upper bound (inclusive)
     * @return array of binary strings from "1" to n in binary
     */
    public static String[] findBin(int n) {
        if (n <= 0) return new String[0];
        String[] result = new String[n];
        // Step 1: Seed BFS queue with "1"
        Queue<String> queue = new LinkedList<>();
        queue.offer("1");

        // Step 2: Poll next binary string and generate its "0" and "1" children
        for (int i = 0; i < n; i++) {
            String curr = queue.poll();
            result[i] = curr;
            queue.offer(curr + "0");
            queue.offer(curr + "1");
        }
        // Step 3: Return generated sequence
        return result;
    }

    // ------------------------------------------------------------------------
    // Challenge 3: Reversing the First k Elements of a Queue
    // ------------------------------------------------------------------------
    /**
     * Reverses the order of the first k elements of a queue in-place.
     *
     * Approach: Push the first k elements onto an auxiliary Stack to reverse them,
     * enqueue them back, then rotate the remaining (size - k) elements to the rear.
     *
     * Time Complexity: O(n) where n is the queue size
     * Space Complexity: O(k) for the auxiliary Stack
     *
     * @param queue target queue to modify
     * @param k number of front elements to reverse
     */
    public static void reverseK(Queue<Integer> queue, int k) {
        if (queue == null || k <= 0 || k > queue.size()) return;
        Stack<Integer> stack = new Stack<>();

        // Step 1: Dequeue first k elements onto stack (reverses order)
        for (int i = 0; i < k; i++) {
            stack.push(queue.poll());
        }
        // Step 2: Enqueue popped elements back to the rear of the queue
        while (!stack.isEmpty()) {
            queue.offer(stack.pop());
        }
        // Step 3: Rotate the remaining (size - k) elements from front to rear
        int remaining = queue.size() - k;
        for (int i = 0; i < remaining; i++) {
            queue.offer(queue.poll());
        }
    }

    // ------------------------------------------------------------------------
    // Challenge 5: Sort the Values in a Stack
    // ------------------------------------------------------------------------
    /**
     * Sorts the elements of a stack in ascending order (smallest on top).
     *
     * Approach: Insertion-sort using an auxiliary tempStack sorted in descending
     * order (largest on top), then transfer all elements back to the original stack.
     *
     * Time Complexity: O(n^2) in the worst case
     * Space Complexity: O(n) for the auxiliary tempStack
     *
     * @param stack stack to sort in-place
     */
    public static void sortStack(Stack<Integer> stack) {
        if (stack == null || stack.size() <= 1) return;
        Stack<Integer> tempStack = new Stack<>();

        // Step 1: Pop each element and insert it in sorted position in tempStack
        while (!stack.isEmpty()) {
            int current = stack.pop();
            // Step 2: Move larger elements from tempStack back to stack
            while (!tempStack.isEmpty() && tempStack.peek() > current) {
                stack.push(tempStack.pop());
            }
            tempStack.push(current);
        }

        // Step 3: Transfer back so smallest element ends up on top of stack
        while (!tempStack.isEmpty()) {
            stack.push(tempStack.pop());
        }
    }

    // ------------------------------------------------------------------------
    // Challenge 6: Evaluate Postfix Expressions using Stacks
    // ------------------------------------------------------------------------
    /**
     * Evaluates a space-delimited Reverse Polish Notation (postfix) expression.
     * Example: "9 2 1 * - 8 - 4 +" -> 9 - (2 * 1) - 8 + 4 = 3.
     *
     * Approach: Scan tokens left-to-right; push operands onto a Stack, and on an
     * operator pop the top two operands (val2 then val1), apply op, and push result.
     *
     * Time Complexity: O(n) where n is the number of tokens
     * Space Complexity: O(n) for the operand stack
     *
     * @param expression postfix expression string
     * @return evaluated integer result
     */
    public static int evaluatePostfix(String expression) {
        if (expression == null || expression.trim().isEmpty()) return 0;
        Stack<Integer> stack = new Stack<>();
        // Step 1: Split expression into whitespace-separated tokens
        String[] tokens = expression.trim().split("\\s+");

        // Step 2: Evaluate operands and operators left-to-right
        for (String token : tokens) {
            if (isOperator(token)) {
                int val2 = stack.pop();
                int val1 = stack.pop();
                stack.push(applyOp(token.charAt(0), val1, val2));
            } else {
                stack.push(Integer.parseInt(token));
            }
        }
        // Step 3: Return final remaining value on stack
        return stack.pop();
    }

    private static boolean isOperator(String s) {
        return s.equals("+") || s.equals("-") || s.equals("*") || s.equals("/");
    }

    private static int applyOp(char op, int a, int b) {
        switch (op) {
            case '+': return a + b;
            case '-': return a - b;
            case '*': return a * b;
            case '/': return a / b;
            default: return 0;
        }
    }

    // ------------------------------------------------------------------------
    // Challenge 7: Next Greater Element using Monotonic Stack
    // ------------------------------------------------------------------------
    /**
     * Computes the Next Greater Element to the right for each array element.
     *
     * Approach: Traverse right-to-left maintaining a monotonic decreasing Stack
     * of candidate greater values; pop elements <= arr[i], peek result, then push arr[i].
     *
     * Time Complexity: O(n) since each element is pushed and popped at most once
     * Space Complexity: O(n) for the monotonic stack and result array
     *
     * @param arr input array
     * @return array where result[i] is the next greater element or -1 if none
     */
    public static int[] nextGreaterElement(int[] arr) {
        if (arr == null) return new int[0];
        int n = arr.length;
        int[] result = new int[n];
        Stack<Integer> stack = new Stack<>();

        // Step 1: Traverse from right to left to maintain candidates to the right
        for (int i = n - 1; i >= 0; i--) {
            // Step 2: Pop elements that are not strictly greater than arr[i]
            while (!stack.isEmpty() && stack.peek() <= arr[i]) {
                stack.pop();
            }
            // Step 3: Stack top is the next greater element (or -1 if empty)
            result[i] = stack.isEmpty() ? -1 : stack.peek();
            stack.push(arr[i]);
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // Challenge 8: Solve a Celebrity Problem using a Stack
    // ------------------------------------------------------------------------
    /**
     * Finds the celebrity index in a party matrix if one exists.
     * Celebrity Definition: Knows nobody, but everybody knows them.
     * Matrix party[i][j] = 1 if i knows j, else 0.
     *
     * Approach: Two-phase elimination + verification using a Stack.
     * Push all people; pop pairs (a, b) and discard the non-celebrity until one
     * candidate remains, then verify their row and column in O(n).
     *
     * Time Complexity: O(n) where n = numPeople
     * Space Complexity: O(n) for the elimination stack
     *
     * @param party adjacency matrix of knows relations
     * @param numPeople total number of people
     * @return celebrity index, or -1 if none exists
     */
    public static int findCelebrity(int[][] party, int numPeople) {
        if (party == null || numPeople <= 0) return -1;
        // Step 1: Push all people onto the candidate stack
        Stack<Integer> stack = new Stack<>();
        for (int i = 0; i < numPeople; i++) {
            stack.push(i);
        }

        // Step 2: Elimination phase - discard one non-celebrity per comparison
        while (stack.size() > 1) {
            int a = stack.pop();
            int b = stack.pop();
            if (party[a][b] == 1) {
                // a knows b => a cannot be celebrity, b might be
                stack.push(b);
            } else {
                // a does NOT know b => b cannot be celebrity, a might be
                stack.push(a);
            }
        }

        if (stack.isEmpty()) return -1;
        int candidate = stack.pop();

        // Step 3: Verification phase - confirm candidate knows no one and everyone knows candidate
        for (int i = 0; i < numPeople; i++) {
            if (i != candidate) {
                // Candidate should not know i, and i must know candidate
                if (party[candidate][i] == 1 || party[i][candidate] == 0) {
                    return -1;
                }
            }
        }
        return candidate;
    }

    // ------------------------------------------------------------------------
    // Challenge 9: Check for Balanced Parentheses using a Stack
    // ------------------------------------------------------------------------
    /**
     * Validates whether brackets (), {}, and [] in exp are properly balanced.
     *
     * Approach: Push opening brackets onto a Stack; for each closing bracket,
     * verify the stack is non-empty and the top matches the corresponding opener.
     *
     * Time Complexity: O(n) where n = exp.length()
     * Space Complexity: O(n) in the worst case when all characters are openers
     *
     * @param exp input bracket expression
     * @return true if balanced, false otherwise
     */
    public static boolean isBalanced(String exp) {
        if (exp == null) return true;
        Stack<Character> stack = new Stack<>();
        // Step 1: Scan each character in the expression
        for (char c : exp.toCharArray()) {
            if (c == '(' || c == '{' || c == '[') {
                // Step 2: Push opening brackets onto the stack
                stack.push(c);
            } else if (c == ')' || c == '}' || c == ']') {
                // Step 3: Match closing bracket against stack top
                if (stack.isEmpty()) return false;
                char top = stack.pop();
                if ((c == ')' && top != '(') ||
                    (c == '}' && top != '{') ||
                    (c == ']' && top != '[')) {
                    return false;
                }
            }
        }
        // Step 4: Balanced only if no unmatched openers remain
        return stack.isEmpty();
    }

    // ------------------------------------------------------------------------
    // Test Suite for Stack & Queue Challenges
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING STACK & QUEUE CHALLENGES TEST SUITE ");
        System.out.println("=================================================");

        // 1. Binary numbers 1 to n
        String[] bins = findBin(5);
        assert Arrays.equals(bins, new String[]{"1", "10", "11", "100", "101"});

        // 2. Reverse first k elements of queue
        Queue<Integer> q = new LinkedList<>(Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10));
        reverseK(q, 5);
        assert new ArrayList<>(q).equals(Arrays.asList(5, 4, 3, 2, 1, 6, 7, 8, 9, 10));

        // 3. Sort values in stack
        Stack<Integer> st = new Stack<>();
        st.push(23); st.push(60); st.push(12); st.push(42); st.push(4);
        sortStack(st);
        assert st.pop() == 4 && st.pop() == 12 && st.pop() == 23;

        // 4. Postfix Evaluation
        assert evaluatePostfix("9 2 1 * - 8 - 4 +") == 3;

        // 5. Next Greater Element
        int[] nge = nextGreaterElement(new int[]{4, 5, 2, 25});
        assert Arrays.equals(nge, new int[]{5, 25, 25, -1});

        // 6. Celebrity Problem
        int[][] party = {
                {0, 1, 1, 0},
                {1, 0, 1, 1},
                {0, 0, 0, 0}, // Person 2 knows nobody
                {0, 1, 1, 0}
        };
        assert findCelebrity(party, 4) == 2;

        // 7. Balanced Parentheses
        assert isBalanced("{[()]}");
        assert !isBalanced("{[(])}");

        System.out.println(" STACK & QUEUE CHALLENGES ALL PASSED!");
        System.out.println("=================================================");
    }
}
