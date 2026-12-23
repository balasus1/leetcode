package interview_prep_mastery._05_stacks_and_queues;

import java.util.*;

/**
 * ============================================================================
 * MODULE 05: STACKS & QUEUES - IMPLEMENTATIONS
 * Topics: Array/LL Stack, Queue, Queue using Stacks, Stack using Queues,
 * Two Stacks in one Array, Min Stack in O(1).
 * ============================================================================
 */
public class StackQueueImplementations {

    // ------------------------------------------------------------------------
    // 1. Array-Based Stack
    // ------------------------------------------------------------------------
    /**
     * Fixed-capacity LIFO stack backed by an int array.
     *
     * Approach: Maintain a top index initialized to -1; increment on push and
     * decrement on pop.
     *
     * Time Complexity: O(1) for push, pop, peek, isEmpty, size
     * Space Complexity: O(capacity)
     */
    public static class ArrayStack {
        private int[] arr;
        private int top;
        private int capacity;

        public ArrayStack(int capacity) {
            this.capacity = capacity;
            this.arr = new int[capacity];
            this.top = -1;
        }

        public void push(int val) {
            // Step 1: Guard against overflow, then advance top and store val
            if (top == capacity - 1) throw new IllegalStateException("Stack Overflow");
            arr[++top] = val;
        }

        public int pop() {
            // Step 1: Guard against underflow, then return top element and decrement top
            if (isEmpty()) throw new EmptyStackException();
            return arr[top--];
        }

        public int peek() {
            // Step 1: Guard against empty stack, then return element at top
            if (isEmpty()) throw new EmptyStackException();
            return arr[top];
        }

        public boolean isEmpty() {
            return top == -1;
        }

        public int size() {
            return top + 1;
        }
    }

    // ------------------------------------------------------------------------
    // 2. Circular Array-Based Queue
    // ------------------------------------------------------------------------
    /**
     * Fixed-capacity FIFO queue backed by a circular int array.
     *
     * Approach: Track front, rear, and count; wrap indices modulo capacity on
     * enqueue (offer) and dequeue (poll).
     *
     * Time Complexity: O(1) for offer, poll, peek, isEmpty, size
     * Space Complexity: O(capacity)
     */
    public static class ArrayQueue {
        private int[] arr;
        private int front, rear, count, capacity;

        public ArrayQueue(int capacity) {
            this.capacity = capacity;
            this.arr = new int[capacity];
            this.front = 0;
            this.rear = -1;
            this.count = 0;
        }

        public void offer(int val) {
            // Step 1: Guard against full queue, advance rear circularly, and write val
            if (count == capacity) throw new IllegalStateException("Queue Overflow");
            rear = (rear + 1) % capacity;
            arr[rear] = val;
            count++;
        }

        public int poll() {
            // Step 1: Guard against empty queue, read front, advance front circularly
            if (isEmpty()) throw new NoSuchElementException("Queue is empty");
            int val = arr[front];
            front = (front + 1) % capacity;
            count--;
            return val;
        }

        public int peek() {
            // Step 1: Guard against empty queue and return element at front
            if (isEmpty()) throw new NoSuchElementException("Queue is empty");
            return arr[front];
        }

        public boolean isEmpty() {
            return count == 0;
        }

        public int size() {
            return count;
        }
    }

    // ------------------------------------------------------------------------
    // 3. Implement Queue Using Stacks (Amortized O(1))
    // ------------------------------------------------------------------------
    /**
     * FIFO Queue implemented using two LIFO Stacks (lazy transfer).
     *
     * Approach: Push incoming elements to inStack; only when outStack is empty,
     * pop all elements from inStack into outStack to reverse into FIFO order.
     *
     * Time Complexity: O(1) offer, Amortized O(1) poll and peek (worst-case O(n))
     * Space Complexity: O(n) across inStack and outStack
     */
    public static class QueueUsingStacks {
        private Stack<Integer> inStack = new Stack<>();
        private Stack<Integer> outStack = new Stack<>();

