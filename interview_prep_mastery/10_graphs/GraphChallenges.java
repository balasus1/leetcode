package interview_prep_mastery._10_graphs;

import java.util.*;

/**
 * ============================================================================
 * MODULE 10: GRAPHS - COMPREHENSIVE CHALLENGES 1 TO 8
 * ============================================================================
 */
public class GraphChallenges {

    // Graph Adjacency List Representation
    public static class Graph {
        public int vertices;
        public List<List<Integer>> adjList;

        public Graph(int vertices) {
            this.vertices = vertices;
            this.adjList = new ArrayList<>(vertices);
            for (int i = 0; i < vertices; i++) {
                this.adjList.add(new ArrayList<>());
            }
        }

        public void addDirectedEdge(int source, int destination) {
            if (source < vertices && destination < vertices) {
                this.adjList.get(source).add(destination);
            }
        }

        public void addUndirectedEdge(int source, int destination) {
            if (source < vertices && destination < vertices) {
                this.adjList.get(source).add(destination);
                this.adjList.get(destination).add(source);
            }
        }
    }

    // ------------------------------------------------------------------------
    // 1. What is a Bipartite Graph? (2-Coloring Check)
    // ------------------------------------------------------------------------
    /**
     * Checks whether a graph is bipartite (2-colorable with no adjacent same-color vertices).
     *
     * <p>Approach: Run BFS from every uncolored vertex, alternating colors (1 and -1)
     * across neighbors. If any edge connects two vertices of the same color, return false.
     *
     * <p>Time Complexity: O(V + E)
     * <p>Space Complexity: O(V) for colors array and BFS queue
     */
    public static boolean isBipartite(Graph g) {
        // Step 1: Handle empty graph and initialize color array (0 = uncolored)
        if (g == null || g.vertices == 0) return true;
        int[] colors = new int[g.vertices]; // 0: uncolored, 1: blue, -1: red
        Queue<Integer> queue = new LinkedList<>();

        // Step 2: Iterate all vertices to cover disconnected components
        for (int i = 0; i < g.vertices; i++) {
            if (colors[i] == 0) {
                colors[i] = 1;
                queue.offer(i);

                // Step 3: BFS 2-coloring; assign opposite color or detect conflict
                while (!queue.isEmpty()) {
                    int u = queue.poll();
                    for (int v : g.adjList.get(u)) {
                        if (colors[v] == 0) {
                            colors[v] = -colors[u];
                            queue.offer(v);
                        } else if (colors[v] == colors[u]) {
                            return false; // Same color adjacent!
                        }
                    }
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------
    // Challenge 1: Implement Breadth First Search (BFS)
    // ------------------------------------------------------------------------
    /**
     * Performs level-order Breadth-First Search across all components of the graph.
     *
     * <p>Approach: Use a FIFO Queue and a visited[] array, launching BFS from each
     * unvisited vertex so disconnected components are also traversed.
     *
     * <p>Time Complexity: O(V + E)
     * <p>Space Complexity: O(V) for visited array and queue
     */
    public static List<Integer> bfs(Graph g) {
        // Step 1: Initialize output list, visited array, and FIFO queue
        List<Integer> result = new ArrayList<>();
        if (g == null || g.vertices == 0) return result;
        boolean[] visited = new boolean[g.vertices];
        Queue<Integer> queue = new LinkedList<>();

        // Step 2: Traverse every unvisited component
        for (int i = 0; i < g.vertices; i++) {
            if (!visited[i]) {
                visited[i] = true;
                queue.offer(i);
                // Step 3: Process vertices level-by-level
                while (!queue.isEmpty()) {
                    int u = queue.poll();
                    result.add(u);
                    for (int v : g.adjList.get(u)) {
                        if (!visited[v]) {
                            visited[v] = true;
                            queue.offer(v);
                        }
                    }
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // Challenge 2: Implement Depth First Search (DFS)
    // ------------------------------------------------------------------------
    /**
     * Performs recursive Depth-First Search across all components of the graph.
     *
     * <p>Approach: Iterate through all vertices and invoke recursive dfsHelper on
     * any unvisited vertex to explore as deep as possible before backtracking.
     *
     * <p>Time Complexity: O(V + E)
     * <p>Space Complexity: O(V) for visited array and recursion call stack
     */
    public static List<Integer> dfs(Graph g) {
        // Step 1: Initialize result list and visited array
        List<Integer> result = new ArrayList<>();
        if (g == null || g.vertices == 0) return result;
        boolean[] visited = new boolean[g.vertices];

        // Step 2: Launch recursive DFS from each unvisited vertex
        for (int i = 0; i < g.vertices; i++) {
            if (!visited[i]) {
                dfsHelper(g, i, visited, result);
            }
        }
        return result;
    }

    private static void dfsHelper(Graph g, int u, boolean[] visited, List<Integer> result) {
        // Step 3: Mark current vertex visited, record it, and recurse on unvisited neighbors
        visited[u] = true;
        result.add(u);
        for (int v : g.adjList.get(u)) {
            if (!visited[v]) {
                dfsHelper(g, v, visited, result);
            }
        }
    }

    // ------------------------------------------------------------------------
    // Challenge 3: Cycle Detection in a Directed Graph
    // ------------------------------------------------------------------------
    /**
     * Detects whether a directed graph contains at least one cycle.
     *
     * <p>Approach: Run DFS while tracking both globally visited vertices and
     * vertices currently on the active recursion stack (recStack). Encountering
     * an edge to a vertex in recStack indicates a back-edge (cycle).
     *
     * <p>Time Complexity: O(V + E)
     * <p>Space Complexity: O(V) for visited[], recStack[], and recursion stack
     */
    public static boolean detectCycleInDirectedGraph(Graph g) {
        // Step 1: Handle empty graph and initialize visited + active recursion stack
        if (g == null || g.vertices == 0) return false;
        boolean[] visited = new boolean[g.vertices];
        boolean[] recStack = new boolean[g.vertices];

        // Step 2: Check each unvisited component for a cycle
        for (int i = 0; i < g.vertices; i++) {
            if (!visited[i]) {
                if (cycleDfs(g, i, visited, recStack)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean cycleDfs(Graph g, int u, boolean[] visited, boolean[] recStack) {
        // Step 3: Mark u as visited and on the active recursion stack
        visited[u] = true;
        recStack[u] = true;

        // Step 4: Explore outgoing edges; back-edge to recStack[v] confirms a cycle
        for (int v : g.adjList.get(u)) {
            if (!visited[v] && cycleDfs(g, v, visited, recStack)) {
                return true;
            } else if (recStack[v]) {
                return true; // Back-edge detected
            }
        }
        // Step 5: Remove u from active recursion stack before backtracking
        recStack[u] = false;
        return false;
    }

    // ------------------------------------------------------------------------
    // Challenge 4: Find "Mother Vertex" in a Directed Graph
    // ------------------------------------------------------------------------
    /**
     * Finds a vertex from which every other vertex in the directed graph is reachable.
     *
     * <p>Approach: Kosaraju-inspired 2-pass DFS. The last vertex whose DFS call finishes
     * in pass 1 is the only possible mother vertex candidate. Pass 2 verifies whether
     * all V vertices are reachable from that candidate.
     *
     * <p>Time Complexity: O(V + E)
     * <p>Space Complexity: O(V)
     */
    public static int findMotherVertex(Graph g) {
        // Step 1: Guard against empty graph and track last-finished DFS vertex
        if (g == null || g.vertices == 0) return -1;
        boolean[] visited = new boolean[g.vertices];
        int lastFinished = -1;

        // Step 2: Pass 1 - find the last finished vertex across all DFS components
        for (int i = 0; i < g.vertices; i++) {
            if (!visited[i]) {
                dfsHelper(g, i, visited, new ArrayList<>());
                lastFinished = i;
            }
        }

        // Step 3: Pass 2 - verify that lastFinished can reach all V vertices
        Arrays.fill(visited, false);
        List<Integer> reach = new ArrayList<>();
        dfsHelper(g, lastFinished, visited, reach);
        return reach.size() == g.vertices ? lastFinished : -1;
    }

    // ------------------------------------------------------------------------
    // Challenge 5: Count the Number of Edges in an Undirected Graph
    // ------------------------------------------------------------------------
    /**
     * Counts the total number of edges in an undirected graph.
     *
     * <p>Approach: Apply the Handshaking Lemma — sum the degree (adjacency list size)
     * of every vertex and divide by 2 since each undirected edge is stored twice.
     *
     * <p>Time Complexity: O(V)
     * <p>Space Complexity: O(1)
     */
    public static int countEdges(Graph g) {
        // Step 1: Handle null graph
        if (g == null) return 0;
        // Step 2: Sum degrees of all vertices
        int sum = 0;
        for (int i = 0; i < g.vertices; i++) {
            sum += g.adjList.get(i).size();
        }
        // Step 3: Divide by 2 per Handshaking Lemma
        return sum / 2;
    }

    // ------------------------------------------------------------------------
    // Challenge 6: Check if a Path Exists Between Two Vertices
    // ------------------------------------------------------------------------
    /**
     * Determines if a directed or undirected path exists from source to destination.
     *
     * <p>Approach: Run BFS starting from source and return true as soon as
     * destination is discovered among visited neighbors.
     *
     * <p>Time Complexity: O(V + E)
     * <p>Space Complexity: O(V) for visited array and BFS queue
     */
    public static boolean checkPathExists(Graph g, int source, int destination) {
        // Step 1: Validate bounds and handle trivial source == destination case
        if (g == null || source >= g.vertices || destination >= g.vertices) return false;
        if (source == destination) return true;
        boolean[] visited = new boolean[g.vertices];
        Queue<Integer> queue = new LinkedList<>();

        // Step 2: Seed BFS from source
        visited[source] = true;
        queue.offer(source);

        // Step 3: Explore neighbors until destination is reached or queue empties
        while (!queue.isEmpty()) {
            int u = queue.poll();
            for (int v : g.adjList.get(u)) {
                if (v == destination) return true;
                if (!visited[v]) {
                    visited[v] = true;
                    queue.offer(v);
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------
    // Challenge 7: Check if a Directed Graph is a Tree or Not
    // ------------------------------------------------------------------------
    /**
     * Checks whether a directed graph forms a valid rooted tree.
     *
     * <p>Approach: Compute in-degrees for all vertices, verify there is exactly one
     * root (in-degree 0) and all other vertices have in-degree 1, then run DFS from
     * the root to confirm all V vertices are reachable (no disconnected cycles).
     *
     * <p>Time Complexity: O(V + E)
     * <p>Space Complexity: O(V) for inDegree[], visited[], and DFS stack
     */
    public static boolean isTree(Graph g) {
        // Step 1: Handle empty graph and compute in-degree of every vertex
        if (g == null || g.vertices == 0) return true;
        int[] inDegree = new int[g.vertices];

        for (int i = 0; i < g.vertices; i++) {
            for (int v : g.adjList.get(i)) {
                inDegree[v]++;
            }
        }

        // Step 2: Ensure exactly one root (in-degree 0) and all others have in-degree 1
        int root = -1;
        for (int i = 0; i < g.vertices; i++) {
            if (inDegree[i] == 0) {
                if (root != -1) return false; // More than 1 root
                root = i;
            } else if (inDegree[i] > 1) {
                return false; // More than 1 parent
            }
        }

        if (root == -1) return false; // No root (cycle)

        // Step 3: Verify all vertices are reachable from root (no disconnected components)
        boolean[] visited = new boolean[g.vertices];
        List<Integer> reached = new ArrayList<>();
        dfsHelper(g, root, visited, reached);

        return reached.size() == g.vertices;
    }

    // ------------------------------------------------------------------------
    // Challenge 8: Find Length of Shortest Path between Two Vertices
    // ------------------------------------------------------------------------
    /**
     * Finds the shortest unweighted path length (edge count) from source to destination.
     *
     * <p>Approach: Run BFS from source while tracking distance[] initialized to -1.
     * The first time destination is reached, its distance is guaranteed to be minimal.
     *
     * <p>Time Complexity: O(V + E)
     * <p>Space Complexity: O(V) for distance[] and BFS queue
     */
    public static int findShortestPathLength(Graph g, int source, int destination) {
        // Step 1: Validate inputs and handle trivial source == destination case
        if (g == null || source >= g.vertices || destination >= g.vertices) return -1;
        if (source == destination) return 0;
        // Step 2: Initialize distance array (-1 = unvisited) and seed BFS at source
        int[] distance = new int[g.vertices];
        Arrays.fill(distance, -1);
        Queue<Integer> queue = new LinkedList<>();

        distance[source] = 0;
        queue.offer(source);

        // Step 3: Relax edges level-by-level; return immediately upon reaching destination
        while (!queue.isEmpty()) {
            int u = queue.poll();
            for (int v : g.adjList.get(u)) {
                if (distance[v] == -1) {
                    distance[v] = distance[u] + 1;
                    if (v == destination) return distance[v];
                    queue.offer(v);
                }
            }
        }
        return -1; // Unreachable
    }

    // ------------------------------------------------------------------------
    // Test Suite for Graph Challenges
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING GRAPH CHALLENGES TEST SUITE ");
        System.out.println("=================================================");

        // 1. BFS & DFS
        Graph g = new Graph(5);
        g.addDirectedEdge(0, 1);
        g.addDirectedEdge(0, 2);
        g.addDirectedEdge(1, 3);
        g.addDirectedEdge(2, 4);

        assert bfs(g).equals(Arrays.asList(0, 1, 2, 3, 4));
        assert dfs(g).equals(Arrays.asList(0, 1, 3, 2, 4));

        // 2. Bipartite
        Graph bipGraph = new Graph(4);
        bipGraph.addUndirectedEdge(0, 1);
        bipGraph.addUndirectedEdge(1, 2);
        bipGraph.addUndirectedEdge(2, 3);
        bipGraph.addUndirectedEdge(3, 0);
        assert isBipartite(bipGraph);

        // 3. Cycle Detection
        assert !detectCycleInDirectedGraph(g);
        g.addDirectedEdge(3, 0); // Adds cycle 0 -> 1 -> 3 -> 0
        assert detectCycleInDirectedGraph(g);

        // 4. Mother Vertex
        Graph gMother = new Graph(4);
        gMother.addDirectedEdge(0, 1);
        gMother.addDirectedEdge(0, 2);
        gMother.addDirectedEdge(1, 3);
        assert findMotherVertex(gMother) == 0;

        // 5. Count Edges
        Graph gUndirected = new Graph(3);
        gUndirected.addUndirectedEdge(0, 1);
        gUndirected.addUndirectedEdge(1, 2);
        gUndirected.addUndirectedEdge(2, 0);
        assert countEdges(gUndirected) == 3;

        // 6. Path Exists
        assert checkPathExists(gMother, 0, 3);
        assert !checkPathExists(gMother, 3, 0);

        // 7. Tree Check
        Graph gTree = new Graph(4);
        gTree.addDirectedEdge(0, 1);
        gTree.addDirectedEdge(0, 2);
        gTree.addDirectedEdge(1, 3);
        assert isTree(gTree);

        // 8. Shortest Path Length
        assert findShortestPathLength(gMother, 0, 3) == 2;

        System.out.println(" GRAPH CHALLENGES ALL PASSED!");
        System.out.println("=================================================");
    }
}
