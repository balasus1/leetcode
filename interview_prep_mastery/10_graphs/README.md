# Section 10: Graph Theory & Algorithms Mastery Guide

A **Graph** $G = (V, E)$ consists of a set of vertices $V$ and edges $E$. Graphs can be directed/undirected, weighted/unweighted, cyclic/acyclic (DAG).

---

## Graph Representations: Adjacency List vs Matrix

| Feature | Adjacency List `List<List<Integer>>` | Adjacency Matrix `int[V][V]` |
| :--- | :--- | :--- |
| **Space Complexity** | $O(V + E)$ (Optimal for sparse graphs) | $O(V^2)$ (Better for dense graphs) |
| **Add Edge** | $O(1)$ | $O(1)$ |
| **Check Edge $(u, v)$** | $O(\text{deg}(u))$ | $O(1)$ |
| **Traverse All Neighbors** | $O(\text{deg}(u))$ | $O(V)$ |

---

## Graph Algorithm Complexities & Cheat Sheet

| Algorithm | Primary Purpose | Time Complexity | Space Complexity |
| :--- | :--- | :--- | :--- |
| **Breadth-First Search (BFS)** | Shortest path in unweighted graphs, level-order | $O(V + E)$ | $O(V)$ |
| **Depth-First Search (DFS)** | Reachability, connected components, mother vertex | $O(V + E)$ | $O(V)$ |
| **Bipartite Graph (2-Coloring)**| 2-Coloring graph using BFS/DFS | $O(V + E)$ | $O(V)$ |
| **Cycle in Directed Graph** | 3-Coloring DFS / Recursion Stack tracking | $O(V + E)$ | $O(V)$ |
| **Cycle in Undirected Graph** | Union-Find / DFS with parent pointer | $O(V + E)$ | $O(V)$ |
| **Mother Vertex Discovery** | Kosaraju-inspired last finished DFS vertex | $O(V + E)$ | $O(V)$ |
| **Is Directed Graph a Tree?** | Exactly 1 root (in-degree 0), all others in-degree 1, no cycles | $O(V + E)$ | $O(V)$ |

---

## Complete Problem Catalog in Java

1. **Graph Implementation**: Doubly linked adjacency list with directed/undirected edge insertion.
2. **What is a Bipartite Graph?**: 2-Coloring BFS check.
3. **Challenge 1: Implement Breadth First Search (BFS)**: Full graph traversal handling disconnected components.
4. **Challenge 2: Implement Depth First Search (DFS)**: Recursive DFS handling disconnected components.
5. **Challenge 3: Cycle Detection in a Directed Graph**: DFS with active recursion call stack `recStack[]`.
6. **Challenge 4: Find "Mother Vertex"**: Find last finished vertex in DFS, then verify full reachability.
7. **Challenge 5: Count Edges in Undirected Graph**: Sum of all degrees divided by 2 ($\sum \text{deg}(v) / 2$).
8. **Challenge 6: Check If Path Exists Between Two Vertices**: BFS / DFS reachability query.
9. **Challenge 7: Check If Directed Graph is a Tree**: In-degree validation + single root + cycle check.
10. **Challenge 8: Shortest Path Length between Two Vertices**: BFS distance level tracking.

---

## 🧠 Visual Mental Model

```mermaid
flowchart LR
    G["Graph (Adjacency List V + E)"] --> BFS["BFS Queue: Unweighted Shortest Path"]
    G --> DFS["DFS + Cycle Detect: Islands / Topo Sort"]
    G --> Dij["Dijkstra MinHeap / Union-Find DSU"]
```

---

## Problem-by-Problem Deep Dive

