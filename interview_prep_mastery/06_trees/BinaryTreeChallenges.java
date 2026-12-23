package interview_prep_mastery._06_trees;

import java.util.*;

/**
 * ============================================================================
 * MODULE 06: TREES - COMPREHENSIVE BINARY TREE & BST CHALLENGES
 * ============================================================================
 */
public class BinaryTreeChallenges {

    // TreeNode Definition
    public static class TreeNode {
        public int val;
        public TreeNode left;
        public TreeNode right;
        public TreeNode next;   // For sibling connection
        public TreeNode parent; // For parent pointer challenges

        public TreeNode(int val) {
            this.val = val;
            this.left = null;
            this.right = null;
            this.next = null;
            this.parent = null;
        }
    }

    // ------------------------------------------------------------------------
    // 1. Check if Two Binary Trees are Identical
    // ------------------------------------------------------------------------
    /**
     * Checks whether two binary trees have identical structure and node values.
     *
     * Approach: Recursively compare root values and simultaneously verify left
     * and right subtrees using DFS.
     * Time Complexity: O(min(n1, n2)) where n1, n2 are node counts (O(n) worst case)
     * Space Complexity: O(min(h1, h2)) recursion stack (O(h) worst case)
     */
    public static boolean isIdentical(TreeNode root1, TreeNode root2) {
        // Step 1: Both null means matching empty subtrees
        if (root1 == null && root2 == null) return true;
        // Step 2: One null and one non-null means structural mismatch
        if (root1 == null || root2 == null) return false;
        // Step 3: Verify current values match and recurse on both subtrees
        return (root1.val == root2.val)
                && isIdentical(root1.left, root2.left)
                && isIdentical(root1.right, root2.right);
    }

    // ------------------------------------------------------------------------
    // 2. In-Order Iterator for a Binary Tree
    // ------------------------------------------------------------------------
    /**
     * Lazy in-order iterator over a binary tree / BST.
     *
     * Approach: Simulate recursive in-order traversal with an explicit stack of
     * left-spine nodes; push the left spine of a popped node's right child on next().
     * Time Complexity: O(1) amortized for next() and O(1) for hasNext()
     * Space Complexity: O(h) where h is the tree height
     */
    public static class BSTIterator {
        private Stack<TreeNode> stack = new Stack<>();

        public BSTIterator(TreeNode root) {
            // Step 1: Initialize stack with the leftmost path from root
            pushAllLeft(root);
        }

        private void pushAllLeft(TreeNode node) {
            while (node != null) {
                stack.push(node);
                node = node.left;
            }
        }

        public boolean hasNext() {
            return !stack.isEmpty();
        }

        public int next() {
            // Step 2: Pop the next smallest node
            TreeNode curr = stack.pop();
            // Step 3: Push the left spine of its right subtree for future calls
            pushAllLeft(curr.right);
            return curr.val;
        }
    }

