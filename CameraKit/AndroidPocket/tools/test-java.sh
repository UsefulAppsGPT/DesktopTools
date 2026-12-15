#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dest=$(mktemp -d)
trap 'rm -rf "$dest"' EXIT
mkdir -p "$dest"
src=app/src/main/java/cz/desktoptools/pocket
javac --release 17 -d "$dest" "$src/TransferLinks.java" "$src/TransferBatch.java" tests/TransferLinksTest.java tests/TransferBatchTest.java
java -cp "$dest" TransferLinksTest
java -cp "$dest" TransferBatchTest
  javac --release 17 -d "$dest" "$src/UploadProtocol.java" tests/UploadProtocolTest.java
  java -cp "$dest" UploadProtocolTest
javac --release 17 -d "$dest" "$src/VideoMetadata.java" tests/VideoMetadataTest.java
java -cp "$dest" VideoMetadataTest
javac --release 17 -d "$dest" "$src/LibraryTools.java" tests/LibraryToolsTest.java
java -cp "$dest" LibraryToolsTest
javac --release 17 -cp "$dest" -d "$dest" "$src/PocketTools.java" tests/PocketToolsTest.java
java -cp "$dest" PocketToolsTest
javac --release 17 -d "$dest" "$src/UploadOutcome.java" tests/UploadOutcomeTest.java
java -cp "$dest" UploadOutcomeTest
javac --release 17 -d "$dest" "$src/UpdateRules.java" tests/UpdateRulesTest.java
java -cp "$dest" UpdateRulesTest
javac --release 17 -cp "$dest" -d "$dest" "$src/SmartRules.java" tests/SmartRulesTest.java
java -cp "$dest" SmartRulesTest
javac --release 17 -cp "$dest" -d "$dest" "$src/CableRules.java" tests/CableRulesTest.java
java -cp "$dest" CableRulesTest
javac --release 17 -cp "$dest" -d "$dest" "$src/ArchiveRules.java" tests/ArchiveRulesTest.java
java -cp "$dest" ArchiveRulesTest
javac --release 17 -cp "$dest" -d "$dest" "$src/ResumeRules.java" tests/ResumeRulesTest.java
java -cp "$dest" ResumeRulesTest
javac --release 17 -cp "$dest" -d "$dest" "$src/BatchRules.java" tests/BatchRulesTest.java
java -cp "$dest" BatchRulesTest
