package interview_prep_mastery._11_concurrency_and_distributed;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/**
 * ============================================================================
 * MODULE 11: CONCURRENCY & MULTITHREADING MASTER SUITE
 * Topics:
 * 1. Custom Bounded Blocking Queue (ReentrantLock + 2 Conditions)
 * 2. High-Throughput Thread-Safe LRU Cache
 * 3. Token Bucket Rate Limiter (Lock-Free / Atomic & Lock-based)
 * 4. Custom Thread Pool Executor (Worker Threads & Work Queue)
 * 5. Alternating Threads Coordination (FooBar using Semaphores)
 * ============================================================================
 */
public class ConcurrencyPrimitivesAndPatterns {

    // ------------------------------------------------------------------------
    // 1. Custom Bounded Blocking Queue (Producer-Consumer Engine)
    // ------------------------------------------------------------------------
    /**
     * Thread-safe fixed-capacity FIFO blocking queue supporting multiple producers and consumers.
     *
     * <p>Approach: Uses a circular array buffer guarded by a single ReentrantLock with two
     * separate Condition queues (notFull for producers, notEmpty for consumers) to avoid
     * thundering-herd wakeups and spurious wakeup bugs.
     *
     * <p>Time Complexity: O(1) amortized for put, take, and size
     * <p>Space Complexity: O(capacity) for the underlying circular buffer
     *
     * <p>Interview Probing Questions & Invariants:
     * - Why use two Conditions (notFull, notEmpty) instead of Object wait/notify?
     *   -> Two conditions prevent thread thrashing and false wakeups: producers only
     *      signal consumers (notEmpty), and consumers only signal producers (notFull).
     * - Why use while(count == capacity) instead of if?
     *   -> Guards against spurious wakeups per Java Concurrency in Practice guidelines.
     */
    public static class BoundedBlockingQueue<T> {
        private final Object[] items;
        private int head, tail, count;
        private final ReentrantLock lock;
        private final Condition notFull;
        private final Condition notEmpty;

        public BoundedBlockingQueue(int capacity) {
            if (capacity <= 0) throw new IllegalArgumentException("Capacity must be > 0");
            this.items = new Object[capacity];
            this.lock = new ReentrantLock();
            this.notFull = lock.newCondition();
            this.notEmpty = lock.newCondition();
            this.head = 0;
            this.tail = 0;
            this.count = 0;
        }

        /**
         * Inserts an item into the queue, blocking if the buffer is currently full.
         *
         * <p>Approach: Acquire interruptible lock, await notFull while full, enqueue at tail,
         * and signal notEmpty.
         * <p>Time Complexity: O(1) excluding wait time
         * <p>Space Complexity: O(1)
         */
        public void put(T item) throws InterruptedException {
            // Step 1: Acquire lock interruptibly so blocked producers can respond to interrupts
            lock.lockInterruptibly();
            try {
                // Step 2: Wait in a while-loop on notFull to guard against spurious wakeups
                while (count == items.length) {
                    notFull.await(); // Wait until space becomes available
                }
                // Step 3: Enqueue item at circular tail index and advance tail
                items[tail] = item;
                tail = (tail + 1) % items.length;
                count++;
                // Step 4: Signal one waiting consumer that an item is available
                notEmpty.signal(); // Wake up any waiting consumer
            } finally {
                lock.unlock();
            }
        }

        /**
         * Removes and returns the head item, blocking if the queue is currently empty.
         *
         * <p>Approach: Acquire interruptible lock, await notEmpty while empty, dequeue from head,
         * null out slot to avoid loitering, and signal notFull.
         * <p>Time Complexity: O(1) excluding wait time
         * <p>Space Complexity: O(1)
         */
        @SuppressWarnings("unchecked")
        public T take() throws InterruptedException {
            // Step 1: Acquire lock interruptibly
            lock.lockInterruptibly();
            try {
                // Step 2: Wait in a while-loop on notEmpty until at least one item exists
                while (count == 0) {
                    notEmpty.await(); // Wait until an item is produced
                }
                // Step 3: Dequeue item from head, clear reference, and advance circular head
                T item = (T) items[head];
                items[head] = null; // Prevent memory leak
                head = (head + 1) % items.length;
                count--;
                // Step 4: Signal one waiting producer that buffer space is free
                notFull.signal(); // Wake up any waiting producer
                return item;
            } finally {
                lock.unlock();
            }
        }

        public int size() {
            lock.lock();
            try {
                return count;
            } finally {
                lock.unlock();
            }
        }
    }

