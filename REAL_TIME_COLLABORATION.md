# Real-Time Multi-User Collaboration Guide

This guide explains how to set up and test real-time collaborative document editing across multiple terminals.

## Quick Start

### 1. Start the Server

Open a terminal and start the collaboration server:

```bash
./start-server.sh
```

Or manually:
```bash
mvn compile exec:java -Dexec.mainClass="com.collabdoc.CollaborationServer" -Dexec.args="8080"
```

The server will:
- Start on port 8080 (default)
- Initialize with document: ["A", "B", "C", "D", "E"]
- Wait for client connections
- Display connection messages

### 2. Start Clients

Open **separate terminals** for each user and start clients:

```bash
# Terminal 2 - User Alice
./start-client.sh alice

# Terminal 3 - User Bob  
./start-client.sh bob

# Terminal 4 - User Charlie
./start-client.sh charlie
```

Or manually:
```bash
mvn compile exec:java -Dexec.mainClass="com.collabdoc.CollaborationClient" -Dexec.args="localhost 8080 alice"
```

### 3. Collaborate in Real-Time

Each client can now edit the shared document:

**Client Commands:**
- `insert <position> <text>` - Insert text at position
- `delete <position> <length>` - Delete text at position  
- `show` - Show current document
- `quit` - Exit

**Example Session:**

**Alice's terminal:**
```
> insert 1 "X"
Inserted 'X' at position 1
Document updated: [A, X, B, C, D, E]
```

**Bob's terminal (automatically updated):**
```
Document updated: [A, X, B, C, D, E]
> insert 2 "Y"
Inserted 'Y' at position 2
Document updated: [A, X, Y, B, C, D, E]
```

**Charlie's terminal (automatically updated):**
```
Document updated: [A, X, Y, B, C, D, E]
> delete 0 1
Deleted 1 chars at position 0
Document updated: [X, Y, B, C, D, E]
```

All clients see the same document state in real-time!

## Architecture

### Server (CollaborationServer)
- Hosts the shared document and operation collector
- Accepts client connections via TCP sockets
- Receives operations from clients
- Applies OT transformation for reconciliation
- Broadcasts operations to all connected clients
- Ensures all clients converge to same state

### Client (CollaborationClient)
- Connects to server via TCP socket
- Receives initial document state
- Sends user operations to server
- Receives and applies operations from other users
- Provides interactive CLI for editing

### Data Flow
```
Client A            Server              Client B
   |                  |                   |
   |--- operation --->|                   |
   |                  |--- operation --->|
   |                  |                   |
   |<-- broadcast ---|--- broadcast ----|
   |                  |                   |
   |  apply locally  |  apply locally    |
```

## Testing Convergence

### Test 1: Concurrent Inserts
1. Alice: `insert 1 "X"`
2. Bob: `insert 1 "Y"` (same position)
3. Both clients should show: `[A, X, Y, B, C, D, E]` (alphabetical tie-breaking)

### Test 2: Concurrent Deletes
1. Alice: `delete 1 2` (removes B, C)
2. Bob: `delete 2 2` (removes C, D) 
3. Both clients should show: `[A, E]` (overlap handled correctly)

### Test 3: Insert vs Delete
1. Alice: `insert 2 "X"`
2. Bob: `delete 1 1` (removes B)
3. Both clients should show: `[A, X, C, D, E]`

### Test 4: Rapid Operations
1. Alice: `insert 1 "X"`, then `insert 2 "Y"`
2. Bob: `delete 0 1`
3. Charlie: `insert 3 "Z"`
4. All clients should converge to same final state

## Advanced Usage

### Custom Port
Start server on different port:
```bash
mvn compile exec:java -Dexec.mainClass="com.collabdoc.CollaborationServer" -Dexec.args="9000"
```

Connect client to custom port:
```bash
mvn compile exec:java -Dexec.mainClass="com.collabdoc.CollaborationClient" -Dexec.args="localhost 9000 alice"
```

### Remote Connection
Connect to server on different machine:
```bash
mvn compile exec:java -Dexec.mainClass="com.collabdoc.CollaborationClient" -Dexec.args="192.168.1.100 8080 alice"
```

### Multiple Servers
Run multiple servers on different ports for different documents:
```bash
# Terminal 1: Server for document 1
mvn compile exec:java -Dexec.mainClass="com.collabdoc.CollaborationServer" -Dexec.args="8080"

# Terminal 2: Server for document 2  
mvn compile exec:java -Dexec.mainClass="com.collabdoc.CollaborationServer" -Dexec.args="8081"
```

## Troubleshooting

### Connection Refused
- Ensure server is running first
- Check port is not already in use
- Verify firewall settings

### Out of Sync
- Check server console for error messages
- Ensure all clients started with same server address/port
- Try restarting clients

### Performance Issues
- For many concurrent clients, consider:
  - Connection pooling
  - Operation batching
  - WebSocket instead of TCP
  - Message compression

## Next Steps for Production

To make this production-ready:

1. **Security**: Add TLS/SSL for encrypted connections
2. **Authentication**: Add user authentication
3. **Persistence**: Save document state to database
4. **Scalability**: Add load balancing and horizontal scaling
5. **Monitoring**: Add metrics and logging
6. **UI**: Replace CLI with web interface
7. **Offline Support**: Add operation queuing for offline editing

The core OT reconciliation algorithm is production-ready and handles the mathematical guarantees required for collaborative editing.