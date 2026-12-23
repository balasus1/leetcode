package interview_prep_mastery._11_concurrency_and_distributed;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * ============================================================================
 * MODULE 11: DISTRIBUTED SYSTEMS CORE BUILDING BLOCKS
 * Topics:
 * 1. Consistent Hashing Ring with Virtual Nodes (VNodes) & Dispersion Test
 * 2. Smooth Weighted Round Robin Load Balancer (Nginx SWRR Algorithm)
 * 3. Leader Election with Heartbeat Lease Simulator
 * 4. Vector Clocks for Distributed Causality Tracking
 * ============================================================================
 */
public class DistributedSystemsCore {

    // ------------------------------------------------------------------------
    // 1. Consistent Hashing Ring with Virtual Nodes (VNodes)
    // ------------------------------------------------------------------------
    /**
     * Consistent hashing ring with Virtual Nodes (VNodes) for balanced key partitioning.
     *
     * <p>Approach: Maps each physical node to V virtual positions on a TreeMap-backed
     * 64-bit hash ring using MD5. Key lookup routes clockwise via tailMap(hash) and wraps
     * around to ring.firstKey() when past the highest virtual node.
     *
     * <p>Time Complexity: O(V log(N * V)) for add/removeNode, O(log(N * V)) for getNode
     * <p>Space Complexity: O(N * V) where N = physical nodes, V = virtual nodes per physical node
     *
     * <p>Interview Probing Questions & Invariants:
     * - Why use Virtual Nodes (VNodes)?
     *   -> Without VNodes, a few physical nodes can own massive chunks of the ring.
     *      VNodes uniformly interleave slices of each server across the 2^32 hash ring.
     * - How does key lookup work?
     *   -> hash(key) -> find first node on ring with hash >= hash(key) via TreeMap.ceilingEntry().
     *      If none, wrap around to treeMap.firstEntry().
     */
    public static class ConsistentHashRing {
        private final int numberOfVirtualNodes;
        private final SortedMap<Long, String> ring = new TreeMap<>();
        private final Set<String> physicalNodes = new HashSet<>();

        public ConsistentHashRing(int numberOfVirtualNodes, Collection<String> nodes) {
            this.numberOfVirtualNodes = numberOfVirtualNodes;
            if (nodes != null) {
                for (String node : nodes) {
                    addNode(node);
                }
            }
        }

        /**
         * Registers a physical node and its V virtual replicas onto the hash ring.
         *
         * <p>Approach: Hash each virtual node identifier ("node#VN#i") and insert into TreeMap.
         * <p>Time Complexity: O(V log(N * V))
         * <p>Space Complexity: O(V)
         */
        public synchronized void addNode(String node) {
            // Step 1: Track physical node and place V virtual tokens around the ring
            physicalNodes.add(node);
            for (int i = 0; i < numberOfVirtualNodes; i++) {
                long hash = hash(node + "#VN#" + i);
                ring.put(hash, node);
            }
        }

        /**
         * Removes a physical node and all its virtual replicas from the hash ring.
         *
         * <p>Approach: Recompute the V virtual hashes and remove them from the TreeMap.
         * <p>Time Complexity: O(V log(N * V))
         * <p>Space Complexity: O(1)
         */
        public synchronized void removeNode(String node) {
            // Step 1: Remove physical node and delete all its V virtual ring entries
            physicalNodes.remove(node);
            for (int i = 0; i < numberOfVirtualNodes; i++) {
                long hash = hash(node + "#VN#" + i);
                ring.remove(hash);
            }
        }

        /**
         * Routes a key to its owning physical server moving clockwise on the ring.
         *
         * <p>Approach: Hash key, query tailMap(hash) for the next clockwise VNode,
         * or wrap around to firstKey() if tailMap is empty.
         * <p>Time Complexity: O(log(N * V))
         * <p>Space Complexity: O(1)
         */
        public synchronized String getNode(String key) {
            // Step 1: Handle empty ring and compute 64-bit hash of the key
            if (ring.isEmpty()) return null;
            long hash = hash(key);
            // Step 2: Find first VNode >= key hash, wrapping around to ring start if needed
            SortedMap<Long, String> tailMap = ring.tailMap(hash);
            long targetHash = tailMap.isEmpty() ? ring.firstKey() : tailMap.firstKey();
            return ring.get(targetHash);
        }

        public int getTotalVirtualNodes() {
            return ring.size();
        }

