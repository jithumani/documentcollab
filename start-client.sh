#!/bin/bash

# Script to start a collaboration client
# Usage: ./start-client.sh [userId]

USER_ID=${1:-"user-$(date +%s)"}
echo "Starting collaboration client as $USER_ID..."
java -cp target/classes com.collabdoc.CollaborationClient localhost 8080 $USER_ID