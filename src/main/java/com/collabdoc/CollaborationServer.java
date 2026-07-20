package com.collabdoc;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Server for real-time collaborative document editing.
 * Hosts the shared document and broadcasts operations to all connected clients.
 */
public class CollaborationServer {
    private final Document<String> document;
    private final OperationCollector<String> collector;
    private final Set<ClientHandler> clients;
    private final ServerSocket serverSocket;
    private final ExecutorService executorService;
    private final int port;

    public CollaborationServer(int port) throws IOException {
        this.port = port;
        this.document = new ListDocument<>(Arrays.asList("A", "B", "C", "D", "E"));
        this.collector = new ReconcilingOperationCollector<>();
        this.clients = ConcurrentHashMap.newKeySet();
        this.serverSocket = new ServerSocket(port);
        this.executorService = Executors.newCachedThreadPool();

        // Register listener to broadcast operations to all clients
        collector.registerOperationListener(operations -> {
            broadcastOperations(operations);
        });

        System.out.println("Server started on port " + port);
        System.out.println("Initial document: " + document.getElements());
    }

    public void start() {
        executorService.submit(() -> {
            try {
                while (true) {
                    Socket clientSocket = serverSocket.accept();
                    ClientHandler handler = new ClientHandler(clientSocket);
                    clients.add(handler);
                    executorService.submit(handler);
                    System.out.println("Client connected: " + clientSocket.getInetAddress());
                }
            } catch (IOException e) {
                System.err.println("Server error: " + e.getMessage());
            }
        });
    }

    private void broadcastOperations(List<EditOperation<String>> operations) {
        String message = "OPERATIONS " + serializeOperations(operations);
        for (ClientHandler client : clients) {
            client.sendMessage(message);
        }
    }

    private String serializeOperations(List<EditOperation<String>> operations) {
        StringBuilder sb = new StringBuilder();
        for (EditOperation<String> op : operations) {
            sb.append(op.getType()).append("|")
              .append(op.getPosition()).append("|")
              .append(op.getUserId()).append("|")
              .append(op.getElement() != null ? op.getElement() : "").append("|")
              .append(op.getLength()).append(";");
        }
        return sb.toString();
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
                String userId = parts[2];
                String element = parts[3].isEmpty() ? null : parts[3];
                int length = Integer.parseInt(parts[4]);

                EditOperation<String> op;
                if (type == EditOperation.OperationType.INSERT) {
                    op = new ListEditOperation<>(type, position, element, userId);
                } else {
                    op = new ListEditOperation<>(type, position, length, userId);
                }
                operations.add(op);
            }
        }
        return operations;
    }

    private class ClientHandler implements Runnable {
        private final Socket socket;
        private final PrintWriter out;
        private final BufferedReader in;
        private final String clientId;

        public ClientHandler(Socket socket) throws IOException {
            this.socket = socket;
            this.out = new PrintWriter(socket.getOutputStream(), true);
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            this.clientId = UUID.randomUUID().toString().substring(0, 8);
            
            // Send current document state immediately upon connection
            sendMessage("INITIAL " + serializeDocument());
            
            // Don't send historical operations - client starts with current state
        }

        private String serializeDocument() {
            return String.join(",", document.getElements());
        }

        public void sendMessage(String message) {
            out.println(message);
        }

        @Override
        public void run() {
            try {
                String inputLine;
                while ((inputLine = in.readLine()) != null) {
                    if (inputLine.startsWith("OPERATION ")) {
                        // Client sent an operation
                        String operationData = inputLine.substring("OPERATION ".length());
                        List<EditOperation<String>> operations = deserializeOperations(operationData);
                        
                        for (EditOperation<String> op : operations) {
                            collector.submitOperation(op).join();
                        }
                    }
                }
            } catch (IOException e) {
                System.err.println("Client error: " + e.getMessage());
            } finally {
                clients.remove(this);
                try {
                    socket.close();
                } catch (IOException e) {
                    System.err.println("Error closing socket: " + e.getMessage());
                }
                System.out.println("Client disconnected: " + clientId);
            }
        }
    }

    public void stop() {
        try {
            executorService.shutdown();
            serverSocket.close();
            for (ClientHandler client : clients) {
                client.socket.close();
            }
        } catch (IOException e) {
            System.err.println("Error stopping server: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        try {
            CollaborationServer server = new CollaborationServer(port);
            server.start();
            System.out.println("Server running. Press Ctrl+C to stop.");
            // Keep server running
            Thread.currentThread().join();
        } catch (IOException | InterruptedException e) {
            System.err.println("Server error: " + e.getMessage());
        }
    }
}