package com.collabdoc;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;

/**
 * Test harness to verify that concurrent edits converge to the same final state.
 * This tests the core reconciliation logic.
 */
public class ConvergenceTest {

    @Test
    public void testConcurrentInsertsConverge() {
        // Initial document: ["A", "B", "C"]
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C"));
        ListDocument<String> doc2 = doc1.copy();
        
        // User 1 inserts "X" at position 1
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 1, "X", "user1");
        
        // User 2 inserts "Y" at position 2
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 2, "Y", "user2");
        
        // Apply in different orders
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op1.transform(op2));
        
        // Both should converge to the same state
        assertEquals(doc1.getElements(), doc2.getElements());
        assertEquals(Arrays.asList("A", "X", "B", "Y", "C"), doc1.getElements());
    }

    @Test
    public void testConcurrentDeletesConverge() {
        // Initial document: ["A", "B", "C", "D", "E"]
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C", "D", "E"));
        ListDocument<String> doc2 = doc1.copy();
        
        // User 1 deletes at position 1 (removes "B")
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 1, 1, "user1");
        
        // User 2 deletes at position 2 (removes "C")
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 2, 1, "user2");
        
        // Apply in different orders
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op1.transform(op2));
        
        // Both should converge to the same state
        assertEquals(doc1.getElements(), doc2.getElements());
        assertEquals(Arrays.asList("A", "D", "E"), doc1.getElements());
    }

    @Test
    public void testConcurrentInsertAndDeleteConverge() {
        // Initial document: ["A", "B", "C", "D"]
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C", "D"));
        ListDocument<String> doc2 = doc1.copy();
        
        // User 1 inserts "X" at position 2
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 2, "X", "user1");
        
        // User 2 deletes at position 1 (removes "B")
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 1, 1, "user2");
        
        // Apply in different orders
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op1.transform(op2));
        
        // Both should converge to the same state
        assertEquals(doc1.getElements(), doc2.getElements());
        assertEquals(Arrays.asList("A", "X", "C", "D"), doc1.getElements());
    }

    @Test
    public void testOverlappingDeletesConverge() {
        // Initial document: ["A", "B", "C", "D", "E"]
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C", "D", "E"));
        ListDocument<String> doc2 = doc1.copy();
        
        // User 1 deletes positions 1-2 (removes "B", "C")
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 1, 2, "user1");
        
        // User 2 deletes positions 2-3 (removes "C", "D")
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 2, 2, "user2");
        
        // Apply in different orders
        doc1.applyOperation(op1);
        EditOperation<String> transformedOp2 = op2.transform(op1);
        if (transformedOp2.getType() != EditOperation.OperationType.RETAIN) {
            doc1.applyOperation(transformedOp2);
        }
        
        doc2.applyOperation(op2);
        EditOperation<String> transformedOp1 = op1.transform(op2);
        if (transformedOp1.getType() != EditOperation.OperationType.RETAIN) {
            doc2.applyOperation(transformedOp1);
        }
        
        // Both should converge to the same state
        assertEquals(doc1.getElements(), doc2.getElements());
        // Should remove B, C, D, leaving A, E
        assertEquals(Arrays.asList("A", "E"), doc1.getElements());
    }

    @Test
    public void testInsertAtSamePositionConverges() {
        // Initial document: ["A", "B", "C"]
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C"));
        ListDocument<String> doc2 = doc1.copy();
        
        // Both users insert at position 1
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 1, "X", "user1");
        
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 1, "Y", "user2");
        
        // Apply in different orders
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op1.transform(op2));
        
        // Both should converge to the same state
        assertEquals(doc1.getElements(), doc2.getElements());
        // User 1 comes alphabetically before user 2, so user 1's insert comes first
        assertEquals(Arrays.asList("A", "X", "Y", "B", "C"), doc1.getElements());
    }

    @Test
    public void testDeleteThenInsertConverges() {
        // Initial document: ["A", "B", "C", "D"]
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C", "D"));
        ListDocument<String> doc2 = doc1.copy();
        
        // User 1 deletes at position 1
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 1, 1, "user1");
        
        // User 2 inserts at position 0
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 0, "X", "user2");
        
        // Apply in different orders
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op1.transform(op2));
        
        // Both should converge to the same state
        assertEquals(doc1.getElements(), doc2.getElements());
        assertEquals(Arrays.asList("X", "A", "C", "D"), doc1.getElements());
    }

    @Test
    public void testOperationCollectorReconciliation() {
        ReconcilingOperationCollector<String> collector = new ReconcilingOperationCollector<>();
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C"));
        ListDocument<String> doc2 = doc1.copy();
        
        // User 1 submits operation
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 1, "X", "user1");
        
        // User 2 submits operation
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 2, "Y", "user2");
        
        // Submit operations (order may vary)
        collector.submitOperation(op1).join();
        collector.submitOperation(op2).join();
        
        // Apply operations to both documents
        List<EditOperation<String>> ops = collector.getOperationsAfterVersion(0);
        for (EditOperation<String> op : ops) {
            doc1.applyOperation(op);
            doc2.applyOperation(op);
        }
        
        // Both should have the same state
        assertEquals(doc1.getElements(), doc2.getElements());
    }

    @Test
    public void testComplexScenario() {
        // Initial document: ["A", "B", "C", "D", "E"]
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C", "D", "E"));
        ListDocument<String> doc2 = doc1.copy();
        
        // User 1: insert "X" at position 2
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 2, "X", "user1");
        
        // User 2: delete at position 1 (remove "B")
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 1, 1, "user2");
        
        // User 3: insert "Y" at position 3
        EditOperation<String> op3 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 3, "Y", "user3");
        
        // Apply in different orders
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        doc1.applyOperation(op3.transform(op1).transform(op2.transform(op1)));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op3.transform(op2));
        doc2.applyOperation(op1.transform(op2).transform(op3.transform(op2)));
        
        // Both should converge to the same state (the key requirement)
        assertEquals(doc1.getElements(), doc2.getElements());
    }

    @Test
    public void testThreeWayConvergence() {
        // Test convergence with three different clients
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C"));
        ListDocument<String> doc2 = doc1.copy();
        ListDocument<String> doc3 = doc1.copy();
        
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 1, "X", "user1");
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 2, "Y", "user2");
        EditOperation<String> op3 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 0, 1, "user3");
        
        // Apply in different orders on different clients
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        doc1.applyOperation(op3.transform(op1).transform(op2.transform(op1)));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op3.transform(op2));
        doc2.applyOperation(op1.transform(op2).transform(op3.transform(op2)));
        
        doc3.applyOperation(op3);
        doc3.applyOperation(op1.transform(op3));
        doc3.applyOperation(op2.transform(op3).transform(op1.transform(op3)));
        
        // All three should converge to the same state
        assertEquals(doc1.getElements(), doc2.getElements());
        assertEquals(doc2.getElements(), doc3.getElements());
    }

    @Test
    public void testEmptyDocumentOperations() {
        // Test operations on empty document
        ListDocument<String> doc1 = new ListDocument<>();
        ListDocument<String> doc2 = new ListDocument<>();
        
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 0, "A", "user1");
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 0, "B", "user2");
        
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op1.transform(op2));
        
        assertEquals(doc1.getElements(), doc2.getElements());
    }

    @Test
    public void testConsecutiveSameUserOperations() {
        // Test multiple operations from same user
        ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C"));
        ListDocument<String> doc2 = doc1.copy();
        
        EditOperation<String> op1 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 1, "X", "user1");
        EditOperation<String> op2 = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, 2, "Y", "user2");
        EditOperation<String> op3 = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, 0, 1, "user3");
        
        doc1.applyOperation(op1);
        doc1.applyOperation(op2.transform(op1));
        doc1.applyOperation(op3.transform(op1).transform(op2.transform(op1)));
        
        doc2.applyOperation(op2);
        doc2.applyOperation(op3.transform(op2));
        doc2.applyOperation(op1.transform(op2).transform(op3.transform(op2)));
        
        assertEquals(doc1.getElements(), doc2.getElements());
    }
}