    // ------------------------------------------------------------------------
    // 2. High-Throughput Thread-Safe LRU Cache
    // ------------------------------------------------------------------------
    /**
     * Thread-safe Least Recently Used (LRU) cache with O(1) lookup and eviction.
     *
     * <p>Approach: Combines a ConcurrentHashMap for fast key-to-node lookups with a
     * sentinel-bounded Doubly Linked List protected by a dedicated ReentrantLock for
     * recency ordering and tail eviction.
     *
     * <p>Time Complexity: O(1) for get, put, and size
     * <p>Space Complexity: O(capacity)
     */
    public static class ThreadSafeLRUCache<K, V> {
        private static class Node<K, V> {
            K key;
            V value;
            Node<K, V> prev, next;
            Node(K key, V value) {
                this.key = key;
                this.value = value;
            }
        }

        private final int capacity;
        private final ConcurrentHashMap<K, Node<K, V>> map;
        private final Node<K, V> head, tail;
        private final ReentrantLock listLock;

        public ThreadSafeLRUCache(int capacity) {
            this.capacity = capacity;
            this.map = new ConcurrentHashMap<>(capacity);
            this.head = new Node<>(null, null);
            this.tail = new Node<>(null, null);
            this.head.next = tail;
            this.tail.prev = head;
            this.listLock = new ReentrantLock();
        }

        /**
         * Retrieves a cached value and promotes its node to most-recently-used.
         *
         * <p>Approach: Lock-free lookup in ConcurrentHashMap, then promote node under listLock.
         * <p>Time Complexity: O(1)
         * <p>Space Complexity: O(1)
         */
        public V get(K key) {
            // Step 1: Lookup node in ConcurrentHashMap
            Node<K, V> node = map.get(key);
            if (node == null) return null;
            // Step 2: Promote accessed node to head (MRU) under listLock
            moveToHead(node);
            return node.value;
        }

        /**
         * Inserts or updates a key-value pair, evicting the least recently used entry if full.
         *
         * <p>Approach: Update existing node in-place and promote to head; for new keys,
         * acquire listLock, evict tail if at capacity, and insert at head.
         * <p>Time Complexity: O(1)
         * <p>Space Complexity: O(1) per entry
         */
        public void put(K key, V value) {
            // Step 1: If key exists, update its value and promote to MRU head
            Node<K, V> existing = map.get(key);
            if (existing != null) {
                existing.value = value;
                moveToHead(existing);
                return;
            }

            // Step 2: Allocate new node and acquire listLock for structural list mutation
            Node<K, V> newNode = new Node<>(key, value);
            listLock.lock();
            try {
                // Step 3: Evict LRU tail node if cache is at capacity
                if (map.size() >= capacity) {
                    Node<K, V> lru = removeTail();
                    if (lru != null) {
                        map.remove(lru.key);
                    }
                }
                // Step 4: Insert new node at head and register in map
                addToHead(newNode);
                map.put(key, newNode);
            } finally {
                listLock.unlock();
            }
        }

        private void moveToHead(Node<K, V> node) {
            listLock.lock();
            try {
                removeNode(node);
                addToHead(node);
            } finally {
                listLock.unlock();
            }
        }

        private void addToHead(Node<K, V> node) {
            node.next = head.next;
            node.prev = head;
            head.next.prev = node;
            head.next = node;
        }

        private void removeNode(Node<K, V> node) {
            if (node.prev != null) node.prev.next = node.next;
            if (node.next != null) node.next.prev = node.prev;
        }

        private Node<K, V> removeTail() {
            Node<K, V> lru = tail.prev;
            if (lru == head) return null;
            removeNode(lru);
            return lru;
        }

        public int size() {
            return map.size();
        }
    }

    // ------------------------------------------------------------------------
    // 3. Multi-Threaded Token Bucket Rate Limiter
    // ------------------------------------------------------------------------
    /**
     * Thread-safe Token Bucket rate limiter with lazy time-based token replenishment.
     *
     * <p>Approach: Refills tokens lazily on each request using the elapsed time delta
     * (now - lastRefillTimestamp) under a ReentrantLock, eliminating background timer threads.
     *
     * <p>Time Complexity: O(1) per tryAcquire call
     * <p>Space Complexity: O(1)
     */
    public static class TokenBucketRateLimiter {
        private final long maxTokens;
        private final long refillRatePerSecond;
        private double currentTokens;
        private long lastRefillTimestamp;
        private final ReentrantLock lock;

        public TokenBucketRateLimiter(long maxTokens, long refillRatePerSecond) {
            this.maxTokens = maxTokens;
            this.refillRatePerSecond = refillRatePerSecond;
            this.currentTokens = maxTokens;
            this.lastRefillTimestamp = System.currentTimeMillis();
            this.lock = new ReentrantLock();
        }