        public void offer(int x) {
            // Step 1: Always push new arrivals onto inStack
            inStack.push(x);
        }

        public int poll() {
            // Step 1: Ensure outStack has oldest elements on top, then pop
            shiftStacks();
            if (outStack.isEmpty()) throw new NoSuchElementException();
            return outStack.pop();
        }

        public int peek() {
            // Step 1: Ensure outStack has oldest elements on top, then peek
            shiftStacks();
            if (outStack.isEmpty()) throw new NoSuchElementException();
            return outStack.peek();
        }

        public boolean isEmpty() {
            return inStack.isEmpty() && outStack.isEmpty();
        }

        private void shiftStacks() {
            // Step 1: Transfer inStack -> outStack only when outStack is empty
            if (outStack.isEmpty()) {
                while (!inStack.isEmpty()) {
                    outStack.push(inStack.pop());
                }
            }
        }
    }

    // ------------------------------------------------------------------------
    // 4. Implement Stack Using Queues
    // ------------------------------------------------------------------------
    /**
     * LIFO Stack implemented using a single Queue (push-heavy rotation).
     *
     * Approach: On push(x), enqueue x and rotate the preceding (size - 1) elements
     * behind x so the newest element sits at the queue front.
     *
     * Time Complexity: O(n) for push, O(1) for pop, peek, isEmpty
     * Space Complexity: O(n) for the underlying queue
     */
    public static class StackUsingQueues {
        private Queue<Integer> queue = new LinkedList<>();

        public void push(int x) {
            // Step 1: Enqueue x at the rear
            queue.offer(x);
            int size = queue.size();
            // Step 2: Rotate previous elements behind x so x moves to the front
            for (int i = 0; i < size - 1; i++) {
                queue.offer(queue.poll());
            }
        }

        public int pop() {
            // Step 1: Front of queue is the most recently pushed element
            if (queue.isEmpty()) throw new EmptyStackException();
            return queue.poll();
        }

        public int peek() {
            // Step 1: Return front element without removing
            if (queue.isEmpty()) throw new EmptyStackException();
            return queue.peek();
        }

        public boolean isEmpty() {
            return queue.isEmpty();
        }
    }

    // ------------------------------------------------------------------------
    // 5. Challenge 2: Implement Two Stacks Using One Array
    // ------------------------------------------------------------------------
    /**
     * Two independent stacks sharing a single fixed-capacity array.
     *
     * Approach: Stack 1 grows from index 0 -> right (top1) and Stack 2 grows
     * from index capacity - 1 -> left (top2); overflow only when top1 + 1 == top2.
     *
     * Time Complexity: O(1) for push1, push2, pop1, pop2
     * Space Complexity: O(capacity) shared across both stacks
     */
    public static class TwoStacks {
        private int[] arr;
        private int top1;
        private int top2;
        private int capacity;

        public TwoStacks(int capacity) {
            this.capacity = capacity;
            this.arr = new int[capacity];
            this.top1 = -1;
            this.top2 = capacity;
        }

        public void push1(int val) {
            // Step 1: Ensure at least one free slot between top1 and top2, then push right
            if (top1 < top2 - 1) {
                arr[++top1] = val;
            } else {
                throw new IllegalStateException("Stack 1 Overflow");
            }
        }

        public void push2(int val) {
            // Step 1: Ensure at least one free slot between top1 and top2, then push left
            if (top1 < top2 - 1) {
                arr[--top2] = val;
            } else {
                throw new IllegalStateException("Stack 2 Overflow");
            }
        }

        public int pop1() {
            // Step 1: Pop from Stack 1 if non-empty
            if (top1 >= 0) {
                return arr[top1--];
            }
            throw new EmptyStackException();
        }