        private long hash(String key) {
            try {
                MessageDigest md = MessageDigest.getInstance("MD5");
                byte[] digest = md.digest(key.getBytes());
                // Use first 8 bytes for 64-bit positive hash
                long h = 0;
                for (int i = 0; i < 8; i++) {
                    h = (h << 8) | (digest[i] & 0xFF);
                }
                return h & 0x7FFFFFFFFFFFFFFFL;
            } catch (NoSuchAlgorithmException e) {
                return key.hashCode() & 0x7FFFFFFFL;
            }
        }
    }

    // ------------------------------------------------------------------------
    // 2. Smooth Weighted Round Robin Load Balancer (Nginx Algorithm)
    // ------------------------------------------------------------------------
    /**
     * Smooth Weighted Round Robin (SWRR) load balancer matching Nginx's upstream algorithm.
     *
     * <p>Approach: On each selection, increment every server's currentWeight by its configured
     * static weight, pick the server with the highest currentWeight, and subtract totalWeight
     * from the selected server's currentWeight so traffic is smoothly interleaved.
     *
     * <p>Time Complexity: O(N) per selectServer call where N = number of servers
     * <p>Space Complexity: O(N)
     *
     * <p>Problem with naive Weighted Round Robin:
     * With weights {A:5, B:1, C:1}, naive WRR sends 5 straight requests to A (A,A,A,A,A,B,C),
     * causing temporary load spikes on A.
     *
     * Smooth Weighted Round Robin (SWRR) interleaves requests smoothly: (A,A,B,A,C,A,A).
     */
    public static class SmoothWeightedRoundRobin {
        public static class Server {
            public final String name;
            public final int weight;
            public int currentWeight;

            public Server(String name, int weight) {
                this.name = name;
                this.weight = weight;
                this.currentWeight = 0;
            }
        }

        private final List<Server> servers = new ArrayList<>();
        private int totalWeight = 0;

        public synchronized void addServer(String name, int weight) {
            servers.add(new Server(name, weight));
            totalWeight += weight;
        }

        /**
         * Selects the next server according to Smooth Weighted Round Robin.
         *
         * <p>Approach: Add static weight to each server's currentWeight, select max,
         * and penalize the winner by totalWeight.
         * <p>Time Complexity: O(N)
         * <p>Space Complexity: O(1)
         */
        public synchronized String selectServer() {
            // Step 1: Guard against empty server pool
            if (servers.isEmpty()) return null;

            // Step 2: Increment each server's currentWeight and track the highest
            Server best = null;
            for (Server s : servers) {
                s.currentWeight += s.weight;
                if (best == null || s.currentWeight > best.currentWeight) {
                    best = s;
                }
            }

            // Step 3: Subtract totalWeight from the chosen server to smooth future turns
            if (best != null) {
                best.currentWeight -= totalWeight;
                return best.name;
            }
            return null;
        }
    }

    // ------------------------------------------------------------------------
    // 3. Leader Election with Heartbeat & Lease Simulator
    // ------------------------------------------------------------------------
    /**
     * Simulates deterministic lease-based leader election with failover.
     *
     * <p>Approach: Validates whether the current leader is still alive and holds an
     * unexpired lease; if not, deterministically elects the alive node with the
     * lexicographically smallest ID and grants a fresh TTL lease.
     *
     * <p>Time Complexity: O(N) per electLeader call where N = number of cluster nodes
     * <p>Space Complexity: O(N)
     */
    public static class LeaderElectionCluster {
        public static class Node {
            public final String id;
            public volatile boolean isLeader = false;
            public volatile boolean isAlive = true;

            public Node(String id) {
                this.id = id;
            }
        }

        private final List<Node> nodes = new ArrayList<>();
        private final AtomicReference<String> currentLeader = new AtomicReference<>(null);
        private final AtomicLong leaseExpiryTime = new AtomicLong(0);
        private final long LEASE_DURATION_MS = 300;

        public void addNode(Node node) {
            nodes.add(node);
        }