### 1. Bipartite Graph 2-Coloring Check (`isBipartite`)
- **Approach**: Run BFS from each uncolored vertex, alternating colors (`1` and `-1`) for adjacent vertices. Any edge connecting two same-colored vertices proves an odd-length cycle, so the graph is not bipartite.
- **Step-by-Step**:
  1. Initialize `colors[V]` to `0` (uncolored) and a `Queue<Integer>`.
  2. For every uncolored vertex `i`, set `colors[i] = 1` and enqueue `i`.
  3. Poll `u` and inspect neighbors `v`: if `colors[v] == 0`, set `colors[v] = -colors[u]` and enqueue `v`; else if `colors[v] == colors[u]`, return `false`.
- **Time & Space Complexity**: Time $O(V + E)$, Space $O(V)$.

```mermaid
flowchart LR
    V0["0 (Color 1)"] --> V1["1 (Color -1)"]
    V1 --> V2["2 (Color 1)"]
    V2 --> V3["3 (Color -1)"]
    V3 --> V0
```

### 2. Breadth-First Search (`bfs`)
- **Approach**: Use a FIFO `Queue` and `visited[]` boolean array, iterating over all vertices `0..V-1` so disconnected components are also visited level-by-level.
- **Step-by-Step**:
  1. Initialize `result`, `visited[V]`, and `queue`.
  2. For each unvisited vertex `i`, mark `visited[i] = true` and enqueue `i`.
  3. While `queue` is non-empty, poll `u`, append `u` to `result`, and enqueue all unvisited neighbors `v` while marking them visited.
- **Time & Space Complexity**: Time $O(V + E)$, Space $O(V)$.

```mermaid
flowchart TD
    L0["Level 0: [0]"] --> L1["Level 1: [1, 2]"]
    L1 --> L2["Level 2: [3, 4]"]
```

### 3. Depth-First Search (`dfs`)
- **Approach**: Iterate through all vertices and invoke a recursive `dfsHelper` on each unvisited vertex, exploring each branch to its full depth before backtracking.
- **Step-by-Step**:
  1. Initialize `result` and `visited[V]`.
  2. For each vertex `i`, if `!visited[i]`, call `dfsHelper(g, i, visited, result)`.
  3. Inside `dfsHelper`, mark `visited[u] = true`, add `u` to `result`, and recurse on every unvisited neighbor `v`.
- **Time & Space Complexity**: Time $O(V + E)$, Space $O(V)$.

```mermaid
flowchart TD
    N0["0"] -->|"1st branch"| N1["1"]
    N1 --> N3["3"]
    N0 -->|"2nd branch"| N2["2"]
    N2 --> N4["4"]
```

### 4. Cycle Detection in Directed Graph (`detectCycleInDirectedGraph`)
- **Approach**: Perform DFS with two boolean arrays: `visited[]` (globally explored) and `recStack[]` (currently on the active call stack). An edge to a vertex with `recStack[v] == true` is a back-edge indicating a cycle.
- **Step-by-Step**:
  1. Initialize `visited[V]` and `recStack[V]`.
  2. For each unvisited vertex `i`, call `cycleDfs(g, i, visited, recStack)`.
  3. Mark `visited[u] = true` and `recStack[u] = true`. Recurse on unvisited neighbors; if any neighbor has `recStack[v] == true`, return `true`.
  4. Clear `recStack[u] = false` before returning `false`.
- **Time & Space Complexity**: Time $O(V + E)$, Space $O(V)$.

```mermaid
flowchart LR
    U0["0 (recStack=T)"] --> U1["1 (recStack=T)"]
    U1 --> U3["3 (recStack=T)"]
    U3 -->|"Back-edge to recStack[0]=T"| U0
```

### 5. Find Mother Vertex (`findMotherVertex`)
- **Approach**: Kosaraju-inspired 2-pass DFS. In pass 1, the last vertex whose DFS finishes (`lastFinished`) is the only possible mother vertex candidate. Pass 2 runs DFS from `lastFinished` to verify all `V` vertices are reachable.
- **Step-by-Step**:
  1. Run DFS across all unvisited vertices `0..V-1`, updating `lastFinished = i` whenever a top-level DFS completes.
  2. Reset `visited[]` to `false`.
  3. Run `dfsHelper` from `lastFinished` collecting `reach`; return `lastFinished` if `reach.size() == g.vertices`, else `-1`.
