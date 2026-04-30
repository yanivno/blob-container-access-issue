#!/usr/bin/env bash
# =============================================================
# create-test-blobs.sh
#
# Uploads a test blob hierarchy to gongtestcontainer so every
# demo in AzureBlobSample.java can be exercised:
#
#   Demo 1 – Flat listBlobs          (no prefix / no delimiter)
#   Demo 2 – Hierarchical listing    (delimiter="/")
#   Demo 3 – Manual pagination       (batchSize=5, ~14 blobs)
#   Demo 4 – Client-side suffix      (filter ".json")
#   Demo 5 – listAllFiles            (all pages combined)
#
# Blob tree created:
#   logs/
#     2024/01/app.log
#     2024/01/error.log
#     2024/02/app.log
#     2024/02/error.log
#     2024/02/debug.log
#   data/
#     reports/report1.json
#     reports/report2.json
#     exports/export1.csv
#     exports/export2.csv
#     config.json
#   images/
#     photo1.png
#     photo2.jpg
#   readme.txt
#   summary.json
#
# Usage:
#   chmod +x create-test-blobs.sh
#   ./create-test-blobs.sh
# =============================================================

set -euo pipefail

ACCOUNT="gongtestsa"
CONTAINER="test-container"
SUBSCRIPTION="769605f1-29f2-4fd5-a384-016c3b6f1ed0"

# Use the currently logged-in user (az login) – no SAS/key needed
AUTH_ARGS=(--account-name "$ACCOUNT" --auth-mode login --subscription "$SUBSCRIPTION")

echo "=== Creating test blobs in $ACCOUNT/$CONTAINER ==="

upload() {
  local blob_path="$1"
  local content="$2"
  local tmpfile
  tmpfile=$(mktemp)
  printf '%s' "$content" > "$tmpfile"
  az storage blob upload \
    "${AUTH_ARGS[@]}" \
    --container-name "$CONTAINER" \
    --name "$blob_path" \
    --file "$tmpfile" \
    --overwrite \
    --output none \
    --only-show-errors
  rm -f "$tmpfile"
  echo "  uploaded: $blob_path"
}

# ---- logs/ hierarchy ----------------------------------------
upload "logs/2024/01/app.log"   "[2024-01-15 10:00] INFO  Application started"
upload "logs/2024/01/error.log" "[2024-01-20 14:32] ERROR NullPointerException in Main"
upload "logs/2024/02/app.log"   "[2024-02-03 09:15] INFO  Processing batch 42"
upload "logs/2024/02/error.log" "[2024-02-10 11:47] ERROR Connection timeout to DB"
upload "logs/2024/02/debug.log" "[2024-02-10 11:47] DEBUG Retry attempt 1 of 3"

# ---- data/ hierarchy ----------------------------------------
upload "data/reports/report1.json" '{"id":1,"title":"Q1 Report","status":"final"}'
upload "data/reports/report2.json" '{"id":2,"title":"Q2 Report","status":"draft"}'
upload "data/exports/export1.csv"  "id,name,value\n1,alpha,100\n2,beta,200"
upload "data/exports/export2.csv"  "id,name,value\n3,gamma,300\n4,delta,400"
upload "data/config.json"          '{"env":"test","maxRetries":3,"timeoutMs":5000}'

# ---- images/ hierarchy --------------------------------------
upload "images/photo1.png" "PNG_PLACEHOLDER_BINARY"
upload "images/photo2.jpg" "JPG_PLACEHOLDER_BINARY"

# ---- root-level blobs ---------------------------------------
upload "readme.txt"    "Azure Blob Storage – prefix/delimiter test data"
upload "summary.json"  '{"totalFiles":14,"createdBy":"create-test-blobs.sh"}'

echo ""
echo "=== Done! 14 blobs uploaded ==="
echo ""
echo "Suggested CLI args to pass to AzureBlobSample:"
echo "  Flat listing   : gongtestsa gongtestcontainer"
echo "  Prefix filter  : gongtestsa gongtestcontainer logs/"
echo "  Hierarchical   : gongtestsa gongtestcontainer \"\" /"
echo "  Prefix+hier    : gongtestsa gongtestcontainer logs/ /"
echo "  Pagination test: batchSize=5 will produce 3 pages for 14 blobs"