        /**
         * Checks current leader liveness/lease and elects a new leader if needed.
         *
         * <p>Approach: Verify active leader + lease expiry; on failure, scan alive nodes
         * for lowest ID and update leaseExpiryTime.
         * <p>Time Complexity: O(N)
         * <p>Space Complexity: O(1)
         */
        public synchronized void electLeader() {
            long now = System.currentTimeMillis();
            String leaderId = currentLeader.get();

            // Step 1: Check if current leader is alive and its lease has not expired
            boolean leaderValid = false;
            if (leaderId != null) {
                for (Node n : nodes) {
                    if (n.id.equals(leaderId) && n.isAlive && now < leaseExpiryTime.get()) {
                        leaderValid = true;
                        break;
                    }
                }
            }

            // Step 2: If leader is dead or lease expired, elect lowest-ID alive node
            if (!leaderValid) {
                // Elect lowest ID alive node as new leader (Deterministic Coordinator election)
                Node newLeader = null;
                for (Node n : nodes) {
                    if (n.isAlive) {
                        if (newLeader == null || n.id.compareTo(newLeader.id) < 0) {
                            newLeader = n;
                        }
                    }
                }

                // Step 3: Update node leader flags and grant new lease TTL
                for (Node n : nodes) {
                    n.isLeader = (newLeader != null && n.id.equals(newLeader.id));
                }

                if (newLeader != null) {
                    currentLeader.set(newLeader.id);
                    leaseExpiryTime.set(now + LEASE_DURATION_MS);
                } else {
                    currentLeader.set(null);
                }
            }
        }

        public String getLeaderId() {
            return currentLeader.get();
        }
    }

    // ------------------------------------------------------------------------
    // 4. Vector Clocks for Distributed Causality Tracking
    // ------------------------------------------------------------------------
    /**
     * Logical Vector Clock for tracking causal ordering and detecting concurrent conflicts.
     *
     * <p>Approach: Maintains a map of nodeId -> logical counter. Local events increment
     * the node's own counter, message receives merge element-wise maxima, and compare()
     * determines happens-before (-1), happens-after (1), equal (0), or concurrent conflict (2).
     *
     * <p>Time Complexity: O(1) for increment; O(N) for merge and compare (N = distinct nodes)
     * <p>Space Complexity: O(N)
     *
     * <p>Vector Clock Comparison:
     * - VC1 happens-before VC2 if for all nodes i: VC1[i] <= VC2[i] and exists j: VC1[j] < VC2[j].
     * - Otherwise, if neither happens-before the other, the events are CONCURRENT (Conflict/Split-Brain).
     */
    public static class VectorClock {
        private final Map<String, Integer> clock = new HashMap<>();

        public VectorClock() {}

        public VectorClock(VectorClock other) {
            this.clock.putAll(other.clock);
        }

        /**
         * Increments the logical clock entry for the specified node on a local event.
         *
         * <p>Approach: Increment nodeId counter in clock map by 1.
         * <p>Time Complexity: O(1)
         * <p>Space Complexity: O(1)
         */
        public synchronized void increment(String nodeId) {
            // Step 1: Advance this node's logical counter by 1
            clock.put(nodeId, clock.getOrDefault(nodeId, 0) + 1);
        }

        /**
         * Merges a remote VectorClock into this clock by taking element-wise maxima.
         *
         * <p>Approach: For every node in other.clock, update local entry to max(local, remote).
         * <p>Time Complexity: O(N)
         * <p>Space Complexity: O(N)
         */
        public synchronized void merge(VectorClock other) {
            // Step 1: Take element-wise maximum across all entries in the incoming clock
            for (Map.Entry<String, Integer> entry : other.clock.entrySet()) {
                clock.put(entry.getKey(), Math.max(clock.getOrDefault(entry.getKey(), 0), entry.getValue()));
            }
        }

        /**
         * Compares two vector clocks to determine causal relationship or concurrency.
         *
         * <p>Approach: Scan the union of node keys, tracking whether vc1 &gt; vc2 or vc2 &gt; vc1
         * on any coordinate; both flags true indicates a concurrent conflict (returns 2).
         * <p>Time Complexity: O(N)
         * <p>Space Complexity: O(N)
         */
        public static int compare(VectorClock vc1, VectorClock vc2) {
            // Step 1: Collect union of all node IDs across both clocks
            boolean vc1Greater = false;
            boolean vc2Greater = false;

            Set<String> allNodes = new HashSet<>(vc1.clock.keySet());
            allNodes.addAll(vc2.clock.keySet());

            // Step 2: Compare counters coordinate-by-coordinate
            for (String node : allNodes) {
                int c1 = vc1.clock.getOrDefault(node, 0);
                int c2 = vc2.clock.getOrDefault(node, 0);

                if (c1 > c2) vc1Greater = true;
                if (c2 > c1) vc2Greater = true;
            }

            // Step 3: Classify causal relationship (after, before, equal, or concurrent conflict)
            if (vc1Greater && !vc2Greater) return 1;   // vc1 is strictly after vc2
            if (vc2Greater && !vc1Greater) return -1;  // vc1 is strictly before vc2
            if (!vc1Greater && !vc2Greater) return 0;  // identical
            return 2;                                  // Concurrent (Conflict!)
        }
    }

