package com.collabdoc;

import java.util.Scanner;
import java.util.Arrays;
import java.util.List;

/**
 * Interactive test harness for collaborative document editing.
 * Allows you to simulate multiple users editing the same document concurrently.
 */
public class CollaborativeTestHarness {
    private final Document<String> document;
    private final OperationCollector<String> collector;
    private final Scanner scanner;

    public CollaborativeTestHarness() {
        this.document = new ListDocument<>(Arrays.asList("A", "B", "C", "D", "E"));
        this.collector = new ReconcilingOperationCollector<>();
        this.scanner = new Scanner(System.in);
        
        // Register a listener to apply operations to the document
        collector.registerOperationListener(operations -> {
            for (EditOperation<String> op : operations) {
                document.applyOperation(op);
            }
        });
    }

    public void run() {
        System.out.println("=== Collaborative Document Editor Test Harness ===");
        System.out.println("Initial document: " + document.getElements());
        System.out.println();
        System.out.println("Commands:");
        System.out.println("  insert <userId> <position> <text>  - Insert text at position");
        System.out.println("  delete <userId> <position> <length> - Delete text at position");
        System.out.println("  show                              - Show current document");
        System.out.println("  users                             - Show simulated users");
        System.out.println("  help                              - Show this help");
        System.out.println("  quit                              - Exit");
        System.out.println();

        while (true) {
            System.out.print("> ");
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
                    case "users":
                        showUsers();
                        break;
                    case "help":
                        showHelp();
                        break;
                    case "quit":
                        System.out.println("Goodbye!");
                        return;
                    default:
                        System.out.println("Unknown command: " + command);
                        showHelp();
                }
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void handleInsert(String[] parts) {
        if (parts.length < 4) {
            System.out.println("Usage: insert <userId> <position> <text>");
            return;
        }

        String userId = parts[1];
        int position = Integer.parseInt(parts[2]);
        String text = parts[3];

        EditOperation<String> operation = new ListEditOperation<>(
            EditOperation.OperationType.INSERT, position, text, userId);

        System.out.println("User " + userId + " inserting '" + text + "' at position " + position);
        
        // Submit operation and wait for it to be processed
        collector.submitOperation(operation).join();
        
        System.out.println("Document after operation: " + document.getElements());
        System.out.println("Document version: " + document.getVersion());
    }

    private void handleDelete(String[] parts) {
        if (parts.length < 4) {
            System.out.println("Usage: delete <userId> <position> <length>");
            return;
        }

        String userId = parts[1];
        int position = Integer.parseInt(parts[2]);
        int length = Integer.parseInt(parts[3]);

        EditOperation<String> operation = new ListEditOperation<>(
            EditOperation.OperationType.DELETE, position, length, userId);

        System.out.println("User " + userId + " deleting " + length + " chars at position " + position);
        
        // Submit operation and wait for it to be processed
        collector.submitOperation(operation).join();
        
        System.out.println("Document after operation: " + document.getElements());
        System.out.println("Document version: " + document.getVersion());
    }

    private void showDocument() {
        System.out.println("Current document: " + document.getElements());
        System.out.println("Document version: " + document.getVersion());
        System.out.println("Document size: " + document.size());
    }

    private void showUsers() {
        System.out.println("Simulated users: alice, bob, charlie, dave");
        System.out.println("You can use any userId you want, these are just suggestions");
    }

    private void showHelp() {
        System.out.println("Commands:");
        System.out.println("  insert <userId> <position> <text>  - Insert text at position");
        System.out.println("  delete <userId> <position> <length> - Delete text at position");
        System.out.println("  show                              - Show current document");
        System.out.println("  users                             - Show simulated users");
        System.out.println("  help                              - Show this help");
        System.out.println("  quit                              - Exit");
    }

    public static void main(String[] args) {
        CollaborativeTestHarness harness = new CollaborativeTestHarness();
        harness.run();
    }
}