        public int pop2() {
            // Step 1: Pop from Stack 2 if non-empty
            if (top2 < capacity) {
                return arr[top2++];
            }
            throw new EmptyStackException();
        }
    }

    // ------------------------------------------------------------------------
    // 6. Challenge 10: MinStack in O(1) Time & O(1) Extra Space (Value Encoding)
    // ------------------------------------------------------------------------
    /**
     * MinStack supporting push, pop, top, and getMin in O(1) time and O(1) extra space.
     *
     * Approach: Value encoding with long arithmetic to prevent overflow. When
     * pushing val < min, push (2 * val - min) as a sentinel and update min = val.
     * On pop, if top < min, restore previous min = 2 * min - top.
     *
     * Time Complexity: O(1) for push, pop, top, getMin
     * Space Complexity: O(n) for the stack itself, O(1) auxiliary space beyond elements
     */
    public static class MinStack {
        private Stack<Long> stack = new Stack<>();
        private long min;

        public void push(int val) {
            // Step 1: Initialize min on first push
            if (stack.isEmpty()) {
                stack.push((long) val);
                min = val;
            } else if (val < min) {
                // Step 2: Encode previous min into stack and update current min
                stack.push(2L * val - min);
                min = val;
            } else {
                // Step 3: Value >= min; push directly without encoding
                stack.push((long) val);
            }
        }

        public void pop() {
            if (stack.isEmpty()) throw new EmptyStackException();
            long top = stack.pop();
            // Step 1: If popped value is an encoded sentinel (< min), restore prior min
            if (top < min) {
                min = 2 * min - top;
            }
        }

        public int top() {
            if (stack.isEmpty()) throw new EmptyStackException();
            long top = stack.peek();
            // Step 1: If top is an encoded sentinel (< min), the real top equals min
            if (top < min) {
                return (int) min;
            }
            return (int) top;
        }

        public int getMin() {
            // Step 1: Return tracked minimum in O(1)
            if (stack.isEmpty()) throw new EmptyStackException();
            return (int) min;
        }
    }

    // ------------------------------------------------------------------------
    // Test Suite for Implementations
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING STACK & QUEUE IMPLEMENTATIONS TEST ");
        System.out.println("=================================================");

        // 1. Array Stack
        ArrayStack stack = new ArrayStack(5);
        stack.push(10); stack.push(20);
        assert stack.pop() == 20;
        assert stack.peek() == 10;

        // 2. Array Queue
        ArrayQueue queue = new ArrayQueue(5);
        queue.offer(1); queue.offer(2); queue.offer(3);
        assert queue.poll() == 1;
        assert queue.peek() == 2;

        // 3. Queue using Stacks
        QueueUsingStacks qStacks = new QueueUsingStacks();
        qStacks.offer(100); qStacks.offer(200);
        assert qStacks.poll() == 100;
        assert qStacks.peek() == 200;

        // 4. Stack using Queues
        StackUsingQueues sQueues = new StackUsingQueues();
        sQueues.push(5); sQueues.push(10);
        assert sQueues.pop() == 10;
        assert sQueues.peek() == 5;

        // 5. Two Stacks in One Array
        TwoStacks twoStacks = new TwoStacks(6);
        twoStacks.push1(1); twoStacks.push1(2);
        twoStacks.push2(9); twoStacks.push2(8);
        assert twoStacks.pop1() == 2;
        assert twoStacks.pop2() == 8;

        // 6. Min Stack
        MinStack minStack = new MinStack();
        minStack.push(3);
        minStack.push(5);
        assert minStack.getMin() == 3;
        minStack.push(2);
        minStack.push(1);
        assert minStack.getMin() == 1;
        minStack.pop();
        assert minStack.getMin() == 2;
        minStack.pop();
        assert minStack.getMin() == 3;

        System.out.println(" STACK & QUEUE IMPLEMENTATIONS ALL PASSED!");
        System.out.println("=================================================");
    }
}
