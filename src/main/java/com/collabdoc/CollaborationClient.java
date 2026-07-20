package com.collabdoc;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Client for real-time collaborative document editing.
 * Connects to a CollaborationServer and sends/receives operations.
 */
public class CollaborationClient {
    private final ListDocument<String> document;
    private final String userId;
    private final Socket socket;
    private final PrintWriter out;
    private final BufferedReader in;
    private final Scanner scanner;
    private volatile boolean running;
    private final Object displayLock = new Object();

    public CollaborationClient(String host, int port, String userId) throws IOException {
        this.userId = userId;
        this.socket = new Socket(host, port);
        this.out = new PrintWriter(socket.getOutputStream(), true);
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.scanner = new Scanner(System.in);
        this.document = new ListDocument<>();
        this.running = true;

        System.out.println("Connected to server as " + userId);
    }

    public void start() {
        // Start listener for server messages
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.submit(this::listenToServer);

        // Start user input handler
        handleUserInput();

        executor.shutdown();
    }

    private void listenToServer() {
        try {
            String message;
            while (running && (message = in.readLine()) != null) {
                if (message.startsWith("INITIAL ")) {
                    // Receive initial document state
                    String documentData = message.substring("INITIAL ".length());
                    initializeDocument(documentData);
                } else if (message.startsWith("OPERATIONS ")) {
                    // Receive operations from other clients
                    String operationsData = message.substring("OPERATIONS ".length());
                    List<EditOperation<String>> operations = deserializeOperations(operationsData);
                    
                    boolean operationsApplied = false;
                    for (EditOperation<String> op : operations) {
                        // Skip operations from this user (already applied locally)
                        if (!op.getUserId().equals(userId)) {
                            document.applyOperation(op);
                            operationsApplied = true;
                        }
                    }
                    
                    // Only show update message if operations were actually applied
                    if (operationsApplied) {
                        synchronized (displayLock) {
                            System.out.println("\nDocument updated: " + document.getElements());
                            System.out.print("> ");
                            System.out.flush();
                        }
                    }
                }
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("Connection error: " + e.getMessage());
            }
        }
    }

    private void initializeDocument(String documentData) {
        List<String> elements = new ArrayList<>();
        if (!documentData.isEmpty()) {
            String[] elementArray = documentData.split(",");
            for (String element : elementArray) {
                if (!element.isEmpty()) {
                    elements.add(element);
                }
            }
        }
        document.setElements(elements);
        // Reset version to match server
        // In a real system, we'd send version info too
        synchronized (displayLock) {
            System.out.println("Initial document received: " + document.getElements());
            System.out.flush();
        }
    }

    private List<EditOperation<String>> deserializeOperations(String serialized) {
        List<EditOperation<String>> operations = new ArrayList<>();
        String[] opStrings = serialized.split(";");
        for (String opString : opStrings) {
            if (opString.isEmpty()) continue;
            String[] parts = opString.split("\\|");
            if (parts.length >= 5) {
                EditOperation.OperationType type = EditOperation.OperationType.valueOf(parts[0]);
                int position = Integer.parseInt(parts[1]);
                String opUserId = parts[2];
                String element = parts[3].isEmpty() ? null : parts[3];
                int length = Integer.parseInt(parts[4]);

                EditOperation<String> op;
                if (type == EditOperation.OperationType.INSERT) {
                    op = new ListEditOperation<>(type, position, element, opUserId);
                } else {
                    op = new ListEditOperation<>(type, position, length, opUserId);
                }
                operations.add(op);
            }
        }
        return operations;
    }

    private void handleUserInput() {
        System.out.println("=== Collaborative Document Editor ===");
        System.out.println("Commands:");
        System.out.println("  insert <position> <text>  - Insert text at position");
        System.out.println("  delete <position> <length> - Delete text at position");
        System.out.println("  show                      - Show current document");
        System.out.println("  quit                      - Exit");
        System.out.println();

        while (running) {
            synchronized (displayLock) {
                System.out.print("> ");
                System.out.flush();
            }
            
            String input = scanner.nextLine().trim();
            
            if (input.isEmpty()) continue;
            
            String[] parts = input.split("\\s+");
            String command = parts[0].toLowerCase();

            try {
                switch (command) {
                    case "insert":
                        handleInsert(parts);
                        break;
                    case "delete":
                        handleDelete(parts);
                        break;
                    case "show":
                        showDocument();
                        break;
                    case "quit":
                        running = false;
                        System.out.println("Goodbye!");
                        break;
                    default:
                        System.out.println("Unknown command: " + command);
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void handleInsert(String[] parts) {
        if (parts.length < 3) {
            System.out.println("Usage: insert <position> <text>");
            return;
        }

        try {
            int position = Integer.parseInt(parts[1]);
            // Join remaining parts as text (handles multi-word text)
            String text = String.join(" ", Arrays.copyOfRange(parts, 2, parts.length));

            EditOperation<String> operation = new ListEditOperation<>(
                EditOperation.OperationType.INSERT, position, text, userId);

            // Apply locally
            document.applyOperation(operation);
            
            // Send to server
            sendOperation(operation);
            
            synchronized (displayLock) {
                System.out.println("Inserted '" + text + "' at position " + position);
                System.out.flush();
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: position must be a number");
        }
    }

    private void handleDelete(String[] parts) {
        if (parts.length < 3) {
            System.out.println("Usage: delete <position> <length>");
            return;
        }

        try {
            int position = Integer.parseInt(parts[1]);
            int length = Integer.parseInt(parts[2]);

            EditOperation<String> operation = new ListEditOperation<>(
                EditOperation.OperationType.DELETE, position, length, userId);

            // Apply locally
            document.applyOperation(operation);
            
            // Send to server
            sendOperation(operation);
            
            synchronized (displayLock) {
                System.out.println("Deleted " + length + " chars at position " + position);
                System.out.flush();
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: position and length must be numbers");
        }
    }

    private void sendOperation(EditOperation<String> operation) {
        String message = "OPERATION " + serializeOperation(operation);
        out.println(message);
    }

    private String serializeOperation(EditOperation<String> operation) {
        return operation.getType() + "|" +
               operation.getPosition() + "|" +
               operation.getUserId() + "|" +
               (operation.getElement() != null ? operation.getElement() : "") + "|" +
               operation.getLength() + ";";
    }

    private void showDocument() {
        synchronized (displayLock) {
            System.out.println("Current document: " + document.getElements());
            System.out.println("Document version: " + document.getVersion());
            System.out.flush();
        }
    }

    public void close() {
        running = false;
        try {
            scanner.close();
            in.close();
            out.close();
            socket.close();
        } catch (IOException e) {
            System.err.println("Error closing connection: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 8080;
        String userId = args.length > 2 ? args[2] : "user-" + UUID.randomUUID().toString().substring(0, 4);

        try {
            CollaborationClient client = new CollaborationClient(host, port, userId);
            client.start();
            client.close();
        } catch (IOException e) {
            System.err.println("Could not connect to server: " + e.getMessage());
        }
    }
}