    // ------------------------------------------------------------------------
    // 3. Iterative In-order Traversal of Binary Tree
    // ------------------------------------------------------------------------
    /**
     * Performs in-order traversal (Left -> Root -> Right) without recursion.
     *
     * Approach: Use an explicit stack to descend left as far as possible, visit
     * the popped node, then shift to its right child.
     * Time Complexity: O(n) where n is the number of nodes
     * Space Complexity: O(h) for the explicit stack
     */
    public static List<Integer> inorderTraversalIterative(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        Stack<TreeNode> stack = new Stack<>();
        TreeNode curr = root;

        while (curr != null || !stack.isEmpty()) {
            // Step 1: Reach the leftmost node of the current subtree
            while (curr != null) {
                stack.push(curr);
                curr = curr.left;
            }
            // Step 2: Pop and record the current node
            curr = stack.pop();
            result.add(curr.val);
            // Step 3: Move to the right subtree
            curr = curr.right;
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // 4. In-order Successor of Binary Search Tree (No Parent Pointer)
    // ------------------------------------------------------------------------
    /**
     * Finds the in-order successor of node p in a BST without parent pointers.
     *
     * Approach: Walk down from root; whenever p.val < curr.val, curr is a
     * candidate successor so record it and go left, otherwise go right.
     * Time Complexity: O(h) where h is the height of the BST
     * Space Complexity: O(1)
     */
    public static TreeNode inorderSuccessorBST(TreeNode root, TreeNode p) {
        if (root == null || p == null) return null;
        TreeNode successor = null;
        TreeNode curr = root;

        while (curr != null) {
            if (p.val < curr.val) {
                // Step 1: Current node is greater than p, so it may be the successor; search left
                successor = curr;
                curr = curr.left;
            } else {
                // Step 2: Current node is <= p, so successor must lie in the right subtree
                curr = curr.right;
            }
        }
        return successor;
    }

    // ------------------------------------------------------------------------
    // 5. In-order Successor with Parent Pointers
    // ------------------------------------------------------------------------
    /**
     * Finds the in-order successor of a node when parent pointers are available.
     *
     * Approach: If the node has a right child, return the leftmost node in its
     * right subtree; otherwise walk up parent pointers until turning from a left child.
     * Time Complexity: O(h) where h is tree height
     * Space Complexity: O(1)
     */
    public static TreeNode inorderSuccessorWithParent(TreeNode node) {
        if (node == null) return null;

        // Step 1: Right subtree exists -> successor is the leftmost node in right subtree
        if (node.right != null) {
            TreeNode curr = node.right;
            while (curr.left != null) {
                curr = curr.left;
            }
            return curr;
        }

        // Step 2: No right subtree -> climb up until curr is the left child of its parent
        TreeNode curr = node;
        TreeNode p = node.parent;
        while (p != null && p.right == curr) {
            curr = p;
            p = p.parent;
        }
        return p;
    }

    // ------------------------------------------------------------------------
    // 6. Level Order Traversal of Binary Tree (BFS)
    // ------------------------------------------------------------------------
    /**
     * Returns node values grouped level-by-level from top to bottom.
     *
     * Approach: Use a FIFO queue for BFS and snapshot queue.size() at the start
     * of each iteration to process exactly one level at a time.
     * Time Complexity: O(n) where n is the number of nodes
     * Space Complexity: O(w) where w is the maximum width of the tree (O(n) worst case)
     */
    public static List<List<Integer>> levelOrder(TreeNode root) {
        List<List<Integer>> result = new ArrayList<>();
        if (root == null) return result;
        // Step 1: Seed BFS queue with the root node
        Queue<TreeNode> queue = new LinkedList<>();
        queue.offer(root);

        while (!queue.isEmpty()) {
            // Step 2: Capture current level size and collect its nodes
            int levelSize = queue.size();
            List<Integer> currentLevel = new ArrayList<>();
            for (int i = 0; i < levelSize; i++) {
                TreeNode node = queue.poll();
                currentLevel.add(node.val);
                // Step 3: Enqueue non-null children for the next level
                if (node.left != null) queue.offer(node.left);
                if (node.right != null) queue.offer(node.right);
            }
            result.add(currentLevel);
        }
        return result;
    }

    // ------------------------------------------------------------------------
    // 7. Validate Binary Search Tree (Is BST Valid?)
    // ------------------------------------------------------------------------
    /**
     * Validates whether a binary tree satisfies strict BST ordering invariants.
     *
     * Approach: Top-down DFS passing nullable (min, max) value bounds that
     * narrow as we recurse left or right.
     * Time Complexity: O(n)
     * Space Complexity: O(h) recursion stack
     */
    public static boolean isValidBST(TreeNode root) {
        // Step 1: Start validation with unbounded (null, null) range
        return validateBST(root, null, null);
    }

    private static boolean validateBST(TreeNode node, Integer min, Integer max) {
        if (node == null) return true;
        // Step 2: Check current node against inherited lower and upper bounds
        if ((min != null && node.val <= min) || (max != null && node.val >= max)) {
            return false;
        }
        // Step 3: Narrow upper bound for left subtree and lower bound for right subtree
        return validateBST(node.left, min, node.val) && validateBST(node.right, node.val, max);
    }

    // ------------------------------------------------------------------------
    // 8. Convert Binary Tree to Doubly Linked List (In-Place In-Order)
    // ------------------------------------------------------------------------
    private static TreeNode prevDLL = null;
    private static TreeNode headDLL = null;

    /**
     * Converts a binary tree in-place into a sorted doubly linked list using
     * left as prev and right as next.
     *
     * Approach: Perform in-order DFS while tracking the previously visited node
     * (prevDLL) and linking it bidirectionally with the current node.
     * Time Complexity: O(n)
     * Space Complexity: O(h) recursion stack (O(1) auxiliary heap space)
     */
    public static TreeNode convertToDLL(TreeNode root) {
        // Step 1: Reset state pointers before traversal
        prevDLL = null;
        headDLL = null;
        // Step 2: Thread nodes via in-order DFS
        dllHelper(root);
        return headDLL;
    }

    private static void dllHelper(TreeNode node) {
        if (node == null) return;
        dllHelper(node.left);
        // Step 3: Set head on first visited node, otherwise link prevDLL <-> node
        if (prevDLL == null) {
            headDLL = node;
        } else {
            node.left = prevDLL;
            prevDLL.right = node;
        }
        prevDLL = node;
        dllHelper(node.right);
    }

    // ------------------------------------------------------------------------
    // 9. Print Tree Perimeter (Boundary Traversal)
    // ------------------------------------------------------------------------
    /**
     * Collects the anti-clockwise boundary of a binary tree.
     *
     * Approach: Add root, then walk the left boundary (excluding leaves), collect
     * all leaves left-to-right, and finally add the right boundary bottom-up.
     * Time Complexity: O(n)
     * Space Complexity: O(h) for recursion and right-boundary reversal buffer
     */
    public static List<Integer> treePerimeter(TreeNode root) {
        List<Integer> perimeter = new ArrayList<>();
        if (root == null) return perimeter;
        // Step 1: Add the root node
        perimeter.add(root.val);

        // Step 2: Collect left boundary (top-down, excluding leaves)
        collectLeftBoundary(root.left, perimeter);
        // Step 3: Collect all leaf nodes from left and right subtrees
        collectLeaves(root.left, perimeter);
        collectLeaves(root.right, perimeter);
        // Step 4: Collect right boundary (bottom-up, excluding leaves)
        collectRightBoundary(root.right, perimeter);
        return perimeter;
    }

    private static void collectLeftBoundary(TreeNode node, List<Integer> res) {
        while (node != null) {
            if (node.left != null || node.right != null) res.add(node.val);
            node = (node.left != null) ? node.left : node.right;
        }
    }

    private static void collectLeaves(TreeNode node, List<Integer> res) {
        if (node == null) return;
        if (node.left == null && node.right == null) {
            res.add(node.val);
            return;
        }
        collectLeaves(node.left, res);
        collectLeaves(node.right, res);
    }

    private static void collectRightBoundary(TreeNode node, List<Integer> res) {
        List<Integer> temp = new ArrayList<>();
        while (node != null) {
            if (node.left != null || node.right != null) temp.add(node.val);
            node = (node.right != null) ? node.right : node.left;
        }
        for (int i = temp.size() - 1; i >= 0; i--) {
            res.add(temp.get(i));
        }
    }

    // ------------------------------------------------------------------------
    // 10. Connect Same Level Siblings & All Siblings
    // ------------------------------------------------------------------------
    /**
     * Connects each node's next pointer to its right neighbor on the same level.
     *
     * Approach: Run BFS level-by-level and link prev.next = curr within each
     * level's loop.
     * Time Complexity: O(n)
     * Space Complexity: O(w) where w is the max tree width
     */
    public static void connectSameLevelSiblings(TreeNode root) {
        if (root == null) return;
        Queue<TreeNode> queue = new LinkedList<>();
        queue.offer(root);

        while (!queue.isEmpty()) {
            // Step 1: Process one level and reset prev pointer at level start
            int levelSize = queue.size();
            TreeNode prev = null;
            for (int i = 0; i < levelSize; i++) {
                TreeNode curr = queue.poll();
                // Step 2: Link previous node in this level to current node
                if (prev != null) {
                    prev.next = curr;
                }
                prev = curr;
                // Step 3: Enqueue children for the next level
                if (curr.left != null) queue.offer(curr.left);
                if (curr.right != null) queue.offer(curr.right);
            }
        }
    }

    /**
     * Connects every node's next pointer in sequential level-order across levels.
     *
     * Approach: Run a single continuous BFS without resetting prev between levels,
     * linking each polled node to the previous one.
     * Time Complexity: O(n)
     * Space Complexity: O(w) where w is the max tree width
     */
    public static void connectAllSiblings(TreeNode root) {
        if (root == null) return;
        Queue<TreeNode> queue = new LinkedList<>();
        queue.offer(root);
        // Step 1: Maintain a single prev pointer across the entire BFS
        TreeNode prev = null;

        while (!queue.isEmpty()) {
            TreeNode curr = queue.poll();
            // Step 2: Link previous node in BFS order to current node
            if (prev != null) {
                prev.next = curr;
            }
            prev = curr;
            // Step 3: Enqueue children left-to-right
            if (curr.left != null) queue.offer(curr.left);
            if (curr.right != null) queue.offer(curr.right);
        }
    }

    // ------------------------------------------------------------------------
    // 11. Serialize & Deserialize Binary Tree
    // ------------------------------------------------------------------------
    /**
     * Serializes a binary tree into a comma-delimited pre-order string.
     *
     * Approach: Pre-order DFS emitting node values and "#" for null pointers.
     * Time Complexity: O(n)
     * Space Complexity: O(n) for output string and O(h) recursion stack
     */
    public static String serialize(TreeNode root) {
        // Step 1: Traverse tree in pre-order and append tokens to StringBuilder
        StringBuilder sb = new StringBuilder();
        serializeHelper(root, sb);
        return sb.toString();
    }

    private static void serializeHelper(TreeNode node, StringBuilder sb) {
        if (node == null) {
            sb.append("#,");
            return;
        }
        sb.append(node.val).append(",");
        serializeHelper(node.left, sb);
        serializeHelper(node.right, sb);
    }

    /**
     * Reconstructs a binary tree from its pre-order serialized representation.
     *
     * Approach: Split tokens into a queue and recursively build root, left,
     * and right subtrees in pre-order.
     * Time Complexity: O(n)
     * Space Complexity: O(n) for token queue and O(h) recursion stack
     */
    public static TreeNode deserialize(String data) {
        // Step 1: Tokenize serialized string into a FIFO queue
        Queue<String> nodes = new LinkedList<>(Arrays.asList(data.split(",")));
        // Step 2: Reconstruct tree recursively in pre-order
        return deserializeHelper(nodes);
    }

    private static TreeNode deserializeHelper(Queue<String> nodes) {
        String val = nodes.poll();
        if (val == null || val.equals("#") || val.isEmpty()) return null;
        TreeNode node = new TreeNode(Integer.parseInt(val));
        node.left = deserializeHelper(nodes);
        node.right = deserializeHelper(nodes);
        return node;
    }

    // ------------------------------------------------------------------------
    // 12. Nth Highest Number in BST (Reverse In-order: Right -> Root -> Left)
    // ------------------------------------------------------------------------
    private static int nthCount = 0;
    private static int nthResult = -1;

    /**
     * Finds the Nth largest value in a BST.
     *
     * Approach: Traverse in reverse in-order (Right -> Root -> Left) so nodes
     * are visited in descending order, stopping early once the Nth node is hit.
     * Time Complexity: O(h + n)
     * Space Complexity: O(h) recursion stack
     */
    public static int findNthHighestInBST(TreeNode root, int n) {
        // Step 1: Reset traversal counter and result
        nthCount = 0;
        nthResult = -1;
        // Step 2: Run reverse in-order DFS with early termination
        nthHighestHelper(root, n);
        return nthResult;
    }

    private static void nthHighestHelper(TreeNode node, int n) {
        if (node == null || nthCount >= n) return;
        nthHighestHelper(node.right, n);
        nthCount++;
        if (nthCount == n) {
            nthResult = node.val;
            return;
        }
        nthHighestHelper(node.left, n);
    }

    // ------------------------------------------------------------------------
    // 13. Mirror Binary Tree Nodes
    // ------------------------------------------------------------------------
    /**
     * Inverts a binary tree in-place so every node's left and right subtrees swap.
     *
     * Approach: Recursively mirror left and right subtrees bottom-up, then swap
     * the node's left and right child references.
     * Time Complexity: O(n)
     * Space Complexity: O(h) recursion stack
     */
    public static TreeNode mirrorBinaryTree(TreeNode root) {
        if (root == null) return null;
        // Step 1: Recursively mirror left and right subtrees
        TreeNode left = mirrorBinaryTree(root.left);
        TreeNode right = mirrorBinaryTree(root.right);
        // Step 2: Swap mirrored children on the current node
        root.left = right;
        root.right = left;
        return root;
    }

    // ------------------------------------------------------------------------
    // 14. Delete Zero Sum Sub-Trees (Post-order evaluation)
    // ------------------------------------------------------------------------
    /**
     * Removes any subtree whose node values sum to zero.
     *
     * Approach: Post-order DFS computes each child subtree's sum first; if a
     * child subtree sums to 0, detach it before returning the parent's sum.
     * Time Complexity: O(n)
     * Space Complexity: O(h) recursion stack
     */
    public static TreeNode deleteZeroSumSubtree(TreeNode root) {
        if (root == null) return null;
        // Step 1: Evaluate subtree sums bottom-up and prune zero-sum children
        int sum = deleteZeroSumHelper(root);
        // Step 2: If the entire tree sums to zero, return null
        if (sum == 0) return null;
        return root;
    }

    private static int deleteZeroSumHelper(TreeNode node) {
        if (node == null) return 0;
        int leftSum = deleteZeroSumHelper(node.left);
        int rightSum = deleteZeroSumHelper(node.right);
        if (leftSum == 0 && node.left != null) node.left = null;
        if (rightSum == 0 && node.right != null) node.right = null;
        return node.val + (node.left == null ? 0 : leftSum) + (node.right == null ? 0 : rightSum);
    }

    // ------------------------------------------------------------------------
    // 15. Convert N-ary Tree to Binary Tree (Left-Child Right-Sibling)
    // ------------------------------------------------------------------------
    public static class NaryTreeNode {
        public int val;
        public List<NaryTreeNode> children = new ArrayList<>();
        public NaryTreeNode(int val) {
            this.val = val;
        }
    }

    /**
     * Encodes an N-ary tree as a Binary Tree using Left-Child Right-Sibling.
     *
     * Approach: Map a node's first child to binary left, and chain remaining
     * siblings along binary right pointers recursively.
     * Time Complexity: O(n) where n is total nodes in the N-ary tree
     * Space Complexity: O(h) recursion stack where h is the N-ary tree height
     */
    public static TreeNode convertNaryToBinary(NaryTreeNode root) {
        if (root == null) return null;
        // Step 1: Create corresponding binary node
        TreeNode bNode = new TreeNode(root.val);
        if (!root.children.isEmpty()) {
            // Step 2: First child becomes the binary left child
            bNode.left = convertNaryToBinary(root.children.get(0));
            // Step 3: Remaining siblings chain along the right pointers
            TreeNode curr = bNode.left;
            for (int i = 1; i < root.children.size(); i++) {
                curr.right = convertNaryToBinary(root.children.get(i));
                curr = curr.right;
            }
        }
        return bNode;
    }

    // ------------------------------------------------------------------------
    // Test Suite for Tree Challenges
    // ------------------------------------------------------------------------
    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" RUNNING TREE CHALLENGES TEST SUITE ");
        System.out.println("=================================================");

        // Build sample BST:
        //        10
        //       /  \
        //      5    15
        //     / \     \
        //    2   7     20
        TreeNode root = new TreeNode(10);
        root.left = new TreeNode(5);
        root.right = new TreeNode(15);
        root.left.left = new TreeNode(2);
        root.left.right = new TreeNode(7);
        root.right.right = new TreeNode(20);

        // 1. Identical Check
        assert isIdentical(root, deserialize(serialize(root)));

        // 2. BST Iterator
        BSTIterator it = new BSTIterator(root);
        List<Integer> iterVals = new ArrayList<>();
        while (it.hasNext()) iterVals.add(it.next());
        assert iterVals.equals(Arrays.asList(2, 5, 7, 10, 15, 20));

        // 3. Iterative Inorder
        assert inorderTraversalIterative(root).equals(Arrays.asList(2, 5, 7, 10, 15, 20));

        // 4. Inorder Successor
        TreeNode succ = inorderSuccessorBST(root, root.left.right); // successor of 7 -> 10
        assert succ != null && succ.val == 10;

        // 5. Level Order
        List<List<Integer>> levels = levelOrder(root);
        assert levels.size() == 3;
        assert levels.get(0).equals(Collections.singletonList(10));

        // 6. Valid BST
        assert isValidBST(root);

        // 7. Tree Perimeter
        List<Integer> perim = treePerimeter(root);
        assert perim.get(0) == 10;

        // 8. Sibling Connection
        connectSameLevelSiblings(root);
        assert root.left.next == root.right;
        assert root.left.left.next == root.left.right;

        // 9. Nth Highest in BST
        assert findNthHighestInBST(root, 2) == 15; // 2nd highest is 15

        // 10. Mirror Tree
        TreeNode mirrored = mirrorBinaryTree(deserialize(serialize(root)));
        assert mirrored.left.val == 15 && mirrored.right.val == 5;

        // 11. Zero Sum Subtree deletion
        TreeNode zTree = new TreeNode(8);
        zTree.left = new TreeNode(5);
        zTree.right = new TreeNode(6);
        zTree.left.left = new TreeNode(-2);
        zTree.left.right = new TreeNode(-3); // Subtree rooted at zTree.left has sum 5 + (-2) + (-3) = 0
        zTree = deleteZeroSumSubtree(zTree);
        assert zTree.left == null && zTree.right != null;

        // 12. N-ary to Binary
        NaryTreeNode nRoot = new NaryTreeNode(1);
        nRoot.children.add(new NaryTreeNode(2));
        nRoot.children.add(new NaryTreeNode(3));
        nRoot.children.add(new NaryTreeNode(4));
        TreeNode bConv = convertNaryToBinary(nRoot);
        assert bConv.val == 1 && bConv.left.val == 2 && bConv.left.right.val == 3;

        System.out.println(" TREE CHALLENGES ALL PASSED!");
        System.out.println("=================================================");
    }
}