    // ------------------------------------------------------------------------
    // Test Suite for Distributed Systems Building Blocks
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING DISTRIBUTED SYSTEMS CORE TEST SUITE ");
        System.out.println("=================================================");

        // 1. Consistent Hashing with VNodes
        List<String> nodes = Arrays.asList("Server-A", "Server-B", "Server-C");
        ConsistentHashRing ring = new ConsistentHashRing(100, nodes);
        assert ring.getTotalVirtualNodes() == 300;

        // Distribute 1000 keys and verify balanced distribution
        Map<String, Integer> distribution = new HashMap<>();
        for (int i = 0; i < 1000; i++) {
            String server = ring.getNode("user_key_" + i);
            distribution.put(server, distribution.getOrDefault(server, 0) + 1);
        }

        // Each server should get roughly 1/3 (between 250 and 420 keys)
        for (String node : nodes) {
            int count = distribution.getOrDefault(node, 0);
            assert count > 200 && count < 450 : "Uneven distribution on " + node + ": " + count;
        }

        // Add a server and verify minimal repartitioning
        Map<String, String> beforeMap = new HashMap<>();
        for (int i = 0; i < 1000; i++) {
            beforeMap.put("k_" + i, ring.getNode("k_" + i));
        }

        ring.addNode("Server-D");
        int migratedKeys = 0;
        for (int i = 0; i < 1000; i++) {
            String newServer = ring.getNode("k_" + i);
            if (!newServer.equals(beforeMap.get("k_" + i))) {
                migratedKeys++;
            }
        }
        // When going from 3 to 4 servers, roughly 1/4 (200-320) keys should migrate
        assert migratedKeys > 150 && migratedKeys < 350 : "Expected ~25% key migration, got: " + migratedKeys;

        // 2. Smooth Weighted Round Robin (SWRR)
        SmoothWeightedRoundRobin swrr = new SmoothWeightedRoundRobin();
        swrr.addServer("A", 5);
        swrr.addServer("B", 1);
        swrr.addServer("C", 1);

        List<String> sequence = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            sequence.add(swrr.selectServer());
        }
        // Nginx standard smooth sequence for {A:5, B:1, C:1} -> [A, A, B, A, C, A, A]
        assert sequence.equals(Arrays.asList("A", "A", "B", "A", "C", "A", "A")) : "SWRR sequence mismatch: " + sequence;

        // 3. Leader Election with Failover
        LeaderElectionCluster cluster = new LeaderElectionCluster();
        LeaderElectionCluster.Node n1 = new LeaderElectionCluster.Node("Node-1");
        LeaderElectionCluster.Node n2 = new LeaderElectionCluster.Node("Node-2");
        cluster.addNode(n1);
        cluster.addNode(n2);

        cluster.electLeader();
        assert cluster.getLeaderId().equals("Node-1") : "Lowest ID Node-1 should be leader";

        // Kill leader and re-elect
        n1.isAlive = false;
        cluster.electLeader();
        assert cluster.getLeaderId().equals("Node-2") : "Node-2 should take over as new leader";

        // 4. Vector Clock Causality
        VectorClock vcA = new VectorClock();
        VectorClock vcB = new VectorClock();

        vcA.increment("NodeA"); // Event on A: {NodeA: 1}
        vcB.merge(vcA);
        vcB.increment("NodeB"); // Event on B after receiving from A: {NodeA: 1, NodeB: 1}

        assert VectorClock.compare(vcA, vcB) == -1 : "vcA happened before vcB";

        // Create concurrent conflict
        VectorClock vcC1 = new VectorClock(vcA);
        VectorClock vcC2 = new VectorClock(vcA);
        vcC1.increment("NodeA"); // {NodeA: 2}
        vcC2.increment("NodeB"); // {NodeA: 1, NodeB: 1}
        assert VectorClock.compare(vcC1, vcC2) == 2 : "Concurrent edits detected";

        System.out.println(" DISTRIBUTED SYSTEMS CORE SUITE ALL PASSED!");
        System.out.println("=================================================");
    }
}
