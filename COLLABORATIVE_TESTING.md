# Collaborative Testing Guide

This document explains how to test the collaborative document reconciliation system.

## Overview

The system implements Operational Transformation (OT) to ensure that when multiple users edit the same document concurrently, all clients converge to the same final state regardless of the order in which operations are applied.

## Testing Methods

### 1. Interactive Test Harness (Recommended for Manual Testing)

Run the interactive CLI to simulate multiple users editing the same document:

```bash
./run-collaborative-test.sh
```

Or using Maven directly:

```bash
mvn exec:java
```

#### Commands:

- `insert <userId> <position> <text>` - Insert text at position
  - Example: `insert alice 1 "X"`
  - Example: `insert bob 2 "Y"`

- `delete <userId> <position> <length>` - Delete text at position
  - Example: `delete alice 0 1`
  - Example: `delete bob 2 1`

- `show` - Show current document state
- `users` - Show suggested user IDs
- `help` - Show help
- `quit` - Exit

#### Example Session:

```
> show
Current document: [A, B, C, D, E]
Document version: 0
Document size: 5

> insert alice 1 "X"
User alice inserting 'X' at position 1
Document after operation: [A, X, B, C, D, E]
Document version: 1

> insert bob 2 "Y"
User bob inserting 'Y' at position 2
Document after operation: [A, X, Y, B, C, D, E]
Document version: 2

> delete alice 0 1
User alice deleting 1 chars at position 0
Document after operation: [X, Y, B, C, D, E]
Document version: 3
```

### 2. Unit Tests

Run the automated test suite:

```bash
mvn test
```

The test suite includes:
- Concurrent inserts at different positions
- Concurrent deletes with overlap handling
- Insert vs delete conflicts
- Same-position insert tie-breaking
- Three-way convergence across multiple clients
- Empty document operations
- Complex multi-operation scenarios

### 3. Programmatic Testing

You can also test programmatically by creating documents and applying operations:

```java
// Create two documents with same initial state
ListDocument<String> doc1 = new ListDocument<>(Arrays.asList("A", "B", "C"));
ListDocument<String> doc2 = doc1.copy();

// Create concurrent operations
EditOperation<String> op1 = new ListEditOperation<>(
    EditOperation.OperationType.INSERT, 1, "X", "user1");
EditOperation<String> op2 = new ListEditOperation<>(
    EditOperation.OperationType.INSERT, 2, "Y", "user2");

// Apply in different orders
doc1.applyOperation(op1);
doc1.applyOperation(op2.transform(op1));

doc2.applyOperation(op2);
doc2.applyOperation(op1.transform(op2));

// Both should converge to same state
assertEquals(doc1.getElements(), doc2.getElements());
```

## How Convergence Works

The Operational Transformation algorithm ensures convergence by:

1. **Transform Function**: Each operation can be transformed against another concurrent operation
2. **Position Adjustment**: Operations adjust their positions based on other operations
3. **Deterministic Tie-Breaking**: When operations conflict at the same position, user IDs determine ordering
4. **Overlap Handling**: Delete operations handle overlaps by removing only the non-overlapping portions

The key property: `transform(A, B)` + apply B = `transform(B, A)` + apply A

This means regardless of the order in which concurrent operations are received, all clients will end up with the same document state.

## Simulating Real Collaboration

To simulate real collaboration:

1. **Multiple Terminals**: Open multiple terminal windows
2. **Shared State**: In a real system, the `OperationCollector` would be a centralized server
3. **Network Latency**: The current system processes operations synchronously, but the OT logic handles out-of-order delivery
4. **Conflict Scenarios**: Try these patterns:
   - Both users insert at the same position
   - One user deletes while another inserts
   - Overlapping delete ranges
   - Rapid successive operations from same user

## Production Readiness Notes

Current implementation is a demonstration of the core reconciliation logic. For production use, you would need:

- **Network Layer**: WebSocket or HTTP API for real-time communication
- **Persistence**: Database to store document history and operation logs
- **Authentication**: User authentication and authorization
- **Conflict UI**: User interface for showing resolved conflicts
- **Performance Optimization**: Batching operations, compression, etc.
- **Error Handling**: Network failures, retry logic, etc.

The core OT reconciliation logic is production-ready and handles the mathematical guarantees required for collaborative editing.