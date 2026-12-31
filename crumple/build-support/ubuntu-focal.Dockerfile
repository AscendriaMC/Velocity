# Use the official Eclipse Temurin 17.0.15_6-jdk-focal image as the base image.
# This is the last Temurin image published for focal; the JDK only provides the JNI headers here.
# We compile on Ubuntu Focal Fossa (20.04 LTS) for OpenSSL 1.1.x and its older glibc baseline, as the
# crypto native is specific to a given OpenSSL version.
FROM eclipse-temurin:17.0.15_6-jdk-focal

# Install required dependencies
RUN apt-get update && apt-get install -y \
    libssl-dev \
    curl \
    git \
    unzip \
    build-essential \
    cmake \
    openssl \
    && rm -rf /var/lib/apt/lists/* \
    && apt-get clean

# Create a non-root user
RUN useradd -m -s /bin/bash -u 1000 -U user
USER user