- **Time & Space Complexity**: Time $O(V + E)$, Space $O(V)$.

```mermaid
flowchart LR
    P1["Pass 1 DFS: lastFinished = 0"] --> P2["Pass 2 DFS from 0"]
    P2 -->|"Reaches {0, 1, 2, 3} == V"| Ans["Mother Vertex = 0"]
```

### 6. Count Edges in Undirected Graph (`countEdges`)
- **Approach**: Apply the Handshaking Lemma: every undirected edge `(u, v)` contributes `1` to `deg(u)` and `1` to `deg(v)`, so total edges equal $\frac{1}{2}\sum_{v \in V} \text{deg}(v)$.
- **Step-by-Step**:
  1. Return `0` if `g == null`.
  2. Sum `g.adjList.get(i).size()` for all `i` from `0` to `g.vertices - 1`.
  3. Return `sum / 2`.
- **Time & Space Complexity**: Time $O(V)$, Space $O(1)$.

```mermaid
flowchart LR
    Deg["deg(0)=2, deg(1)=2, deg(2)=2"] -->|"Sum = 6"| Div["sum / 2 = 3 Edges"]
```

### 7. Check If Path Exists Between Two Vertices (`checkPathExists`)
- **Approach**: Run BFS starting from `source` and return `true` immediately when `destination` is encountered among neighbors.
- **Step-by-Step**:
  1. Validate vertex bounds; return `true` if `source == destination`.
  2. Mark `visited[source] = true` and enqueue `source`.
  3. Poll `u` and inspect neighbors `v`: if `v == destination`, return `true`; else mark and enqueue unvisited `v`. Return `false` if queue empties.
- **Time & Space Complexity**: Time $O(V + E)$, Space $O(V)$.

```mermaid
flowchart LR
    S["Source: 0"] -->|"BFS"| M["1"]
    M -->|"Found!"| D["Destination: 3 -> true"]
```

### 8. Check If Directed Graph is a Tree (`isTree`)
- **Approach**: Verify the three conditions of a directed rooted tree: (1) exactly one root with `inDegree == 0`, (2) all other vertices have `inDegree == 1`, and (3) all `V` vertices are reachable from the root (no disconnected cycles).
- **Step-by-Step**:
  1. Compute `inDegree[V]` by counting incoming edges across all adjacency lists.
  2. Scan `inDegree[]`: ensure exactly one `root` has `inDegree == 0` and no vertex has `inDegree > 1`.
  3. Run `dfsHelper` from `root` and return `reached.size() == g.vertices`.
- **Time & Space Complexity**: Time $O(V + E)$, Space $O(V)$.

```mermaid
flowchart TD
    R["0 (inDegree=0, Root)"] --> C1["1 (inDegree=1)"]
    R --> C2["2 (inDegree=1)"]
    C1 --> C3["3 (inDegree=1)"]
```

### 9. Shortest Path Length Between Two Vertices (`findShortestPathLength`)
- **Approach**: Run unweighted BFS from `source` with a `distance[]` array initialized to `-1`. Because BFS explores vertices in non-decreasing order of edge count, the first visit to `destination` yields the shortest path length.
- **Step-by-Step**:
  1. Validate bounds; return `0` if `source == destination`.
  2. Fill `distance[]` with `-1`, set `distance[source] = 0`, and enqueue `source`.
  3. Poll `u`; for each unvisited neighbor `v` (`distance[v] == -1`), set `distance[v] = distance[u] + 1`, return immediately if `v == destination`, and enqueue `v`.
- **Time & Space Complexity**: Time $O(V + E)$, Space $O(V)$.

```mermaid
flowchart LR
    S["0 (dist=0)"] -->|"Edge 1"| N1["1 (dist=1)"]
    N1 -->|"Edge 2"| D["3 (dist=2)"]
```
