#!/bin/bash

# Script to run the collaborative test harness

echo "Compiling and running collaborative test harness..."
mvn compile exec:java -Dexec.mainClass="com.collabdoc.CollaborativeTestHarness"