        /**
         * Attempts to consume the requested number of tokens without blocking.
         *
         * <p>Approach: Acquire lock, lazily refill tokens based on elapsed time,
         * and deduct tokens if sufficient balance is available.
         * <p>Time Complexity: O(1)
         * <p>Space Complexity: O(1)
         */
        public boolean tryAcquire(int tokens) {
            // Step 1: Acquire lock to serialize refill + deduction atomically
            lock.lock();
            try {
                // Step 2: Lazily add tokens earned since lastRefillTimestamp
                refill();
                // Step 3: Deduct tokens if available; otherwise reject request
                if (currentTokens >= tokens) {
                    currentTokens -= tokens;
                    return true;
                }
                return false;
            } finally {
                lock.unlock();
            }
        }

        private void refill() {
            // Step 1: Compute elapsed milliseconds and convert to fractional tokens
            long now = System.currentTimeMillis();
            long elapsedTime = now - lastRefillTimestamp;
            double tokensToAdd = (elapsedTime / 1000.0) * refillRatePerSecond;
            // Step 2: Cap bucket at maxTokens and advance timestamp
            currentTokens = Math.min(maxTokens, currentTokens + tokensToAdd);
            lastRefillTimestamp = now;
        }
    }

    // ------------------------------------------------------------------------
    // 4. Custom Thread Pool Executor from Scratch
    // ------------------------------------------------------------------------
    /**
     * Fixed-size worker thread pool backed by a BoundedBlockingQueue.
     *
     * <p>Approach: Pre-spawns poolSize WorkerThread instances that continuously dequeue
     * Runnable tasks from a shared BoundedBlockingQueue and execute them, draining
     * remaining queued tasks gracefully on shutdown.
     *
     * <p>Time Complexity: O(1) for task submission (excluding queue blocking)
     * <p>Space Complexity: O(poolSize + queueCapacity)
     */
    public static class CustomThreadPool {
        private final BoundedBlockingQueue<Runnable> taskQueue;
        private final WorkerThread[] workers;
        private volatile boolean isShutdown = false;

        public CustomThreadPool(int poolSize, int queueCapacity) {
            // Step 1: Initialize bounded task queue and start fixed worker threads
            this.taskQueue = new BoundedBlockingQueue<>(queueCapacity);
            this.workers = new WorkerThread[poolSize];
            for (int i = 0; i < poolSize; i++) {
                workers[i] = new WorkerThread("CustomPool-Worker-" + i);
                workers[i].start();
            }
        }

        /**
         * Submits a task to the pool, blocking if the work queue is full.
         *
         * <p>Approach: Reject if shutdown; otherwise enqueue onto taskQueue.
         * <p>Time Complexity: O(1) excluding blocking wait
         * <p>Space Complexity: O(1)
         */
        public void execute(Runnable task) throws InterruptedException {
            // Step 1: Reject new tasks after shutdown has been initiated
            if (isShutdown) throw new IllegalStateException("ThreadPool is shutdown");
            // Step 2: Enqueue task into the bounded blocking queue
            taskQueue.put(task);
        }

        /**
         * Initiates an orderly shutdown and interrupts idle workers.
         *
         * <p>Approach: Set volatile isShutdown flag and interrupt all worker threads.
         * <p>Time Complexity: O(poolSize)
         * <p>Space Complexity: O(1)
         */
        public void shutdown() {
            // Step 1: Flip volatile shutdown flag visible to all workers
            isShutdown = true;
            // Step 2: Interrupt workers blocked on take() so they can exit once drained
            for (WorkerThread worker : workers) {
                worker.interrupt();
            }
        }

        private class WorkerThread extends Thread {
            public WorkerThread(String name) {
                super(name);
            }

