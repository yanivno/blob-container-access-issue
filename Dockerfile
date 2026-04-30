# ============================================================
# Stage 1 – Build fat-jar with Maven
# ============================================================
FROM eclipse-temurin:17-jdk-alpine AS build

# Install Maven
RUN apk add --no-cache maven

WORKDIR /workspace

# Copy dependency descriptors first – leverage Docker layer cache
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -f pom.xml dependency:go-offline -q 2>/dev/null || true

# Copy sources and build
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -f pom.xml clean package -DskipTests -q

# ============================================================
# Stage 2 – Minimal JRE runtime image
# ============================================================
FROM eclipse-temurin:17-jre-alpine AS runtime

# Install ca-certificates for TLS (Azure Storage requires TLS 1.2+)
RUN apk add --no-cache ca-certificates tzdata && update-ca-certificates

# Create a non-root user/group with a fixed numeric UID/GID for Kubernetes runAsNonRoot checks
RUN addgroup -S -g 10001 appgroup && adduser -S -u 10001 -G appgroup appuser

WORKDIR /app

# Copy the shaded fat-jar from the build stage
COPY --from=build /workspace/target/azure-blob-sample-1.0.0.jar app.jar

# Correct ownership
RUN chown -R 10001:10001 /app

USER 10001:10001

# ---------------------------------------------------------------
# AKS Workload Identity – the Azure AD Workload Identity webhook
# automatically injects the following environment variables into
# the pod when:
#   • The ServiceAccount has the annotation:
#       azure.workload.identity/client-id: <USER_ASSIGNED_MI_CLIENT_ID>
#   • The Deployment/Pod has the label:
#       azure.workload.identity/use: "true"
#
# These variables are picked up automatically by DefaultAzureCredential
# via WorkloadIdentityCredential (azure-identity SDK):
#   AZURE_CLIENT_ID            – client ID of the user-assigned managed identity
#   AZURE_TENANT_ID            – AAD tenant ID
#   AZURE_FEDERATED_TOKEN_FILE – path to the projected service-account token
#   AZURE_AUTHORITY_HOST       – AAD authority URL
#
# Do NOT hard-code secrets here; they are provided by the webhook at runtime.
# ---------------------------------------------------------------

# Force TLS 1.2/1.3 (recommended for Azure Storage Netty client)
ENV JAVA_OPTS="-Djdk.tls.client.protocols=TLSv1.2,TLSv1.3"

# Expose no ports – this is a batch/CLI application
# ENTRYPOINT accepts: <storageAccountName> <containerName> [prefix] [delimiter]
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar \"$@\"", "--"]
