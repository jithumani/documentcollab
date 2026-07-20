#!/bin/bash

# Script to start the collaboration server

echo "Starting collaboration server on port 8080..."
java -cp target/classes com.collabdoc.CollaborationServer 8080