            @Override
            public void run() {
                // Step 1: Keep running until shutdown AND task queue is completely drained
                while (!isShutdown || taskQueue.size() > 0) {
                    try {
                        // Step 2: Dequeue next task and execute it safely
                        Runnable task = taskQueue.take();
                        task.run();
                    } catch (InterruptedException e) {
                        if (isShutdown && taskQueue.size() == 0) {
                            break;
                        }
                    } catch (Throwable t) {
                        t.printStackTrace();
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------
    // 5. Alternating Threads Coordination (FooBar using Semaphores)
    // ------------------------------------------------------------------------
    /**
     * Coordinates two threads to print "Foo" and "Bar" strictly in alternating order n times.
     *
     * <p>Approach: Hand-off synchronization using two binary Semaphores: fooSem starts with 1
     * permit (so Foo runs first) and barSem starts with 0 permits. Each thread acquires its
     * own semaphore, runs its action, and releases the partner's semaphore.
     *
     * <p>Time Complexity: O(n) total hand-offs
     * <p>Space Complexity: O(1)
     */
    public static class FooBar {
        private final int n;
        private final Semaphore fooSem = new Semaphore(1);
        private final Semaphore barSem = new Semaphore(0);

        public FooBar(int n) {
            this.n = n;
        }

        /**
         * Executes printFoo n times, alternating with bar().
         *
         * <p>Approach: Acquire fooSem, run printFoo, release barSem.
         * <p>Time Complexity: O(n)
         * <p>Space Complexity: O(1)
         */
        public void foo(Runnable printFoo) throws InterruptedException {
            // Step 1: Repeat n times, waiting for fooSem permit before each print
            for (int i = 0; i < n; i++) {
                fooSem.acquire();
                printFoo.run();
                // Step 2: Hand off turn to bar() by releasing barSem
                barSem.release();
            }
        }

        /**
         * Executes printBar n times, alternating with foo().
         *
         * <p>Approach: Acquire barSem, run printBar, release fooSem.
         * <p>Time Complexity: O(n)
         * <p>Space Complexity: O(1)
         */
        public void bar(Runnable printBar) throws InterruptedException {
            // Step 1: Repeat n times, waiting for barSem permit after foo() completes
            for (int i = 0; i < n; i++) {
                barSem.acquire();
                printBar.run();
                // Step 2: Hand off turn back to foo() by releasing fooSem
                fooSem.release();
            }
        }
    }

    // ------------------------------------------------------------------------
    // Test Suite for Concurrency Primitives
    // ------------------------------------------------------------------------
    public static void main(String[] args) throws Exception {
        System.out.println("=================================================");
        System.out.println(" RUNNING CONCURRENCY & THREADING TEST SUITE ");
        System.out.println("=================================================");

        // 1. Test BoundedBlockingQueue with 4 Producers and 4 Consumers
        BoundedBlockingQueue<Integer> queue = new BoundedBlockingQueue<>(5);
        int totalItems = 100;
        AtomicInteger consumedCount = new AtomicInteger(0);
        CountDownLatch producerLatch = new CountDownLatch(4);
        CountDownLatch consumerLatch = new CountDownLatch(4);

        for (int p = 0; p < 4; p++) {
            new Thread(() -> {
                for (int i = 0; i < 25; i++) {
                    try {
                        queue.put(i);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                producerLatch.countDown();
            }).start();
        }

        for (int c = 0; c < 4; c++) {
            new Thread(() -> {
                for (int i = 0; i < 25; i++) {
                    try {
                        queue.take();
                        consumedCount.incrementAndGet();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                consumerLatch.countDown();
            }).start();
        }

        assert producerLatch.await(5, TimeUnit.SECONDS);
        assert consumerLatch.await(5, TimeUnit.SECONDS);
        assert consumedCount.get() == totalItems : "Expected 100 items consumed, got: " + consumedCount.get();
        assert queue.size() == 0;

        // 2. Test ThreadSafeLRUCache
        ThreadSafeLRUCache<String, Integer> lru = new ThreadSafeLRUCache<>(3);
        lru.put("A", 1);
        lru.put("B", 2);
        lru.put("C", 3);
        assert lru.get("A") == 1; // "A" becomes MRU, order: B -> C -> A
        lru.put("D", 4);          // Evicts "B"
        assert lru.get("B") == null : "Key B should have been evicted";
        assert lru.get("D") == 4;
        assert lru.get("C") == 3;
        assert lru.get("A") == 1;

        // 3. Test Token Bucket Rate Limiter
        TokenBucketRateLimiter rateLimiter = new TokenBucketRateLimiter(5, 10);
        assert rateLimiter.tryAcquire(3) : "Should acquire 3 tokens";
        assert rateLimiter.tryAcquire(2) : "Should acquire remaining 2 tokens";
        assert !rateLimiter.tryAcquire(1) : "Should reject when bucket is empty";

        // 4. Test Custom Thread Pool
        CustomThreadPool pool = new CustomThreadPool(3, 10);
        AtomicInteger taskCounter = new AtomicInteger(0);
        CountDownLatch poolLatch = new CountDownLatch(10);

        for (int i = 0; i < 10; i++) {
            pool.execute(() -> {
                taskCounter.incrementAndGet();
                poolLatch.countDown();
            });
        }
        assert poolLatch.await(5, TimeUnit.SECONDS);
        assert taskCounter.get() == 10;
        pool.shutdown();

        // 5. Test FooBar Alternating Output
        FooBar fb = new FooBar(3);
        StringBuilder output = new StringBuilder();
        Thread t1 = new Thread(() -> {
            try {
                fb.foo(() -> output.append("Foo"));
            } catch (InterruptedException ignored) {}
        });
        Thread t2 = new Thread(() -> {
            try {
                fb.bar(() -> output.append("Bar"));
            } catch (InterruptedException ignored) {}
        });
        t1.start();
        t2.start();
        t1.join();
        t2.join();
        assert output.toString().equals("FooBarFooBarFooBar");

        System.out.println(" CONCURRENCY & THREADING SUITE ALL PASSED!");
        System.out.println("=================================================");
    }
}
